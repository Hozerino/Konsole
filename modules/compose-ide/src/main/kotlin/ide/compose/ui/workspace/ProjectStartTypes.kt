package ide.compose.ui.workspace

import ide.compose.ui.components.*
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import konsole.PaletteFormat

enum class ProjectStartMode {
    CHOOSE,
    CREATE,
    OPEN,
}

internal class NewProjectDraft(projectsDirectory: String) {
    var mode by mutableStateOf(ProjectStartMode.CHOOSE)
    var name by mutableStateOf("MyGame")
    var projectsPath by mutableStateOf(projectsDirectory)
    var screenWidth by mutableStateOf("64")
    var screenHeight by mutableStateOf("64")
    var sheetWidth by mutableStateOf("128")
    var sheetHeight by mutableStateOf("128")
    var paletteEntries by mutableStateOf(PaletteFormat.DEFAULT.toList())
    var selectedPaletteIndex by mutableStateOf(0)
    var errorMessage by mutableStateOf<String?>(null)
    var openErrorMessage by mutableStateOf<String?>(null)
    var pendingOpenPath by mutableStateOf<String?>(null)
    var showOpenDialog by mutableStateOf(false)
    var showMigrationDialog by mutableStateOf(false)
    var isPickingProject by mutableStateOf(false)
}
