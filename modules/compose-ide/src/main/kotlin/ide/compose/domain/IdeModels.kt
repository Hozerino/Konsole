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

/** A user-facing project file that is exposed in the IDE's project panel. */
data class ProjectAsset(
    val name: String,
    val path: String,
    val kind: ProjectAssetKind,
)

/** Raw contents of a project's konsole.properties file for the Settings dialog. */
data class ProjectPropertiesDocument(
    val path: String,
    val content: String,
    val exists: Boolean = true,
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
