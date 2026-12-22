package ide.compose.application.ports

import ide.compose.domain.ProjectAsset
import ide.compose.domain.ProjectAssetKind


interface ProjectAssets {
    fun projectAssets(): List<ProjectAsset>
    fun textAssetPath(kind: ProjectAssetKind): String
    fun readTextAsset(kind: ProjectAssetKind): String
    fun saveEditorDocument(projectRelativePath: String, content: String)
}
