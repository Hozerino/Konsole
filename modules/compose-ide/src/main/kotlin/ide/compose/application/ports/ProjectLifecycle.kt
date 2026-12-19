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

interface ProjectLifecycle {
    fun requiresMigration(projectPath: Path, currentReleaseVersion: String): Boolean
    fun validateProjectRoot(projectPath: Path): String?
    fun openProject(
        projectPath: Path,
        migrate: Boolean,
        bundledEngineLibrary: Path,
        currentReleaseVersion: String,
        openWithoutUpdating: Boolean = false,
        forceUpdate: Boolean = false,
    ): ProjectWorkspace
    fun createProject(spec: NewProjectSpec, templateDirectory: Path): ProjectWorkspace
}
