package ide.compose.application.ports

import java.nio.file.Path


interface ProjectCreator {
    fun createProject(spec: NewProjectSpec, templateDirectory: Path): ProjectWorkspace
}
