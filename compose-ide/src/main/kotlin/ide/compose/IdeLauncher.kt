package ide.compose

import androidx.compose.ui.window.Window
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import ide.compose.application.IdeController
import ide.compose.ui.IdeWindow
import ide.compose.infrastructure.ProjectRepository

fun main() = application {
    val controller = IdeController(ProjectRepository.fromSystemProperties())
    Window(
        onCloseRequest = {
            controller.dispose()
            exitApplication()
        },
        state = rememberWindowState(size = DpSize(1280.dp, 900.dp)),
        title = "Konsole IDE — Compose",
    ) {
        IdeWindow(controller)
    }
}
