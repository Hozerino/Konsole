package ide.compose.application.controller

import ide.compose.application.model.*
import ide.compose.domain.SourceDocument
import ide.compose.application.model.ProjectBuildStatus
import ide.compose.application.model.TileMapEditorModel
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.update
import java.io.IOException

fun IdeController.dispose() {
    stop()
    scope.cancel()
}

internal fun IdeController.appendOutput(text: String) {
    _state.update { it.copy(
        output = (it.output + text).takeLast(IdeController.MAX_OUTPUT_LENGTH)
    )}
}

internal fun IdeController.saveSourceFiles(documents: List<SourceDocument>): Boolean {
    var savedAll = true
    documents.filter { it.isDirty && it.isEditable }.forEach { document ->
        try {
            saveEditorDocument(document.path, document.content)
            savedSources[document.path] = document.content
        } catch (error: IOException) {
            savedAll = false
            reportFailure("Could not save ${document.path}", error)
        } catch (error: SecurityException) {
            savedAll = false
            reportFailure("Could not save ${document.path}", error)
        } catch (error: IllegalArgumentException) {
            savedAll = false
            reportFailure("Could not save ${document.path}", error)
        } catch (error: IllegalStateException) {
            savedAll = false
            reportFailure("Could not save ${document.path}", error)
        }
    }
    return savedAll
}

internal fun IdeController.saveEditorDocument(path: String, content: String) {
    val propertiesPath = project.textAssetPath(ide.compose.domain.ProjectAssetKind.PROPERTIES)
    if (path != propertiesPath) {
        project.saveEditorDocument(path, content)
        return
    }

    val currentMapEditor = tileMapEditor
    val currentMapState = currentMapEditor?.state?.value
    if (currentMapState?.hasUnsavedChanges == true) currentMapEditor.save()
    val settings = project.saveProjectProperties(content)
    val mapResized = currentMapState == null ||
        currentMapState.width != settings.mapWidth ||
        currentMapState.height != settings.mapHeight ||
        currentMapState.tileWidth != settings.tilemapTileWidth ||
        currentMapState.tileHeight != settings.tilemapTileHeight
    val screenResized = currentMapState != null &&
        (currentMapState.screenWidth != settings.screenWidth ||
            currentMapState.screenHeight != settings.screenHeight)
    if (mapResized || screenResized) {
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
    }
    _state.value = _state.value.copy(
        projectSettings = settings,
        status = when {
            mapResized ->
                "Updated tile map to ${settings.mapWidth}x${settings.mapHeight} cells at " +
                    "${settings.tilemapTileWidth}x${settings.tilemapTileHeight} pixels per cell"
            screenResized ->
                "Updated the game screen to ${settings.screenWidth}x" +
                    "${settings.screenHeight} pixels"
            else -> "Saved project properties"
        },
    )
}

internal fun IdeController.refreshSourceDirtyState(status: String? = null) {
    val current = _state.value
    _state.value = current.copy(
        openSourceFiles = current.openSourceFiles.map { document ->
            document.copy(isDirty = document.content != savedSources[document.path])
        },
        status = status ?: current.status,
    )
}

internal fun IdeController.reportFailure(status: String, error: Exception) {
    _state.value = _state.value.copy(
        isBuilding = false,
        status = status,
        output = (_state.value.output + "$status: ${error.message}\n").takeLast(IdeController.MAX_OUTPUT_LENGTH),
    )
}

internal fun IdeController.reportOpenFolderFailure(error: Exception) {
    val message = error.message ?: error.javaClass.simpleName
    _state.value = _state.value.copy(
        status = "Could not open project folder",
        output = (_state.value.output + "Could not open project folder: $message\n")
            .takeLast(IdeController.MAX_OUTPUT_LENGTH),
    )
}

internal fun IdeController.saveEditorAssetsForBuild(): Boolean {
    return try {
        spriteSheetEditor?.savePalette()
        tileMapEditor?.saveFlags()
        true
    } catch (error: IOException) {
        reportFailure("Could not save palette or tile flags", error)
        false
    } catch (error: SecurityException) {
        reportFailure("Could not save palette or tile flags", error)
        false
    } catch (error: IllegalArgumentException) {
        reportFailure("Could not save palette or tile flags", error)
        false
    }
}

