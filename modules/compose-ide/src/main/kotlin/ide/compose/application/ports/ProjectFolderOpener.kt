package ide.compose.application.ports

import java.nio.file.Path

fun interface ProjectFolderOpener {
    fun open(path: Path)
}
