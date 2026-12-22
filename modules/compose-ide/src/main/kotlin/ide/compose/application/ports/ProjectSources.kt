package ide.compose.application.ports

import ide.compose.domain.ProjectTreeNode


interface ProjectSources {
    fun sourceFiles(): List<String>
    fun readSource(projectRelativePath: String): String
    fun createSourceFile(fileName: String): String
    fun projectTree(): List<ProjectTreeNode>
    fun renameSourceEntry(projectRelativePath: String, newName: String): String
    fun deleteSourceEntry(projectRelativePath: String)
}