/**
 * A release must contain the art the user is looking at, not only what was
 * last written to disk. Compile & Run intentionally keeps the live sheet
 * and map in temporary files, but packaging writes every asset into the
 * project.
 */
internal fun IdeController.saveAssetsForRelease(): Boolean {
    val editor = spriteSheetEditor
    val mapEditor = tileMapEditor
    return try {
        if (editor?.state?.value?.hasUnsavedChanges == true) editor.saveAssets()
        if (mapEditor?.state?.value?.hasUnsavedChanges == true) mapEditor.save()
        true
    } catch (error: IOException) {
        reportFailure("Could not save spritesheet, palette, tile flags, or tile map", error)
        false
    } catch (error: SecurityException) {
        reportFailure("Could not save spritesheet, palette, tile flags, or tile map", error)
        false
    } catch (error: IllegalStateException) {
        reportFailure("Could not save spritesheet, palette, tile flags, or tile map", error)
        false
    }
}

internal fun IdeController.reportSpriteSheetLoadFailure(error: Exception) {
    _state.value = _state.value.copy(
        spritesheetError = error.message ?: error.javaClass.simpleName,
        status = "Could not load spritesheet",
        output = (_state.value.output + "Could not load spritesheet: ${error.message}\n")
            .takeLast(IdeController.MAX_OUTPUT_LENGTH),
    )
}

internal fun IdeController.reportTileMapLoadFailure(error: Exception) {
    _state.value = _state.value.copy(
        tileMapError = error.message ?: error.javaClass.simpleName,
        status = "Could not load tile map",
        output = (_state.value.output + "Could not load tile map: ${error.message}\n")
            .takeLast(IdeController.MAX_OUTPUT_LENGTH),
    )
}

internal fun IdeController.reportProjectSwitchFailure(reason: String) {
    val message = "Invalid project: $reason"
    _state.value = _state.value.copy(
        status = "Invalid project",
        output = (_state.value.output + "$message\n").takeLast(IdeController.MAX_OUTPUT_LENGTH),
    )
}

internal fun IdeController.reportProjectSwitchBlocked(reason: String) {
    _state.value = _state.value.copy(
        status = "Cannot open project",
        output = (_state.value.output + "$reason\n").takeLast(IdeController.MAX_OUTPUT_LENGTH),
    )
}

internal fun IdeController.runTask(): String = "run"

internal fun IdeController.prepareTask(): String = "classes"

internal fun IdeController.prepareBuild() {
    _state.update {
        it.copy(
            isBuilding = true,
            isProjectBuild = true,
            buildStatus = ProjectBuildStatus.COMPILING,
        )
    }
    scope.launch {
        var buildSucceeded = false
        try {
            _state.update { it.copy(status = "Preparing project...") }
            appendOutput("Preparing project build...\n")

            val exitCode = gradleRunner.run(
                project.root,
                prepareTask(),
                onStarted = { if (stopRequested) gradleRunner.stop() },
                onOutput = { appendOutput(" [PREPARE] $it") },
            )

            buildSucceeded = exitCode == 0
            if (buildSucceeded) {
                appendOutput("Project prepared successfully.\n")
                _state.update { it.copy(status = "Ready") }
            } else {
                appendOutput("Project preparation failed (exit $exitCode).\n")
                _state.update { it.copy(status = "Preparation failed") }
            }
        } catch (error: Exception) {
            appendOutput("Project preparation failed: ${error.message}\n")
            _state.update { it.copy(status = "Preparation failed") }
        } finally {
            val stopped = stopRequested
            stopRequested = false
            _state.update {
                it.copy(
                    isBuilding = false,
                    isProjectBuild = false,
                    buildStatus = when {
                        stopped -> ProjectBuildStatus.PENDING_CHANGES
                        buildSucceeded -> ProjectBuildStatus.COMPILED
                        else -> ProjectBuildStatus.FAILED
                    },
                )
            }
            launchQueuedRunAfterProjectBuild()
        }
    }
}
