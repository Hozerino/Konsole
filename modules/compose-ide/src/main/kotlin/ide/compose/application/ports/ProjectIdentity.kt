package ide.compose.application.ports

import java.nio.file.Path


interface ProjectIdentity {
    val root: Path
    val projectName: String
    val projectVersion: String
}
