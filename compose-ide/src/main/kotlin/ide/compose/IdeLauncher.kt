package ide.compose

import androidx.compose.ui.window.Window
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import ide.compose.application.IdeController
import ide.compose.infrastructure.ProjectRepository
import ide.compose.ui.IdeWindow
import ide.compose.ui.ProjectStartScreen
import java.nio.file.Paths

fun main() = application {
    var controller by remember { mutableStateOf<IdeController?>(null) }
    Window(
        onCloseRequest = {
            controller?.dispose()
            exitApplication()
        },
        state = rememberWindowState(size = DpSize(1280.dp, 900.dp)),
        title = "Konsole IDE — Compose",
    ) {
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
            IdeWindow(activeController)
        }
    }
}
