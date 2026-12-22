package ide.compose.application.ports

import java.nio.file.Path

/** Checks whether a project is compatible with the current IDE release. */
interface ProjectCompatibility {
    fun requiresMigration(projectPath: Path, currentReleaseVersion: String): Boolean
    fun validateProjectRoot(projectPath: Path): String?
}
