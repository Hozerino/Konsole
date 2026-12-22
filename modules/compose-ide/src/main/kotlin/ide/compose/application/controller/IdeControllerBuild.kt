package ide.compose.application.controller

import ide.compose.application.model.*
import ide.compose.application.model.ProjectBuildStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.update
import java.io.IOException
import java.nio.file.Files

fun IdeController.updateSource(source: String) {
    val current = _state.value
    val activePath = current.activeSourceFile
    if (activePath.isEmpty()) return
    if (current.activeSourceDocument?.isEditable != true) return
    _state.value = current.copy(
        openSourceFiles = current.openSourceFiles.map { document ->
            if (document.path == activePath) {
                document.copy(content = source, isDirty = source != savedSources[activePath])
            } else {
                document
            }
        },
    )
}

fun IdeController.save() {
    val current = _state.value
    if (current.isBuilding) return
    val editor = spriteSheetEditor
    val mapEditor = tileMapEditor
    val editorDirty = editor?.state?.value?.hasUnsavedChanges == true
    val mapDirty = mapEditor?.state?.value?.hasUnsavedChanges == true
    if (!current.sourceDirty && !editorDirty && !mapDirty) {
        _state.value = current.copy(status = "There are no loaded project files to save")
        return
    }
    _state.value = current.copy(
        isBuilding = true,
        isProjectBuild = true,
        runQueued = false,
        buildStatus = ProjectBuildStatus.PENDING_CHANGES,
        status = "Saving project changes…",
        output = "",
    )
    stopRequested = false
    scope.launch {
        var failed = false
        if (!saveSourceFiles(current.openSourceFiles)) failed = true
        if (editorDirty) {
            try {
                editor?.saveAssets()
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
        if (mapDirty) {
            try {
                mapEditor?.save()
            } catch (error: IOException) {
                failed = true
                reportFailure("Could not save tile map or tile flags", error)
            } catch (error: SecurityException) {
                failed = true
                reportFailure("Could not save tile map or tile flags", error)
            }
        }
        if (!failed) {
            refreshSourceDirtyState("Saved project changes; building project…")
            buildProjectGradle()
            launchQueuedRunAfterProjectBuild()
        } else {
            _state.value = _state.value.copy(
                isBuilding = false,
                isProjectBuild = false,
                runQueued = false,
                buildStatus = ProjectBuildStatus.PENDING_CHANGES,
            )
            refreshSourceDirtyState()
        }
    }
}

internal fun IdeController.buildProjectGradle() {
    _state.update { it.copy(buildStatus = ProjectBuildStatus.COMPILING) }
    try {
        appendOutput("Running Gradle build…\n")
        val exitCode = gradleRunner.run(
            project.root,
            "build",
            onStarted = { if (stopRequested) gradleRunner.stop() },
            onOutput = ::appendOutput,
        )
        val stopped = stopRequested
        stopRequested = false
        _state.value = _state.value.copy(
            isBuilding = false,
            isProjectBuild = false,
            buildStatus = when {
                stopped -> ProjectBuildStatus.PENDING_CHANGES
                exitCode == 0 -> ProjectBuildStatus.COMPILED
                else -> ProjectBuildStatus.FAILED
            },
            status = when {
                stopped -> "Build stopped"
                exitCode == 0 -> "Project built successfully"
                else -> "Build failed (exit $exitCode)"
            },
        )
    } catch (error: CancellationException) {
        throw error
    } catch (error: IOException) {
        _state.value = _state.value.copy(buildStatus = ProjectBuildStatus.FAILED)
        reportFailure("Could not build the project", error)
    } catch (error: InterruptedException) {
        Thread.currentThread().interrupt()
        _state.value = _state.value.copy(buildStatus = ProjectBuildStatus.FAILED)
        reportFailure("Project build was interrupted", error)
    } catch (error: SecurityException) {
        _state.value = _state.value.copy(buildStatus = ProjectBuildStatus.FAILED)
        reportFailure("The build could not access the project", error)
    } finally {
        stopRequested = false
        _state.value = _state.value.copy(isBuilding = false, isProjectBuild = false)
    }
}

internal fun IdeController.launchQueuedRunAfterProjectBuild() {
    val shouldRun = _state.value.runQueued
    _state.update { it.copy(isBuilding = false, isProjectBuild = false, runQueued = false) }
    if (shouldRun) compileAndRun()
}

fun IdeController.compileAndRun() {
    val current = _state.value
    if (!current.sourceLoaded) return
    if (current.isBuilding) {
        if (current.isProjectBuild) {
            _state.value = current.copy(
                runQueued = true,
                status = "Run queued until the project build finishes",
            )
        }
        return
    }
    _state.value = current.copy(
        isBuilding = true,
        isProjectBuild = false,
        runQueued = false,
        buildStatus = ProjectBuildStatus.COMPILING,
        status = "Building and launching cartridge…",
        output = "",
        gameStatus = "Starting",
    )
    stopRequested = false
    scope.launch {
        var stagedSheet: java.nio.file.Path? = null
        var stagedMap: java.nio.file.Path? = null
        try {
            if (!saveSourceFiles(current.openSourceFiles)) {
                _state.value = _state.value.copy(
                    isBuilding = false,
                    buildStatus = ProjectBuildStatus.PENDING_CHANGES,
                    status = "Could not save game source",
                    gameStatus = "Stopped",
                )
                return@launch
            }
            refreshSourceDirtyState()
            if (!saveEditorAssetsForBuild()) {
                _state.value = _state.value.copy(
                    isBuilding = false,
                    buildStatus = ProjectBuildStatus.PENDING_CHANGES,
                    gameStatus = "Failed",
                )
                return@launch
            }
            stagedSheet = spriteSheetEditor?.let {
                Files.createTempFile("fantasykonsole-compose-sheet-", ".png").also(it::exportTo)
            }
            stagedMap = tileMapEditor?.let {
                Files.createTempFile("fantasykonsole-compose-map-", ".txt").also(it::exportTo)
            }
            val (exitCode, compilationSucceeded) = compileAndRunGradle(stagedSheet, stagedMap)
            stagedSheet?.let(Files::deleteIfExists)
            stagedSheet = null
            stagedMap?.let(Files::deleteIfExists)
            stagedMap = null
            _state.value = _state.value.copy(
                isBuilding = false,
                buildStatus = when {
                    compilationSucceeded || exitCode == 0 -> ProjectBuildStatus.COMPILED
                    stopRequested -> ProjectBuildStatus.PENDING_CHANGES
                    else -> ProjectBuildStatus.FAILED
                },
                status = when {
                    stopRequested -> "Game stopped"
                    exitCode == 0 -> "Game closed"
                    else -> "Build/run failed (exit $exitCode)"
                },
                gameStatus = if (exitCode == 0 || stopRequested) "Stopped" else "Failed",
            )
            stopRequested = false
        } catch (error: CancellationException) {
            throw error
        } catch (error: IOException) {
            _state.value = _state.value.copy(
                buildStatus = ProjectBuildStatus.FAILED,
                gameStatus = "Failed",
            )
            reportFailure("Could not build the game", error)
        } catch (error: InterruptedException) {
            Thread.currentThread().interrupt()
            _state.value = _state.value.copy(
                buildStatus = ProjectBuildStatus.FAILED,
                gameStatus = "Failed",
            )
            reportFailure("Build was interrupted", error)
        } catch (error: SecurityException) {
            _state.value = _state.value.copy(
                buildStatus = ProjectBuildStatus.FAILED,
                gameStatus = "Failed",
            )
            reportFailure("The build could not access the project", error)
        } finally {
            stagedSheet?.let { path ->
                try {
                    Files.deleteIfExists(path)
                } catch (error: IOException) {
                    appendOutput("Could not remove temporary spritesheet: ${error.message}\n")
                }
            }
            stagedMap?.let { path ->
                try {
                    Files.deleteIfExists(path)
                } catch (error: IOException) {
                    appendOutput("Could not remove temporary tile map: ${error.message}\n")
                }
            }
        }
    }
}

internal fun IdeController.compileAndRunGradle(
    stagedSheet: java.nio.file.Path?,
    stagedMap: java.nio.file.Path?,
): Pair<Int, Boolean> {
    val environment = buildMap {
        stagedSheet?.let { put("KONSOLE_SPRITESHEET", it.toString()) }
        stagedMap?.let { put("KONSOLE_TILEMAP", it.toString()) }
    }
    var compilationSucceeded = false
    val exitCode = gradleRunner.run(
        project.root,
        runTask(),
        environment = environment,
        onStarted = {
            if (stopRequested) gradleRunner.stop()
        },
        onOutput = { output ->
            appendOutput(output)
            val runTaskMarker = "> Task :${runTask()}"
            val runTaskStarted = output.lineSequence().any { outputLine ->
                outputLine.trim() == runTaskMarker
            }
            if (runTaskStarted) {
                compilationSucceeded = true
                _state.value = _state.value.copy(
                    buildStatus = ProjectBuildStatus.COMPILED,
                    gameStatus = "Running",
                )
            }
        },
    )
    return exitCode to compilationSucceeded
}

fun IdeController.stop() {
    stopRequested = true
    val current = _state.value
    _state.value = current.copy(
        status = "Stopping game…",
        runQueued = false,
        buildStatus = if (current.buildStatus == ProjectBuildStatus.COMPILING &&
            current.gameStatus != "Running"
        ) {
            ProjectBuildStatus.PENDING_CHANGES
        } else {
            current.buildStatus
        },
        gameStatus = if (current.gameStatus == "Stopped") current.gameStatus else "Stopping",
    )
    gradleRunner.stop()
}
