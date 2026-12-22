package ide.compose.application.controller

import ide.compose.application.model.*
import ide.compose.domain.SourceDocument
import ide.compose.domain.ProjectPropertiesDocument
import ide.compose.application.model.ProjectBuildStatus
import ide.compose.application.model.SpriteSheetEditorModel
import ide.compose.application.model.TileMapEditorModel
import kotlinx.coroutines.flow.update
import java.io.IOException
import java.nio.file.Paths

/**
 * Loads the current konsole.properties contents for the Settings dialog,
 * preferring an open editor tab so unsaved edits are not lost.
 */
fun IdeController.projectPropertiesDocument(): ProjectPropertiesDocument {
    val relativePath = project.textAssetPath(ide.compose.domain.ProjectAssetKind.PROPERTIES)
    val openContent = _state.value.openSourceFiles
        .firstOrNull { it.path == relativePath }
        ?.content
    if (openContent != null) {
        return ProjectPropertiesDocument(relativePath, openContent, exists = true)
    }
    return try {
        ProjectPropertiesDocument(
            path = relativePath,
            content = project.readTextAsset(ide.compose.domain.ProjectAssetKind.PROPERTIES),
            exists = true,
        )
    } catch (error: IOException) {
        ProjectPropertiesDocument(relativePath, "", exists = false)
    } catch (error: SecurityException) {
        ProjectPropertiesDocument(relativePath, "", exists = false)
    } catch (error: IllegalArgumentException) {
        ProjectPropertiesDocument(relativePath, "", exists = false)
    }
}

/**
 * Writes konsole.properties from the Settings dialog and refreshes any
 * open editor tab for it. Returns an error message, or null on success.
 */
fun IdeController.saveProjectPropertiesFromSettings(content: String): String? {
    return try {
        val relativePath = project.textAssetPath(ide.compose.domain.ProjectAssetKind.PROPERTIES)
        saveEditorDocument(relativePath, content)
        savedSources[relativePath] = content
        val current = _state.value
        _state.value = current.copy(
            openSourceFiles = current.openSourceFiles.map { document ->
                if (document.path == relativePath) {
                    document.copy(content = content, isDirty = false)
                } else {
                    document
                }
            },
            projectAssets = project.projectAssets(),
        )
        null
    } catch (error: IOException) {
        reportSaveProjectPropertiesFailure(error)
    } catch (error: SecurityException) {
        reportSaveProjectPropertiesFailure(error)
    } catch (error: IllegalArgumentException) {
        reportSaveProjectPropertiesFailure(error)
    } catch (error: IllegalStateException) {
        reportSaveProjectPropertiesFailure(error)
    }
}

internal fun IdeController.reportSaveProjectPropertiesFailure(error: Exception): String {
    reportFailure("Could not save project properties", error)
    return error.message ?: "Could not save project properties."
}

/**
 * Reinstalls this IDE's engine library and migrates the open project even
 * when its metadata already matches the current format and release.
 */
fun IdeController.forceUpdateProject(): String? {
    val current = _state.value
    if (current.isBuilding) {
        return "Stop the current build before updating the project."
    }
    if (current.sourceDirty || spriteSheetEditor?.state?.value?.hasUnsavedChanges == true ||
        tileMapEditor?.state?.value?.hasUnsavedChanges == true
    ) {
        return "Save project changes before updating the project."
    }
    return try {
        val updatedProject = projectOpener.openProject(
            projectPath = project.root,
            migrate = false,
            bundledEngineLibrary = bundledEngineLibrary,
            currentReleaseVersion = currentReleaseVersion,
            forceUpdate = true,
        )
        val updatedSpriteEditor = SpriteSheetEditorModel(
            updatedProject.spritesheetPath,
            updatedProject.palettePath,
        )
        val updatedSettings = updatedProject.readSettings()
        val updatedMapEditor = TileMapEditorModel(
            updatedProject.tileMapPath,
            updatedSettings.mapWidth,
            updatedSettings.mapHeight,
            tileWidth = updatedSettings.tilemapTileWidth,
            tileHeight = updatedSettings.tilemapTileHeight,
            tileFlagsPath = updatedProject.tileFlagsPath,
            screenWidth = updatedSettings.screenWidth,
            screenHeight = updatedSettings.screenHeight,
        )
        val sourceFiles = updatedProject.sourceFiles()
        val initialPath = updatedProject.root.relativize(updatedProject.sourcePath)
            .toString().replace('\\', '/')
        val source = updatedProject.readSource(initialPath)

        project = updatedProject
        spriteSheetEditor = updatedSpriteEditor
        tileMapEditor = updatedMapEditor
        savedSources.clear()
        savedSources[initialPath] = source
        _state.value = _state.value.copy(
            sourceFiles = sourceFiles,
            openSourceFiles = listOf(SourceDocument(initialPath, source)),
            activeSourceFile = initialPath,
            projectTree = updatedProject.projectTree(),
            projectAssets = updatedProject.projectAssets(),
            projectSettings = updatedSettings,
            projectNeedsUpdate = false,
            spritesheetError = null,
            tileMapError = null,
            status = "Updated project to $currentReleaseVersion",
            output = "Project updated: ${updatedProject.root}\n" +
                "Run Compile & Run or Save when you are ready to rebuild the game.\n",
            isBuilding = false,
            isProjectBuild = false,
            runQueued = false,
            buildStatus = ProjectBuildStatus.PENDING_CHANGES,
            gameStatus = "Stopped",
        )
        null
    } catch (error: IOException) {
        reportProjectUpdateFailure(error)
    } catch (error: SecurityException) {
        reportProjectUpdateFailure(error)
    } catch (error: IllegalArgumentException) {
        reportProjectUpdateFailure(error)
    } catch (error: IllegalStateException) {
        reportProjectUpdateFailure(error)
    }
}

