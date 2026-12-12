package ide.compose.application.controller

import ide.compose.application.ports.NewProjectSpec
import ide.compose.application.ports.ProjectLifecycle
import ide.compose.application.ports.ProjectWorkspace
import java.nio.file.Path

class ProjectStartController(
    private val projectLifecycle: ProjectLifecycle,
    private val templateDirectory: Path,
    private val currentReleaseVersion: String,
) {
    fun requiresMigration(path: Path): Boolean =
        projectLifecycle.requiresMigration(path, currentReleaseVersion)

    fun validateProjectRoot(path: Path): String? = projectLifecycle.validateProjectRoot(path)

    fun openProject(path: Path, migrate: Boolean = false): ProjectWorkspace =
        projectLifecycle.openProject(
            projectPath = path,
            migrate = migrate,
            bundledEngineLibrary = templateDirectory.resolve("libs/konsole_runner.jar"),
            currentReleaseVersion = currentReleaseVersion,
        )

    fun createProject(
        projectsDirectory: Path,
        projectName: String,
        screenWidth: Int,
        screenHeight: Int,
        sheetWidth: Int,
        sheetHeight: Int,
        palette: List<konsole.PaletteEntry>,
    ): ProjectWorkspace = projectLifecycle.createProject(
        spec = NewProjectSpec(
            projectsDirectory = projectsDirectory,
            projectName = projectName,
            screenWidth = screenWidth,
            screenHeight = screenHeight,
            sheetWidth = sheetWidth,
            sheetHeight = sheetHeight,
            palette = palette,
            currentReleaseVersion = currentReleaseVersion,
        ),
        templateDirectory = templateDirectory,
    )
}
