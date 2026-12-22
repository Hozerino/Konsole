package ide.compose.application.ports

import java.nio.file.Path


interface ProjectCompatibility {
    fun requiresMigration(projectPath: Path, currentReleaseVersion: String): Boolean
    fun validateProjectRoot(projectPath: Path): String?
}
