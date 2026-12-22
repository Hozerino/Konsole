package ide.compose.application.model


enum class TileMapTool(val label: String) {
    PENCIL("Pencil"),
    FILL("Fill"),
    SELECT("Select"),
    LINE("Line"),
    CIRCLE("Circle"),
    RECTANGLE("Rectangle"),
}

data class TileMapRect(val left: Int, val top: Int, val width: Int, val height: Int)
data class TileMapCell(val x: Int, val y: Int)
data class TileMapPreviewCell(
    val x: Int,
    val y: Int,
    val tile: Int,
    val flipX: Boolean = false,
    val flipY: Boolean = false,
)
data class TileMapPastePreview(
    val x: Int,
    val y: Int,
    val width: Int,
    val height: Int,
    val tiles: IntArray,
    val flips: ByteArray,
)

data class TileMapEditorState(
    val width: Int,
    val height: Int,
    val tileWidth: Int = 8,
    val tileHeight: Int = 8,
    val tool: TileMapTool = TileMapTool.PENCIL,
    val selectedTile: Int = 0,
    val selectedTiles: List<Int> = listOf(0),
    val selectedTileWidth: Int = 1,
    val selectedTileHeight: Int = 1,
    val brushFlipX: Boolean = false,
    val brushFlipY: Boolean = false,
    val zoom: Int = 1,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val viewAdjusted: Boolean = false,
    val screenWidth: Int = 64,
    val screenHeight: Int = 64,
    val screenOverlayVisible: Boolean = false,
    val overlayX: Int = 0,
    val overlayY: Int = 0,
    val overlayWidth: Int = 8,
    val overlayHeight: Int = 8,
    val hoverX: Int? = null,
    val hoverY: Int? = null,
    val preview: List<TileMapCell> = emptyList(),
    val selection: TileMapRect? = null,
    val revision: Int = 0,
    val flagNames: List<String> = emptyList(),
    val tileFlags: Map<Int, Set<String>> = emptyMap(),
    val flagsDirty: Boolean = false,
    val flagRevision: Int = 0,
    val isDirty: Boolean = false,
    val status: String = "",
) {
    /** True when either the grid or the logical tile flags need saving. */
    val hasUnsavedChanges: Boolean
        get() = isDirty || flagsDirty
}
