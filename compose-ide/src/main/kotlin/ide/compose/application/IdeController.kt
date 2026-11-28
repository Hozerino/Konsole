package ide.compose.application

import ide.compose.domain.IdeScreen
import ide.compose.domain.IdeUiState
import ide.compose.infrastructure.ProjectRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException
import java.nio.file.Files

class IdeController(private val project: ProjectRepository) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(
        IdeUiState(
            projectPath = project.root.toString(),
            sourcePath = project.sourcePath.toString(),
            spritesheetPath = project.spritesheetPath.toString(),
        ),
    )
    val state: StateFlow<IdeUiState> = _state.asStateFlow()
    var spriteSheetEditor: SpriteSheetEditorModel? = null
        private set

    @Volatile
    private var process: Process? = null
    @Volatile
    private var savedSource = ""
    @Volatile
    private var stopRequested = false

    init {
        try {
            spriteSheetEditor = SpriteSheetEditorModel(project.spritesheetPath, project.palettePath)
        } catch (error: IOException) {
            reportSpriteSheetLoadFailure(error)
        } catch (error: IllegalArgumentException) {
            reportSpriteSheetLoadFailure(error)
        } catch (error: SecurityException) {
            reportSpriteSheetLoadFailure(error)
        }
        try {
            val source = project.readSource()
            savedSource = source
            _state.value = _state.value.copy(
                source = source,
                sourceLoaded = true,
                status = "Editing ${project.sourcePath.fileName}",
                output = "Ready. Save your code, then click Compile & Run.\n",
            )
        } catch (error: IOException) {
            _state.value = _state.value.copy(
                status = "Could not load project source",
                output = "Could not read ${project.sourcePath}: ${error.message}\n",
            )
        } catch (error: SecurityException) {
            _state.value = _state.value.copy(
                status = "Could not load project source",
                output = "Access denied reading ${project.sourcePath}: ${error.message}\n",
            )
        }
    }

    fun selectScreen(screen: IdeScreen) {
        _state.value = _state.value.copy(screen = screen)
    }

    fun setExternalEditorEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(externalEditorEnabled = enabled)
    }

    fun updateSource(source: String) {
        _state.value = _state.value.copy(
            source = source,
            sourceDirty = source != savedSource,
        )
    }

    fun insertExample(example: String) {
        if (!_state.value.sourceLoaded) return
        val source = _state.value.source
        val insertion = (if (source.isNotEmpty() && !source.endsWith('\n')) "\n" else "") +
            example + "\n"
        updateSource(source + insertion)
        _state.value = _state.value.copy(
            screen = IdeScreen.CODE,
            status = "Inserted API example into code",
        )
    }

    fun save() {
        val current = _state.value
        val editor = spriteSheetEditor
        if (!current.sourceLoaded && editor?.state?.value?.hasUnsavedChanges != true) {
            _state.value = current.copy(status = "There are no loaded project files to save")
            return
        }
        scope.launch {
            var failed = false
            if (current.sourceLoaded && current.sourceDirty) {
                try {
                    project.saveSource(current.source)
                    savedSource = current.source
                } catch (error: IOException) {
                    failed = true
                    reportFailure("Could not save source", error)
                } catch (error: SecurityException) {
                    failed = true
                    reportFailure("Could not save source", error)
                }
            }
            if (editor?.state?.value?.hasUnsavedChanges == true) {
                try {
                    editor.saveAssets()
                } catch (error: IOException) {
                    failed = true
                    reportFailure("Could not save spritesheet or palette", error)
                } catch (error: SecurityException) {
                    failed = true
                    reportFailure("Could not save spritesheet or palette", error)
                } catch (error: IllegalStateException) {
                    failed = true
                    reportFailure("Could not save spritesheet or palette", error)
                }
            }
            if (!failed) {
                _state.value = _state.value.copy(
                    sourceDirty = _state.value.source != savedSource,
                    status = "Saved project changes",
                )
            } else {
                _state.value = _state.value.copy(sourceDirty = _state.value.source != savedSource)
            }
        }
    }

    fun compileAndRun() {
        val current = _state.value
        if (current.isBuilding || !current.sourceLoaded) return
        _state.value = current.copy(
            isBuilding = true,
            status = "Building and launching…",
            output = "",
        )
        stopRequested = false
        scope.launch {
            var stagedSheet: java.nio.file.Path? = null
            try {
                project.saveSource(current.source)
                savedSource = current.source
                _state.value = _state.value.copy(sourceDirty = _state.value.source != savedSource)
                stagedSheet = spriteSheetEditor?.let {
                    Files.createTempFile("fantasykonsole-compose-sheet-", ".png").also(it::exportTo)
                }
                val command = if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
                    listOf("cmd.exe", "/c", "gradlew.bat", runTask(), "--console=plain")
                } else {
                    listOf("./gradlew", runTask(), "--console=plain")
                }
                val builder = ProcessBuilder(command)
                    .directory(project.root.toFile())
                    .redirectErrorStream(true)
                stagedSheet?.let { builder.environment()["KONSOLE_SPRITESHEET"] = it.toString() }
                System.getProperty("konsole.gradleUserHome")?.let {
                    builder.environment()["GRADLE_USER_HOME"] = it
                }
                val launched = withContext(Dispatchers.IO) { builder.start() }
                process = launched
                if (stopRequested) terminate(launched)
                launched.inputStream.bufferedReader().useLines { lines ->
                    lines.forEach { appendOutput("$it\n") }
                }
                val exitCode = withContext(Dispatchers.IO) { launched.waitFor() }
                process = null
                stagedSheet?.let(Files::deleteIfExists)
                stagedSheet = null
                _state.value = _state.value.copy(
                    isBuilding = false,
                    status = when {
                        stopRequested -> "Game stopped"
                        exitCode == 0 -> "Game closed"
                        else -> "Build/run failed (exit $exitCode)"
                    },
                )
                stopRequested = false
            } catch (error: CancellationException) {
                throw error
            } catch (error: IOException) {
                process = null
                reportFailure("Could not start Gradle", error)
            } catch (error: InterruptedException) {
                Thread.currentThread().interrupt()
                process = null
                reportFailure("Build was interrupted", error)
            } catch (error: SecurityException) {
                process = null
                reportFailure("Gradle could not access the project", error)
            } finally {
                stagedSheet?.let { path ->
                    try {
                        Files.deleteIfExists(path)
                    } catch (error: IOException) {
                        appendOutput("Could not remove temporary spritesheet: ${error.message}\n")
                    }
                }
            }
        }
    }

    fun stop() {
        stopRequested = true
        _state.value = _state.value.copy(status = "Stopping game…")
        process?.let(::terminate)
    }

    fun dispose() {
        stop()
        scope.cancel()
    }

    private fun appendOutput(text: String) {
        val output = _state.value.output + text
        _state.value = _state.value.copy(output = output.takeLast(MAX_OUTPUT_LENGTH))
    }

    private fun reportFailure(status: String, error: Exception) {
        _state.value = _state.value.copy(
            isBuilding = false,
            status = status,
            output = (_state.value.output + "$status: ${error.message}\n").takeLast(MAX_OUTPUT_LENGTH),
        )
    }

    private fun reportSpriteSheetLoadFailure(error: Exception) {
        _state.value = _state.value.copy(
            spritesheetError = error.message ?: error.javaClass.simpleName,
            status = "Could not load spritesheet",
            output = (_state.value.output + "Could not load spritesheet: ${error.message}\n")
                .takeLast(MAX_OUTPUT_LENGTH),
        )
    }

    private fun terminate(running: Process) {
        running.toHandle().descendants().forEach { it.destroy() }
        running.destroy()
    }

    private fun runTask(): String = if (project.isJarBasedProject) "run" else ":konsole-runner:run"

    private companion object {
        const val MAX_OUTPUT_LENGTH = 50_000
    }
}
