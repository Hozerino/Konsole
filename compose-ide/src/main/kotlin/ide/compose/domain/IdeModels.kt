package ide.compose.domain

/**
 * How a bundled game project is built.
 *
 * LITE projects contain only sources, assets, and jars. They are compiled
 * directly with the bundled Kotlin compiler. FAT projects add Gradle so the
 * user can declare additional dependencies.
 */
enum class ProjectType {
    LITE,
    FAT,
}

enum class IdeScreen(val label: String) {
    CODE("Code"),
    SPRITESHEET("Spritesheet"),
    API("API"),
}

data class ApiEntry(
    val category: String,
    val name: String,
    val signature: String,
    val description: String,
    val example: String,
)

data class IdeUiState(
    val screen: IdeScreen = IdeScreen.CODE,
    val sourceFiles: List<String> = emptyList(),
    val openSourceFiles: List<SourceDocument> = emptyList(),
    val activeSourceFile: String = "",
    val projectTree: List<ProjectTreeNode> = emptyList(),
    val externalEditorEnabled: Boolean = false,
    val projectPath: String = "",
    val sourcePath: String = "",
    val spritesheetPath: String = "",
    val spritesheetError: String? = null,
    val status: String = "Loading project…",
    val output: String = "",
    val isBuilding: Boolean = false,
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

data class SourceDocument(
    val path: String,
    val content: String,
    val isDirty: Boolean = false,
)

data class ProjectTreeNode(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val children: List<ProjectTreeNode> = emptyList(),
)