internal fun IdeController.reportProjectUpdateFailure(error: Exception): String {
    val message = error.message ?: "Could not update the project."
    _state.value = _state.value.copy(
        status = "Could not update project",
        output = (_state.value.output + "Could not update project: $message\n")
            .takeLast(IdeController.MAX_OUTPUT_LENGTH),
    )
    return message
}

fun IdeController.switchProject(projectPath: String): Boolean {
    val current = _state.value
    if (current.isBuilding) {
        reportProjectSwitchBlocked("Stop the current build before opening another project.")
        return false
    }
    if (current.sourceDirty || spriteSheetEditor?.state?.value?.hasUnsavedChanges == true ||
        tileMapEditor?.state?.value?.hasUnsavedChanges == true
    ) {
        reportProjectSwitchBlocked("Save project changes before opening another project.")
        return false
    }

    return try {
        val newProject = projectOpener.openProject(
            projectPath = Paths.get(projectPath),
            migrate = false,
            bundledEngineLibrary = bundledEngineLibrary,
            currentReleaseVersion = currentReleaseVersion,
        )
        val newSpriteEditor = SpriteSheetEditorModel(
            newProject.spritesheetPath,
            newProject.palettePath,
        )
        val newSettings = newProject.readSettings()
        val newMapEditor = TileMapEditorModel(
            newProject.tileMapPath,
            newSettings.mapWidth,
            newSettings.mapHeight,
            tileWidth = newSettings.tilemapTileWidth,
            tileHeight = newSettings.tilemapTileHeight,
            tileFlagsPath = newProject.tileFlagsPath,
            screenWidth = newSettings.screenWidth,
            screenHeight = newSettings.screenHeight,
        )
        val sourceFiles = newProject.sourceFiles()
        val initialPath = newProject.root.relativize(newProject.sourcePath)
            .toString().replace('\\', '/')
        val source = newProject.readSource(initialPath)
        val newTree = newProject.projectTree()
        val newProjectNeedsUpdate = runCatching {
            projectCompatibility.requiresMigration(newProject.root, currentReleaseVersion)
        }.getOrDefault(false)

        project = newProject
        spriteSheetEditor = newSpriteEditor
        tileMapEditor = newMapEditor
        savedSources.clear()
        savedSources[initialPath] = source
        _state.value = current.copy(
            sourceFiles = sourceFiles,
            openSourceFiles = listOf(SourceDocument(initialPath, source)),
            activeSourceFile = initialPath,
            projectTree = newTree,
            projectAssets = newProject.projectAssets(),
            projectSettings = newSettings,
            projectNeedsUpdate = newProjectNeedsUpdate,
            externalEditorEnabled = false,
            projectPath = newProject.root.toString(),
            sourcePath = newProject.sourcePath.toString(),
            spritesheetPath = newProject.spritesheetPath.toString(),
            spritesheetError = null,
            tileMapError = null,
            status = "Opened project ${newProject.root.fileName}",
            output = "Project opened: ${newProject.root}\n",
            isBuilding = false,
            isProjectBuild = false,
            runQueued = false,
            buildStatus = ProjectBuildStatus.PENDING_CHANGES,
            gameStatus = "Stopped",
        )
        prepareBuild()
        true
    } catch (error: IOException) {
        reportProjectSwitchFailure(error.message ?: "Could not read the selected project.")
        false
    } catch (error: SecurityException) {
        reportProjectSwitchFailure(error.message ?: "Access denied to the selected project.")
        false
    } catch (error: IllegalArgumentException) {
        reportProjectSwitchFailure(error.message ?: "The selected folder is not a valid project.")
        false
    }
}

fun IdeController.openProjectFolder() {
    try {
        projectFolderOpener.open(project.root)
        _state.value = _state.value.copy(status = "Opened project folder")
    } catch (error: IOException) {
        reportOpenFolderFailure(error)
    } catch (error: SecurityException) {
        reportOpenFolderFailure(error)
    } catch (error: UnsupportedOperationException) {
        reportOpenFolderFailure(error)
    }
}

fun IdeController.setExternalEditorEnabled(enabled: Boolean) {
    _state.value = _state.value.copy(externalEditorEnabled = enabled)
}
