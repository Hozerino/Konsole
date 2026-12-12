package ide.compose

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
import ide.compose.application.IdeController
import ide.compose.domain.ApiDocumentation
import ide.compose.infrastructure.IdePaths
import ide.compose.infrastructure.ProjectRepository
import ide.compose.ui.IdeWindow
import ide.compose.ui.ProjectStartScreen
import ide.compose.ui.ProjectStartMode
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
    var controller by remember { mutableStateOf<IdeController?>(null) }
    var closePromptVisible by remember { mutableStateOf(false) }
    var savingBeforeClose by remember { mutableStateOf(false) }
    var uiZoom by remember { mutableStateOf(1f) }
    var projectStartMode by remember { mutableStateOf(ProjectStartMode.CHOOSE) }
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
                    density.fontScale,
                ),
            ) {
                val activeController = controller
                if (activeController == null) {
                    ProjectStartScreen(
                        projectsDirectory = paths.projectsDirectory.toString(),
                        templateDirectory = paths.templateDirectory.toString(),
                        currentReleaseVersion = paths.releaseVersion,
                        initialMode = projectStartMode,
                        onProjectReady = { project ->
                            controller = IdeController(project, paths.releaseVersion)
                            projectStartMode = ProjectStartMode.CHOOSE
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
                    )
                }
            }
        }
    }
}

private const val MIN_ZOOM = 0.75f
private const val MAX_ZOOM = 1.5f
private const val ZOOM_STEP = 0.05f
