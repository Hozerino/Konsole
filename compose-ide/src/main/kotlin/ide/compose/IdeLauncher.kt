package ide.compose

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
import ide.compose.application.IdeController
import ide.compose.domain.ApiDocumentation
import ide.compose.infrastructure.IdePaths
import ide.compose.infrastructure.ProjectRepository
import ide.compose.ui.IdeWindow
import ide.compose.ui.ProjectStartScreen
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
        println("  FAT template: ${paths.fatTemplateDirectory}")
        println("  LITE template: ${paths.liteTemplateDirectory}")
        println("  Kotlin tools: ${paths.kotlinCompilerDirectory}")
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
    val scope = rememberCoroutineScope()

    fun closeApplication() {
        controller?.dispose()
        exitApplication()
    }

    Window(
        onCloseRequest = {
            val active = controller
            if (active?.hasUnsavedSpritesheetChanges() == true) {
                closePromptVisible = true
            } else {
                closeApplication()
            }
        },
        state = rememberWindowState(size = DpSize(1280.dp, 900.dp)),
        title = "Konsole IDE — Compose",
    ) {
        LaunchedEffect(Unit) {
            withContext(Dispatchers.Default) {
                ApiDocumentation.warmUp()
            }
        }
        val activeController = controller
        if (activeController == null) {
            ProjectStartScreen(
                projectsDirectory = paths.projectsDirectory.toString(),
                fatTemplateDirectory = paths.fatTemplateDirectory.toString(),
                liteTemplateDirectory = paths.liteTemplateDirectory.toString(),
                onProjectReady = { project ->
                    controller = IdeController(project)
                },
            )
        } else {
            IdeWindow(
                controller = activeController,
                closePromptVisible = closePromptVisible,
                savingBeforeClose = savingBeforeClose,
                onSaveAndClose = {
                    if (!savingBeforeClose) {
                        savingBeforeClose = true
                        scope.launch {
                            val saved = activeController.saveSpritesheetBeforeClosing()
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
