package ide.compose.application.controller

import ide.compose.domain.ApiDocumentation
import ide.compose.domain.ApiEntry
import ide.compose.domain.SourceDocument
import ide.compose.domain.ProjectPropertiesDocument
import ide.compose.domain.ProjectSettings
import ide.compose.application.model.IdeScreen
import ide.compose.application.model.IdeUiState
import ide.compose.application.model.ProjectBuildStatus
import ide.compose.application.model.SpriteSheetEditorModel
import ide.compose.application.model.TileMapEditorModel
import ide.compose.application.ports.GradleTaskRunner
import ide.compose.application.ports.ProjectFolderOpener
import ide.compose.application.ports.ProjectLifecycle
import ide.compose.application.ports.ProjectWorkspace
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
import kotlinx.coroutines.flow.update
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Paths
import java.util.Comparator
import java.util.concurrent.ConcurrentHashMap

class IdeController(
    private var project: ProjectWorkspace,
    private val gradleRunner: GradleTaskRunner,
    private val projectFolderOpener: ProjectFolderOpener,
    private val projectLifecycle: ProjectLifecycle,
    private val bundledEngineLibrary: java.nio.file.Path,
    private val currentReleaseVersion: String,
    private val skipInitialBuild: Boolean = false,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(
        IdeUiState(
            projectPath = project.root.toString(),
            sourcePath = project.sourcePath.toString(),
            spritesheetPath = project.spritesheetPath.toString(),
        ),
    )
    private val savedSources = ConcurrentHashMap<String, String>()
    val state: StateFlow<IdeUiState> = _state.asStateFlow()
    var spriteSheetEditor: SpriteSheetEditorModel? = null
        private set
    var tileMapEditor: TileMapEditorModel? = null
        private set

    @Volatile
    private var stopRequested = false

    init {
        val projectNeedsUpdate = runCatching {
            projectLifecycle.requiresMigration(project.root, currentReleaseVersion)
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

    /**
     * Loads the current konsole.properties contents for the Settings dialog,
     * preferring an open editor tab so unsaved edits are not lost.
     */
    fun projectPropertiesDocument(): ProjectPropertiesDocument {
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
    fun saveProjectPropertiesFromSettings(content: String): String? {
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

    private fun reportSaveProjectPropertiesFailure(error: Exception): String {
        reportFailure("Could not save project properties", error)
        return error.message ?: "Could not save project properties."
    }

    /**
     * Reinstalls this IDE's engine library and migrates the open project even
     * when its metadata already matches the current format and release.
     */
    fun forceUpdateProject(): String? {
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
            val updatedProject = projectLifecycle.openProject(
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

    private fun reportProjectUpdateFailure(error: Exception): String {
        val message = error.message ?: "Could not update the project."
        _state.value = _state.value.copy(
            status = "Could not update project",
            output = (_state.value.output + "Could not update project: $message\n")
                .takeLast(MAX_OUTPUT_LENGTH),
        )
        return message
    }

    fun switchProject(projectPath: String): Boolean {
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
            val newProject = projectLifecycle.openProject(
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
                projectLifecycle.requiresMigration(newProject.root, currentReleaseVersion)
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

    fun openProjectFolder() {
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

    fun setExternalEditorEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(externalEditorEnabled = enabled)
    }

    fun selectSourceFile(path: String) {
        val current = _state.value
        if (path !in current.sourceFiles && current.openSourceFiles.none { it.path == path }) return
        val alreadyOpen = current.openSourceFiles.any { it.path == path }
        if (alreadyOpen) {
            _state.value = current.copy(
                activeSourceFile = path,
                sourcePath = project.root.resolve(path).toString(),
            )
            return
        }
        try {
            val source = project.readSource(path)
            savedSources[path] = source
            val editable = path.endsWith(".kt")
            val fileName = project.root.resolve(path).fileName
            _state.value = current.copy(
                openSourceFiles = current.openSourceFiles + SourceDocument(
                    path = path,
                    content = source,
                    isEditable = editable,
                ),
                activeSourceFile = path,
                sourcePath = project.root.resolve(path).toString(),
                status = if (editable) "Editing $fileName" else "Viewing $fileName",
            )
        } catch (error: IOException) {
            reportFailure("Could not open source file", error)
        } catch (error: SecurityException) {
            reportFailure("Could not open source file", error)
        } catch (error: IllegalArgumentException) {
            reportFailure("Could not open source file", error)
        }
    }

    fun openProjectAsset(kind: ide.compose.domain.ProjectAssetKind) {
        if (kind == ide.compose.domain.ProjectAssetKind.SPRITESHEET) return
        val current = _state.value
        try {
            val path = project.textAssetPath(kind)
            val alreadyOpen = current.openSourceFiles.any { it.path == path }
            if (alreadyOpen) {
                selectSourceFile(path)
                return
            }
            val content = project.readTextAsset(kind)
            val editable = kind == ide.compose.domain.ProjectAssetKind.PROPERTIES
            savedSources[path] = content
            _state.value = current.copy(
                openSourceFiles = current.openSourceFiles + SourceDocument(path, content, isEditable = editable),
                activeSourceFile = path,
                sourcePath = project.root.resolve(path).toString(),
                status = if (editable) "Editing ${project.root.resolve(path).fileName}" else "Viewing ${project.root.resolve(path).fileName}",
            )
        } catch (error: IOException) {
            reportFailure("Could not open project asset", error)
        } catch (error: SecurityException) {
            reportFailure("Could not open project asset", error)
        } catch (error: IllegalArgumentException) {
            reportFailure("Could not open project asset", error)
        }
    }

    fun closeSourceFile(path: String, saveChanges: Boolean) {
        val document = _state.value.openSourceFiles.firstOrNull { it.path == path } ?: return
        if (!saveChanges || !document.isDirty) {
            removeOpenSourceFile(path)
            return
        }

        scope.launch {
            try {
                saveEditorDocument(path, document.content)
                savedSources[path] = document.content
                val latest = _state.value.openSourceFiles.firstOrNull { it.path == path }
                if (latest?.content != document.content) {
                    _state.value = _state.value.copy(
                        status = "The file changed while it was being saved; the tab remains open.",
                    )
                    return@launch
                }
                removeOpenSourceFile(path)
            } catch (error: IOException) {
                reportFailure("Could not save $path", error)
            } catch (error: SecurityException) {
                reportFailure("Could not save $path", error)
            } catch (error: IllegalArgumentException) {
                reportFailure("Could not save $path", error)
            } catch (error: IllegalStateException) {
                reportFailure("Could not save $path", error)
            }
        }
    }

    private fun removeOpenSourceFile(path: String) {
        val current = _state.value
        val index = current.openSourceFiles.indexOfFirst { it.path == path }
        if (index < 0) return
        val documents = current.openSourceFiles.filterNot { it.path == path }
        val nextPath = if (current.activeSourceFile == path) {
            documents.getOrNull(index.coerceAtMost(documents.lastIndex))?.path.orEmpty()
        } else {
            current.activeSourceFile
        }
        savedSources.remove(path)
        _state.value = current.copy(
            openSourceFiles = documents,
            activeSourceFile = nextPath,
            sourcePath = nextPath.takeIf(String::isNotEmpty)
                ?.let { project.root.resolve(it).toString() }
                ?: project.sourcePath.toString(),
            status = "Closed ${path.substringAfterLast('/')}",
        )
    }

    fun createSourceFile(fileName: String): Boolean {
        return try {
            val path = project.createSourceFile(fileName)
            val source = project.readSource(path)
            savedSources[path] = source
            _state.value = _state.value.copy(
                sourceFiles = project.sourceFiles(),
                openSourceFiles = _state.value.openSourceFiles + SourceDocument(path, source),
                activeSourceFile = path,
                sourcePath = project.root.resolve(path).toString(),
                projectTree = project.projectTree(),
                status = "Created ${fileName}",
                output = _state.value.output,
            )
            true
        } catch (error: IOException) {
            reportFailure("Could not create source file", error)
            false
        } catch (error: SecurityException) {
            reportFailure("Could not create source file", error)
            false
        } catch (error: IllegalArgumentException) {
            reportFailure("Could not create source file", error)
            false
        }
    }

    fun renameSourceEntry(path: String, newName: String): Boolean {
        return try {
            val newPath = project.renameSourceEntry(path, newName)
            val updatedDocuments = _state.value.openSourceFiles.map { document ->
                if (document.path == path || document.path.startsWith("$path/")) {
                    document.copy(path = newPath + document.path.removePrefix(path))
                } else {
                    document
                }
            }
            val savedEntries = savedSources.entries.toList()
            savedEntries.filter { it.key == path || it.key.startsWith("$path/") }.forEach { entry ->
                savedSources.remove(entry.key)
                savedSources[newPath + entry.key.removePrefix(path)] = entry.value
            }
            val activePath = if (_state.value.activeSourceFile == path ||
                _state.value.activeSourceFile.startsWith("$path/")
            ) {
                newPath + _state.value.activeSourceFile.removePrefix(path)
            } else {
                _state.value.activeSourceFile
            }
            _state.value = _state.value.copy(
                sourceFiles = project.sourceFiles(),
                openSourceFiles = updatedDocuments,
                activeSourceFile = activePath,
                sourcePath = activePath.takeIf(String::isNotEmpty)
                    ?.let { project.root.resolve(it).toString() }
                    ?: _state.value.sourcePath,
                projectTree = project.projectTree(),
                status = "Renamed ${path.substringAfterLast('/')}",
            )
            true
        } catch (error: IOException) {
            reportFailure("Could not rename source entry", error)
            false
        } catch (error: SecurityException) {
            reportFailure("Could not rename source entry", error)
            false
        } catch (error: IllegalArgumentException) {
            reportFailure("Could not rename source entry", error)
            false
        }
    }

    fun deleteSourceEntry(path: String): Boolean {
        return try {
            project.deleteSourceEntry(path)
            val current = _state.value
            val updatedDocuments = current.openSourceFiles.filterNot {
                it.path == path || it.path.startsWith("$path/")
            }
            savedSources.keys
                .filter { it == path || it.startsWith("$path/") }
                .forEach(savedSources::remove)
            val activeWasDeleted = current.activeSourceFile == path ||
                current.activeSourceFile.startsWith("$path/")
            val nextPath = if (activeWasDeleted) {
                updatedDocuments.firstOrNull()?.path ?: project.sourceFiles().firstOrNull().orEmpty()
            } else {
                current.activeSourceFile
            }
            _state.value = current.copy(
                sourceFiles = project.sourceFiles(),
                openSourceFiles = updatedDocuments,
                activeSourceFile = nextPath,
                sourcePath = nextPath.takeIf(String::isNotEmpty)
                    ?.let { project.root.resolve(it).toString() }
                    ?: project.sourcePath.toString(),
                projectTree = project.projectTree(),
                status = "Deleted ${path.substringAfterLast('/')}",
            )
            if (activeWasDeleted && nextPath.isNotEmpty() &&
                updatedDocuments.none { it.path == nextPath }
            ) {
                selectSourceFile(nextPath)
            }
            true
        } catch (error: IOException) {
            reportFailure("Could not delete source entry", error)
            false
        } catch (error: SecurityException) {
            reportFailure("Could not delete source entry", error)
            false
        } catch (error: IllegalArgumentException) {
            reportFailure("Could not delete source entry", error)
            false
        }
    }

    fun updateSource(source: String) {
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

    fun save() {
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

    private fun buildProjectGradle() {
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

    private fun launchQueuedRunAfterProjectBuild() {
        val shouldRun = _state.value.runQueued
        _state.update { it.copy(isBuilding = false, isProjectBuild = false, runQueued = false) }
        if (shouldRun) compileAndRun()
    }

    fun compileAndRun() {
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

    private fun compileAndRunGradle(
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

    fun stop() {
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

    fun generateRelease() {
        val current = _state.value
        if (current.isBuilding || !current.sourceLoaded) return
        stopRequested = false
        _state.value = current.copy(
            isBuilding = true,
            buildStatus = ProjectBuildStatus.COMPILING,
            status = "Generating release...",
            output = "",
        )
        scope.launch {
            try {
                if (!saveSourceFiles(current.openSourceFiles)) {
                    _state.value = _state.value.copy(
                        isBuilding = false,
                        buildStatus = ProjectBuildStatus.PENDING_CHANGES,
                        status = "Could not save game source",
                    )
                    return@launch
                }
                refreshSourceDirtyState()

                if (!saveAssetsForRelease()) {
                    _state.value = _state.value.copy(buildStatus = ProjectBuildStatus.PENDING_CHANGES)
                    return@launch
                }

                generateReleaseGradle()
            } catch (error: Exception) {
                _state.value = _state.value.copy(buildStatus = ProjectBuildStatus.FAILED)
                reportFailure("Could not generate release", error)
            }
        }
    }

    fun exportCartridge() {
        val current = _state.value
        if (current.isBuilding || !current.sourceLoaded) return
        stopRequested = false
        _state.value = current.copy(
            isBuilding = true,
            buildStatus = ProjectBuildStatus.COMPILING,
            status = "Exporting game cartridge…",
            output = "",
        )
        scope.launch {
            try {
                if (!saveSourceFiles(current.openSourceFiles)) {
                    _state.value = _state.value.copy(
                        isBuilding = false,
                        buildStatus = ProjectBuildStatus.PENDING_CHANGES,
                        status = "Could not save game source",
                    )
                    return@launch
                }
                refreshSourceDirtyState()
                if (!saveAssetsForRelease()) {
                    _state.value = _state.value.copy(buildStatus = ProjectBuildStatus.PENDING_CHANGES)
                    return@launch
                }
                runDistributionTask("packageGameCartridge", "Cartridge exported", ".kcart")
            } catch (error: Exception) {
                _state.value = _state.value.copy(buildStatus = ProjectBuildStatus.FAILED)
                reportFailure("Could not export game cartridge", error)
            }
        }
    }

    private suspend fun runDistributionTask(task: String, successLabel: String, extension: String) {
        val exitCode = gradleRunner.run(
            project.root,
            task,
            onStarted = { if (stopRequested) gradleRunner.stop() },
            onOutput = ::appendOutput,
        )
        if (exitCode != 0) {
            _state.value = _state.value.copy(
                isBuilding = false,
                buildStatus = ProjectBuildStatus.FAILED,
                status = "$successLabel failed (exit $exitCode)",
            )
            return
        }
        val outputDirectory = project.root.resolve("build/distributions")
        val archive = Files.list(outputDirectory).use { stream ->
            stream.filter { it.fileName.toString().endsWith(extension, ignoreCase = true) }
                .max(Comparator.comparingLong { path -> Files.getLastModifiedTime(path).toMillis() })
                .orElseThrow { IOException("Could not find generated $extension archive") }
        }
        _state.value = _state.value.copy(
            isBuilding = false,
            buildStatus = ProjectBuildStatus.COMPILED,
            status = "$successLabel: ${archive.fileName}",
            output = _state.value.output + "$successLabel saved to $archive\n",
        )
    }

    private suspend fun generateReleaseGradle() {
        val releaseTask = "packageGameRelease"
        val exitCode = gradleRunner.run(
            project.root,
            releaseTask,
            onStarted = { if (stopRequested) gradleRunner.stop() },
            onOutput = ::appendOutput,
        )

        if (exitCode == 0) {
            val releaseDir = project.root.resolve("release")
            Files.createDirectories(releaseDir)

            val archive = Files.list(releaseDir).use { stream ->
                stream.filter { it.fileName.toString().endsWith(".zip") }
                    .max(Comparator.comparingLong { path ->
                        Files.getLastModifiedTime(path).toMillis()
                    })
                    .orElseThrow { IOException("Could not find generated release ZIP") }
            }
            _state.value = _state.value.copy(
                isBuilding = false,
                buildStatus = ProjectBuildStatus.COMPILED,
                status = "Release generated: ${archive.fileName}",
                output = (_state.value.output +
                    "Release saved to $releaseDir\n" +
                    "The ZIP contains the game and its own Java runtime.\n"),
            )
        } else {
            _state.value = _state.value.copy(
                isBuilding = false,
                buildStatus = ProjectBuildStatus.FAILED,
                status = "Release failed (exit $exitCode)",
            )
        }
    }

    fun hasUnsavedChanges(): Boolean =
        _state.value.sourceDirty ||
            spriteSheetEditor?.state?.value?.hasUnsavedChanges == true ||
            tileMapEditor?.state?.value?.hasUnsavedChanges == true

    /**
     * Saves all modified project files before the user leaves the project.
     */
    suspend fun saveProjectBeforeLeaving(): Boolean {
        val editor = spriteSheetEditor
        val mapEditor = tileMapEditor
        return withContext(Dispatchers.IO) {
            try {
                if (!saveSourceFiles(_state.value.openSourceFiles)) return@withContext false
                if (editor?.state?.value?.hasUnsavedChanges == true) editor.saveAssets()
                if (mapEditor?.state?.value?.hasUnsavedChanges == true) mapEditor.save()
                refreshSourceDirtyState()
                true
            } catch (error: IOException) {
                reportFailure("Could not save project changes", error)
                false
            } catch (error: SecurityException) {
                reportFailure("Could not save project changes", error)
                false
            } catch (error: IllegalStateException) {
                reportFailure("Could not save project changes", error)
                false
            }
        }
    }

    fun dispose() {
        stop()
        scope.cancel()
    }

    private fun appendOutput(text: String) {
        _state.update { it.copy(
            output = (it.output + text).takeLast(MAX_OUTPUT_LENGTH)
        )}
    }

    private fun saveSourceFiles(documents: List<SourceDocument>): Boolean {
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

    private fun saveEditorDocument(path: String, content: String) {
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

    private fun refreshSourceDirtyState(status: String? = null) {
        val current = _state.value
        _state.value = current.copy(
            openSourceFiles = current.openSourceFiles.map { document ->
                document.copy(isDirty = document.content != savedSources[document.path])
            },
            status = status ?: current.status,
        )
    }

    private fun reportFailure(status: String, error: Exception) {
        _state.value = _state.value.copy(
            isBuilding = false,
            status = status,
            output = (_state.value.output + "$status: ${error.message}\n").takeLast(MAX_OUTPUT_LENGTH),
        )
    }

    private fun reportOpenFolderFailure(error: Exception) {
        val message = error.message ?: error.javaClass.simpleName
        _state.value = _state.value.copy(
            status = "Could not open project folder",
            output = (_state.value.output + "Could not open project folder: $message\n")
                .takeLast(MAX_OUTPUT_LENGTH),
        )
    }

    private fun saveEditorAssetsForBuild(): Boolean {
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
    private fun saveAssetsForRelease(): Boolean {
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

    private fun reportSpriteSheetLoadFailure(error: Exception) {
        _state.value = _state.value.copy(
            spritesheetError = error.message ?: error.javaClass.simpleName,
            status = "Could not load spritesheet",
            output = (_state.value.output + "Could not load spritesheet: ${error.message}\n")
                .takeLast(MAX_OUTPUT_LENGTH),
        )
    }

    private fun reportTileMapLoadFailure(error: Exception) {
        _state.value = _state.value.copy(
            tileMapError = error.message ?: error.javaClass.simpleName,
            status = "Could not load tile map",
            output = (_state.value.output + "Could not load tile map: ${error.message}\n")
                .takeLast(MAX_OUTPUT_LENGTH),
        )
    }

    private fun reportProjectSwitchFailure(reason: String) {
        val message = "Invalid project: $reason"
        _state.value = _state.value.copy(
            status = "Invalid project",
            output = (_state.value.output + "$message\n").takeLast(MAX_OUTPUT_LENGTH),
        )
    }

    private fun reportProjectSwitchBlocked(reason: String) {
        _state.value = _state.value.copy(
            status = "Cannot open project",
            output = (_state.value.output + "$reason\n").takeLast(MAX_OUTPUT_LENGTH),
        )
    }

    private fun runTask(): String = "run"

    private fun prepareTask(): String = "classes"

    private fun prepareBuild() {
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

    private companion object {
        const val MAX_OUTPUT_LENGTH = 50_000
    }
}
