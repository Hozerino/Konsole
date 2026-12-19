package ide.compose.adapters.out.filesystem

import ide.compose.application.ports.NewProjectSpec
import ide.compose.application.ports.ProjectLifecycle
import ide.compose.application.ports.ProjectWorkspace
import ide.compose.infrastructure.ProjectRepository
import java.nio.file.Path

class ProjectRepositoryLifecycle : ProjectLifecycle {
    override fun requiresMigration(projectPath: Path, currentReleaseVersion: String): Boolean =
        ProjectRepository.requiresMigration(projectPath, currentReleaseVersion)

    override fun validateProjectRoot(projectPath: Path): String? =
        ProjectRepository.validateProjectRoot(projectPath)

    override fun openProject(
        projectPath: Path,
        migrate: Boolean,
        bundledEngineLibrary: Path,
        currentReleaseVersion: String,
        openWithoutUpdating: Boolean,
        forceUpdate: Boolean,
    ): ProjectWorkspace = ProjectRepository.openProject(
        projectPath = projectPath,
        migrateLegacy = migrate,
        bundledEngineLibrary = bundledEngineLibrary,
        currentReleaseVersion = currentReleaseVersion,
        openWithoutUpdating = openWithoutUpdating,
        forceUpdate = forceUpdate,
    )

    override fun createProject(spec: NewProjectSpec, templateDirectory: Path): ProjectWorkspace =
        ProjectRepository.createProject(
            projectsDirectory = spec.projectsDirectory,
            projectName = spec.projectName,
            templateDirectory = templateDirectory,
            screenWidth = spec.screenWidth,
            screenHeight = spec.screenHeight,
            sheetWidth = spec.sheetWidth,
            sheetHeight = spec.sheetHeight,
            palette = spec.palette,
            currentReleaseVersion = spec.currentReleaseVersion,
        )
}
