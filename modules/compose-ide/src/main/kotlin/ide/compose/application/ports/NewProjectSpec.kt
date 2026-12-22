package ide.compose.application.ports

import konsole.PaletteEntry
import java.nio.file.Path

data class NewProjectSpec(
    val projectsDirectory: Path,
    val projectName: String,
    val screenWidth: Int,
    val screenHeight: Int,
    val sheetWidth: Int,
    val sheetHeight: Int,
    val palette: List<PaletteEntry>,
    val currentReleaseVersion: String,
)
