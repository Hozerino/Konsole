package ide.compose.application.ports

import java.nio.file.Path

/** Creates a new project workspace from the staged template. */
interface ProjectCreator {
    fun createProject(spec: NewProjectSpec, templateDirectory: Path): ProjectWorkspace
}
