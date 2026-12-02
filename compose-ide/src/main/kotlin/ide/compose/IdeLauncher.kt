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
import ide.compose.infrastructure.ProjectRepository
import ide.compose.ui.IdeWindow
import ide.compose.ui.ProjectStartScreen
import java.nio.file.Paths
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun main() = application {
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
            val projectsDirectory = System.getProperty("konsole.projectsDir")
                ?: Paths.get(System.getProperty("user.dir"), "Projects").toString()
            val templateDirectory = System.getProperty("konsole.templateDir")
                ?: Paths.get(System.getProperty("user.dir"), "release", "template").toString()
            ProjectStartScreen(
                projectsDirectory = projectsDirectory,
                templateDirectory = templateDirectory,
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
