package ide.compose.application.ports

import java.nio.file.Path


interface ProjectLayout {
    val sourcePath: Path
    val spritesheetPath: Path
    val palettePath: Path
    val tileFlagsPath: Path
    val tileMapPath: Path
}
