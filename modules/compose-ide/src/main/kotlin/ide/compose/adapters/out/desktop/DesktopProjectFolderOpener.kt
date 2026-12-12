package ide.compose.adapters.out.desktop

import ide.compose.application.ports.ProjectFolderOpener
import java.awt.Desktop
import java.io.IOException
import java.nio.file.Path

class DesktopProjectFolderOpener : ProjectFolderOpener {
    override fun open(path: Path) {
        if (!Desktop.isDesktopSupported()) {
            throw IOException("This system does not support opening folders from the IDE.")
        }
        val desktop = Desktop.getDesktop()
        if (!desktop.isSupported(Desktop.Action.OPEN)) {
            throw IOException("This system does not support opening folders from the IDE.")
        }
        desktop.open(path.toFile())
    }
}
