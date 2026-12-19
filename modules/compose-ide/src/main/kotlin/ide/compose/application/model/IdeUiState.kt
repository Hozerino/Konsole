package ide.compose.application.model

import ide.compose.domain.ApiEntry
import ide.compose.domain.ProjectAsset
import ide.compose.domain.ProjectSettings
import ide.compose.domain.ProjectTreeNode
import ide.compose.domain.SourceDocument

enum class IdeScreen(val label: String) {
    CODE("Code"),
    SPRITESHEET("Spritesheet"),
    TILEMAP("Map"),
    API("API"),
}

enum class ProjectBuildStatus {
    PENDING_CHANGES,
    COMPILING,
    COMPILED,
    FAILED,
}

data class IdeUiState(
    val screen: IdeScreen = IdeScreen.CODE,
    val selectedApiEntry: ApiEntry? = null,
    val sourceFiles: List<String> = emptyList(),
    val openSourceFiles: List<SourceDocument> = emptyList(),
    val activeSourceFile: String = "",
    val projectTree: List<ProjectTreeNode> = emptyList(),
    val projectAssets: List<ProjectAsset> = emptyList(),
    val projectSettings: ProjectSettings = ProjectSettings(),
    val projectNeedsUpdate: Boolean = false,
    val externalEditorEnabled: Boolean = false,
    val projectPath: String = "",
    val sourcePath: String = "",
    val spritesheetPath: String = "",
    val spritesheetError: String? = null,
    val tileMapError: String? = null,
    val status: String = "Loading project…",
    val output: String = "",
    val isBuilding: Boolean = false,
    val isProjectBuild: Boolean = false,
    val runQueued: Boolean = false,
    val buildStatus: ProjectBuildStatus = ProjectBuildStatus.PENDING_CHANGES,
    val gameStatus: String = "Stopped",
) {
    val activeSourceDocument: SourceDocument?
        get() = openSourceFiles.find { it.path == activeSourceFile }
    val source: String
        get() = activeSourceDocument?.content.orEmpty()
    val sourceLoaded: Boolean
        get() = activeSourceDocument != null
    val sourceDirty: Boolean
        get() = openSourceFiles.any(SourceDocument::isDirty)
}
