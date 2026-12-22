package ide.compose.application.ports

import java.nio.file.Path

/** Opens an existing project folder as a workspace. */
interface ProjectOpener {
    fun openProject(
        projectPath: Path,
        migrate: Boolean,
        bundledEngineLibrary: Path,
        currentReleaseVersion: String,
        openWithoutUpdating: Boolean = false,
        forceUpdate: Boolean = false,
    ): ProjectWorkspace
}
