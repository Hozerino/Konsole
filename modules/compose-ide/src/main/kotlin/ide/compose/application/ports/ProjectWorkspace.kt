package ide.compose.application.ports

import ide.compose.domain.ProjectAsset
import ide.compose.domain.ProjectAssetKind
import ide.compose.domain.ProjectSettings
import ide.compose.domain.ProjectTreeNode
import java.nio.file.Path

interface ProjectWorkspace {
    val root: Path
    val projectName: String
    val projectVersion: String
    val sourcePath: Path
    val spritesheetPath: Path
    val palettePath: Path
    val tileFlagsPath: Path
    val tileMapPath: Path

    fun sourceFiles(): List<String>
    fun readSource(projectRelativePath: String): String
    fun createSourceFile(fileName: String): String
    fun projectTree(): List<ProjectTreeNode>
    fun projectAssets(): List<ProjectAsset>
    fun readSettings(): ProjectSettings
    fun saveSettings(settings: ProjectSettings)
    fun textAssetPath(kind: ProjectAssetKind): String
    fun readTextAsset(kind: ProjectAssetKind): String
    fun saveEditorDocument(projectRelativePath: String, content: String)
    fun saveProjectProperties(content: String): ProjectSettings
    fun renameSourceEntry(projectRelativePath: String, newName: String): String
    fun deleteSourceEntry(projectRelativePath: String)
}
