package ide.compose.application.controller

import ide.compose.application.model.*
import ide.compose.domain.ApiDocumentation
import ide.compose.domain.ApiEntry
import ide.compose.domain.SourceDocument
import ide.compose.application.model.IdeScreen
import ide.compose.application.model.IdeUiState
import ide.compose.application.model.SpriteSheetEditorModel
import ide.compose.application.model.TileMapEditorModel
import ide.compose.application.ports.GradleTaskRunner
import ide.compose.application.ports.ProjectCompatibility
import ide.compose.application.ports.ProjectFolderOpener
import ide.compose.application.ports.ProjectLifecycle
import ide.compose.application.ports.ProjectOpener
import ide.compose.application.ports.ProjectWorkspace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

class IdeController(
    internal var project: ProjectWorkspace,
    internal val gradleRunner: GradleTaskRunner,
    internal val projectFolderOpener: ProjectFolderOpener,
    projectLifecycle: ProjectLifecycle,
    internal val bundledEngineLibrary: java.nio.file.Path,
    internal val currentReleaseVersion: String,
    internal val skipInitialBuild: Boolean = false,
) {
    internal val projectCompatibility: ProjectCompatibility = projectLifecycle
    internal val projectOpener: ProjectOpener = projectLifecycle
    internal val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    internal val _state = MutableStateFlow(
        IdeUiState(
            projectPath = project.root.toString(),
            sourcePath = project.sourcePath.toString(),
            spritesheetPath = project.spritesheetPath.toString(),
        ),
    )
    internal val savedSources = ConcurrentHashMap<String, String>()
    val state: StateFlow<IdeUiState> = _state.asStateFlow()
    var spriteSheetEditor: SpriteSheetEditorModel? = null
        internal set
    var tileMapEditor: TileMapEditorModel? = null
        internal set

    @Volatile
    internal var stopRequested = false

    init {
        val projectNeedsUpdate = runCatching {
            projectCompatibility.requiresMigration(project.root, currentReleaseVersion)
        }.getOrDefault(false)
        try {
            spriteSheetEditor = SpriteSheetEditorModel(
                project.spritesheetPath,
                project.palettePath,
            )
        } catch (error: IOException) {
            reportSpriteSheetLoadFailure(error)
        } catch (error: IllegalArgumentException) {
            reportSpriteSheetLoadFailure(error)
        } catch (error: SecurityException) {
            reportSpriteSheetLoadFailure(error)
        }

        try {
            val settings = project.readSettings()
            tileMapEditor = TileMapEditorModel(
                project.tileMapPath,
                settings.mapWidth,
                settings.mapHeight,
                tileWidth = settings.tilemapTileWidth,
                tileHeight = settings.tilemapTileHeight,
                tileFlagsPath = project.tileFlagsPath,
                screenWidth = settings.screenWidth,
                screenHeight = settings.screenHeight,
            )
        } catch (error: IOException) {
            reportTileMapLoadFailure(error)
        } catch (error: IllegalArgumentException) {
            reportTileMapLoadFailure(error)
        } catch (error: SecurityException) {
            reportTileMapLoadFailure(error)
        }
        try {
            val sourceFiles = project.sourceFiles()
            val initialPath = project.root.relativize(project.sourcePath).toString().replace('\\', '/')
            val source = project.readSource(initialPath)
            savedSources[initialPath] = source
            _state.value = _state.value.copy(
                sourceFiles = sourceFiles,
                openSourceFiles = listOf(SourceDocument(initialPath, source)),
                activeSourceFile = initialPath,
                projectTree = project.projectTree(),
                projectAssets = project.projectAssets(),
                projectSettings = project.readSettings(),
                projectNeedsUpdate = projectNeedsUpdate,
                status = if (projectNeedsUpdate) {
                    "Editing ${project.sourcePath.fileName} (project not updated)"
                } else {
                    "Editing ${project.sourcePath.fileName}"
                },
                output = "Ready. Save to build the project, or click Compile & Run.\n",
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
        } catch (error: IllegalArgumentException) {
            _state.value = _state.value.copy(
                status = "Could not load project source",
                output = "Could not read ${project.sourcePath}: ${error.message}\n",
            )
        }
        if (!skipInitialBuild) prepareBuild()
    }

    fun selectScreen(screen: IdeScreen) {
        _state.value = _state.value.copy(screen = screen)
    }

    fun openApiSymbol(source: String, offset: Int) {
        val entry = ApiDocumentation.entryAt(source, offset) ?: return
        _state.value = _state.value.copy(
            screen = IdeScreen.API,
            selectedApiEntry = entry,
            status = "Opened API documentation for ${entry.name}",
        )
    }

    fun selectApiEntry(entry: ApiEntry) {
        _state.value = _state.value.copy(selectedApiEntry = entry)
    }

    fun saveProjectSettings(width: Int, height: Int): Boolean {
        return try {
            val settings = _state.value.projectSettings.copy(
                screenWidth = width,
                screenHeight = height,
            )
            project.saveSettings(settings)
            _state.value = _state.value.copy(
                projectSettings = settings,
                status = "Updated game resolution to ${width}x$height",
            )
            true
        } catch (error: IOException) {
            reportFailure("Could not save project properties", error)
            false
        } catch (error: SecurityException) {
            reportFailure("Could not save project properties", error)
            false
        } catch (error: IllegalArgumentException) {
            reportFailure("Could not save project properties", error)
            false
        }
    }

    internal companion object {
        const val MAX_OUTPUT_LENGTH = 50_000
    }
}
