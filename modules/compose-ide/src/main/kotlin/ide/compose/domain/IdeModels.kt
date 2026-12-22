package ide.compose.domain

data class ApiEntry(
    val category: String,
    val name: String,
    val signature: String,
    val description: String,
    val example: String,
    val ownerType: String = category,
)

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


data class ProjectAsset(
    val name: String,
    val path: String,
    val kind: ProjectAssetKind,
)


data class ProjectPropertiesDocument(
    val path: String,
    val content: String,
    val exists: Boolean = true,
)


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


        fun defaultMapTiles(screenPixels: Int, tilePixels: Int = DEFAULT_TILEMAP_TILE_SIZE): Int =
            (screenPixels.coerceAtLeast(1) + tilePixels.coerceAtLeast(1) - 1) / tilePixels.coerceAtLeast(1)
    }
}
