package ide.compose

import ide.compose.application.controller.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.window.Window
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import ide.compose.application.controller.IdeController
import ide.compose.application.controller.ProjectStartController
import ide.compose.adapters.out.desktop.DesktopProjectFolderOpener
import ide.compose.adapters.out.process.ProcessGradleTaskRunner
import ide.compose.adapters.out.filesystem.ProjectRepositoryLifecycle
import ide.compose.domain.ApiDocumentation
import ide.compose.domain.ProjectPropertiesDocument
import ide.compose.infrastructure.FileRecentProjectsCache
import ide.compose.infrastructure.IdePaths
import ide.compose.infrastructure.IdeThemeStore
import ide.compose.ui.shell.IdeWindow
import ide.compose.ui.workspace.ProjectStartMode
import ide.compose.ui.components.StudioAppTheme
import ide.compose.ui.components.StudioThemeResolver
import ide.compose.ui.components.ThemeSettingsDialog
import ide.compose.ui.workspace.ProjectStartScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun main(args: Array<String>) {
    if (args.contains("--check")) {
        checkInstallation()
        return
    }
    launchIde()
}

private fun checkInstallation() {
    val paths = IdePaths.resolve()
    val errors = paths.validationErrors()
    if (errors.isEmpty()) {
        println("FantasyKonsole IDE layout OK")
        println("  Install     : ${paths.installDirectory}")
        println("  Projects    : ${paths.projectsDirectory}")
        println("  Template    : ${paths.templateDirectory}")
        println("  Java        : ${paths.javaHome}")
        paths.gradleUserHome?.let { println("  Gradle home : $it") }
        return
    }
    System.err.println("FantasyKonsole IDE layout is incomplete:")
    errors.forEach { System.err.println("  - $it") }
    kotlin.system.exitProcess(1)
}

