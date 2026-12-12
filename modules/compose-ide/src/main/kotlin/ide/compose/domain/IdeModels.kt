package ide.compose.domain

enum class IdeScreen(val label: String) {
    CODE("Code"),
    SPRITESHEET("Spritesheet"),
    TILEMAP("Map"),
    API("API"),
}

data class ApiEntry(
    val category: String,
    val name: String,
    val signature: String,
    val description: String,
    val example: String,
    val ownerType: String = category,
)

data class IdeUiState(
    val screen: IdeScreen = IdeScreen.CODE,
    val selectedApiEntry: ApiEntry? = null,
    val sourceFiles: List<String> = emptyList(),
    val openSourceFiles: List<SourceDocument> = emptyList(),
    val activeSourceFile: String = "",
    val projectTree: List<ProjectTreeNode> = emptyList(),
    val projectAssets: List<ProjectAsset> = emptyList(),
    val projectSettings: ProjectSettings = ProjectSettings(),
    val externalEditorEnabled: Boolean = false,
    val projectPath: String = "",
    val sourcePath: String = "",
    val spritesheetPath: String = "",
    val spritesheetError: String? = null,
    val tileMapError: String? = null,
    val status: String = "Loading project…",
    val output: String = "",
    val isBuilding: Boolean = false,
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

data class SourceDocument(
    val path: String,
    val content: String,
    val isDirty: Boolean = false,
    val isEditable: Boolean = true,
)

data class ProjectTreeNode(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val children: List<ProjectTreeNode> = emptyList(),
)

enum class ProjectAssetKind {
    SPRITESHEET,
    PALETTE,
    TILEMAP,
    TILEFLAGS,
    PROPERTIES,
}

/** A user-facing project file that is exposed in the IDE's project panel. */
data class ProjectAsset(
    val name: String,
    val path: String,
    val kind: ProjectAssetKind,
)

/** Editable values stored in the project's game configuration file. */
data class ProjectSettings(
    val screenWidth: Int = 64,
    val screenHeight: Int = 64,
    val mapWidth: Int = defaultMapTiles(screenWidth),
    val mapHeight: Int = defaultMapTiles(screenHeight),
    val tilemapTileWidth: Int = DEFAULT_TILEMAP_TILE_SIZE,
    val tilemapTileHeight: Int = DEFAULT_TILEMAP_TILE_SIZE,
) {
    companion object {
        const val DEFAULT_TILEMAP_TILE_SIZE = 8
        const val MAX_TILEMAP_TILE_SIZE = 256

        /** The default map covers one screen axis, rounded up to whole map cells. */
        fun defaultMapTiles(screenPixels: Int, tilePixels: Int = DEFAULT_TILEMAP_TILE_SIZE): Int =
            (screenPixels.coerceAtLeast(1) + tilePixels.coerceAtLeast(1) - 1) / tilePixels.coerceAtLeast(1)
    }
}
