package ide.compose.application.controller

import ide.compose.application.ports.NewProjectSpec
import ide.compose.application.ports.ProjectCompatibility
import ide.compose.application.ports.ProjectCreator
import ide.compose.application.ports.ProjectIdentity
import ide.compose.application.ports.ProjectLifecycle
import ide.compose.application.ports.ProjectOpener
import ide.compose.application.ports.ProjectWorkspace
import ide.compose.application.ports.RecentProjectStore
import ide.compose.domain.RecentProject
import java.nio.file.Path

class ProjectStartController(
    projectLifecycle: ProjectLifecycle,
    private val templateDirectory: Path,
    private val currentReleaseVersion: String,
    private val recentProjectStore: RecentProjectStore,
) {
    private val projectCompatibility: ProjectCompatibility = projectLifecycle
    private val projectOpener: ProjectOpener = projectLifecycle
    private val projectCreator: ProjectCreator = projectLifecycle

    fun requiresMigration(path: Path): Boolean =
        projectCompatibility.requiresMigration(path, currentReleaseVersion)

    fun validateProjectRoot(path: Path): String? = projectCompatibility.validateProjectRoot(path)

    fun recentProjects(): List<RecentProject> = recentProjectStore.load()

    fun openProject(
        path: Path,
        migrate: Boolean = false,
        openWithoutUpdating: Boolean = false,
    ): ProjectWorkspace {
        val workspace = projectOpener.openProject(
            projectPath = path,
            migrate = migrate,
            bundledEngineLibrary = templateDirectory.resolve("libs/konsole_runner.jar"),
            currentReleaseVersion = currentReleaseVersion,
            openWithoutUpdating = openWithoutUpdating,
        )
        rememberRecent(workspace)
        return workspace
    }

    fun createProject(
        projectsDirectory: Path,
        projectName: String,
        screenWidth: Int,
        screenHeight: Int,
        sheetWidth: Int,
        sheetHeight: Int,
        palette: List<konsole.PaletteEntry>,
    ): ProjectWorkspace {
        val workspace = projectCreator.createProject(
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
        rememberRecent(workspace)
        return workspace
    }

    private fun rememberRecent(workspace: ProjectIdentity) {
        runCatching {
            recentProjectStore.record(
                RecentProject(
                    name = workspace.projectName,
                    version = workspace.projectVersion,
                    path = workspace.root.toString(),
                ),
            )
        }
    }
}
