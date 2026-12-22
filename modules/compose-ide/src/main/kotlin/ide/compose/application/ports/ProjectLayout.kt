package ide.compose.application.ports

import java.nio.file.Path

/** Paths of the project files that the IDE reads and writes directly. */
interface ProjectLayout {
    val sourcePath: Path
    val spritesheetPath: Path
    val palettePath: Path
    val tileFlagsPath: Path
    val tileMapPath: Path
}