private fun launchIde() = application {
    val paths = remember { IdePaths.resolve() }
    val projectLifecycle = remember { ProjectRepositoryLifecycle() }
    val projectStartController = remember(paths) {
        ProjectStartController(
            projectLifecycle,
            paths.templateDirectory,
            paths.releaseVersion,
            FileRecentProjectsCache(paths.cacheFile),
        )
    }
    var controller by remember { mutableStateOf<IdeController?>(null) }
    var closePromptVisible by remember { mutableStateOf(false) }
    var savingBeforeClose by remember { mutableStateOf(false) }
    var uiZoom by remember { mutableStateOf(1f) }
    var projectStartMode by remember { mutableStateOf(ProjectStartMode.CHOOSE) }
    val themeStore = remember(paths) { IdeThemeStore(paths.themeFile) }
    var themeSettings by remember(themeStore) { mutableStateOf(themeStore.load()) }
    var settingsDialogVisible by remember { mutableStateOf(false) }
    var projectProperties by remember { mutableStateOf<ProjectPropertiesDocument?>(null) }
    val activeTheme = remember(themeSettings) { StudioThemeResolver.resolve(themeSettings) }
    val scope = rememberCoroutineScope()

    fun closeApplication() {
        controller?.dispose()
        exitApplication()
    }

    Window(
        onCloseRequest = {
            val active = controller
            if (active?.hasUnsavedChanges() == true) {
                closePromptVisible = true
            } else {
                closeApplication()
            }
        },
        state = rememberWindowState(size = DpSize(1280.dp, 900.dp)),
        title = "Konsole IDE",
    ) {
        LaunchedEffect(Unit) {
            window.minimumSize = java.awt.Dimension(1024, 680)
        }
        LaunchedEffect(Unit) {
            withContext(Dispatchers.Default) {
                ApiDocumentation.warmUp()
            }
        }
        val density = LocalDensity.current
        Box(
            Modifier.fillMaxSize().pointerInput(uiZoom) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (event.type == PointerEventType.Scroll &&
                            event.keyboardModifiers.isCtrlPressed
                        ) {
                            val scroll = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                            if (scroll != 0f) {
                                uiZoom = (uiZoom + if (scroll < 0f) ZOOM_STEP else -ZOOM_STEP)
                                    .coerceIn(MIN_ZOOM, MAX_ZOOM)
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
            },
        ) {
            CompositionLocalProvider(
                LocalDensity provides Density(
                    density.density * uiZoom,
                    density.fontScale * UI_FONT_SCALE,
                ),
            ) {
                StudioAppTheme(theme = activeTheme) {
                    val activeController = controller
                    if (activeController == null) {
                        ProjectStartScreen(
                            projectsDirectory = paths.projectsDirectory.toString(),
                            controller = projectStartController,
                            releaseVersion = paths.releaseVersion,
                            initialMode = projectStartMode,
                            onProjectReady = { project, updated ->
                                controller = IdeController(
                                    project = project,
                                    gradleRunner = ProcessGradleTaskRunner(paths),
                                    projectFolderOpener = DesktopProjectFolderOpener(),
                                    projectLifecycle = projectLifecycle,
                                    bundledEngineLibrary = paths.templateDirectory.resolve("libs/konsole_runner.jar"),
                                    currentReleaseVersion = paths.releaseVersion,
                                    skipInitialBuild = updated,
                                )
                                projectStartMode = ProjectStartMode.CHOOSE
                            },
                            onOpenSettings = {
                                projectProperties = null
                                settingsDialogVisible = true
                            },
                        )
                    } else {
                        IdeWindow(
                            controller = activeController,
                            releaseVersion = paths.releaseVersion,
                            onStartAnotherProject = {
                                activeController.dispose()
                                controller = null
                                projectStartMode = ProjectStartMode.CREATE
                            },
                            onOpenAnotherProject = {
                                activeController.dispose()
                                controller = null
                                projectStartMode = ProjectStartMode.OPEN
                            },
                            closePromptVisible = closePromptVisible,
                            savingBeforeClose = savingBeforeClose,
                            onSaveAndClose = {
                                if (!savingBeforeClose) {
                                    savingBeforeClose = true
                                    scope.launch {
                                        val saved = activeController.saveProjectBeforeLeaving()
                                        savingBeforeClose = false
                                        if (saved) {
                                            closePromptVisible = false
                                            closeApplication()
                                        }
                                    }
                                }
                            },
                            onDiscardAndClose = {
                                closePromptVisible = false
                                closeApplication()
                            },
                            onCancelClose = { closePromptVisible = false },
                            onOpenSettings = {
                                projectProperties = activeController.projectPropertiesDocument()
                                settingsDialogVisible = true
                            },
                        )
                    }
                    if (settingsDialogVisible) {
                        ThemeSettingsDialog(
                            currentSettings = themeSettings,
                            projectProperties = projectProperties,
                            projectNeedsUpdate = activeController?.state?.value?.projectNeedsUpdate == true,
                            onSaveProjectProperties = { content ->
                                activeController?.saveProjectPropertiesFromSettings(content)
                                    ?: "Open a project to edit its settings."
                            },
                            onForceUpdateProject = {
                                val controller = activeController
                                if (controller == null) {
                                    "Open a project to update it."
                                } else {
                                    val error = controller.forceUpdateProject()
                                    if (error == null) {
                                        settingsDialogVisible = false
                                        projectProperties = null
                                    }
                                    error
                                }
                            },
                            onCancel = {
                                settingsDialogVisible = false
                                projectProperties = null
                            },
                            onApply = { updated ->
                                val clean = updated.sanitized()
                                themeSettings = clean
                                themeStore.save(clean)
                                settingsDialogVisible = false
                                projectProperties = null
                            },
                        )
                    }
                }
            }
        }
    }
}

private const val MIN_ZOOM = 0.75f
private const val MAX_ZOOM = 1.5f
private const val ZOOM_STEP = 0.05f
private const val UI_FONT_SCALE = 1.15f
