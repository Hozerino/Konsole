package ide.compose.application.ports

import java.nio.file.Path

/** Stable identity of an opened project. */
interface ProjectIdentity {
    val root: Path
    val projectName: String
    val projectVersion: String
}
