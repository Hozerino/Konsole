package ide.compose.application.ports

import java.nio.file.Path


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
