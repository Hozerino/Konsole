package ide.compose.application.ports

import ide.compose.domain.ProjectTreeNode

/** Game source files and the editable source-folder tree. */
interface ProjectSources {
    fun sourceFiles(): List<String>
    fun readSource(projectRelativePath: String): String
    fun createSourceFile(fileName: String): String
    fun projectTree(): List<ProjectTreeNode>
    fun renameSourceEntry(projectRelativePath: String, newName: String): String
    fun deleteSourceEntry(projectRelativePath: String)
}
