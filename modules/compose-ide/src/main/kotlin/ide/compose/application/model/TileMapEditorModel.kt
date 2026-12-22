package ide.compose.application.model

import konsole.TileFlagData
import konsole.TileMap
import java.nio.file.Path
import kotlin.math.max
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Owns the editable tile map and its tile-flag registry. The map is
 * intentionally separate from the spritesheet editor: the spritesheet owns the
 * pixels, while this model owns the grid and the named flags attached to each
 * spritesheet tile.
 */
class TileMapEditorModel(
    internal val mapPath: Path,
    defaultWidth: Int,
    defaultHeight: Int,
    tileWidth: Int = 8,
    tileHeight: Int = 8,
    internal val tileFlagsPath: Path? = null,
    screenWidth: Int = 64,
    screenHeight: Int = 64,
) {
    internal var flagsStatus = ""
    internal val screenPixelWidth = screenWidth.coerceAtLeast(1)
    internal val screenPixelHeight = screenHeight.coerceAtLeast(1)
    internal val overlayTileWidth = ceilDiv(screenPixelWidth, tileWidth.coerceAtLeast(1))
    internal val overlayTileHeight = ceilDiv(screenPixelHeight, tileHeight.coerceAtLeast(1))

    internal fun ceilDiv(value: Int, divisor: Int): Int = (value + divisor - 1) / divisor
    internal var map: TileMap = loadOrCreate(defaultWidth, defaultHeight, tileWidth, tileHeight)
    internal val initialFlags: TileFlagData = loadOrCreateFlags()
    internal val _state = MutableStateFlow(
        TileMapEditorState(
            width = map.width,
            height = map.height,
            tileWidth = map.tileWidth,
            tileHeight = map.tileHeight,
            screenWidth = screenPixelWidth,
            screenHeight = screenPixelHeight,
            overlayWidth = overlayTileWidth,
            overlayHeight = overlayTileHeight,
            flagNames = initialFlags.names,
            tileFlags = initialFlags.tiles,
            status = flagsStatus,
        ),
    )
    val state: StateFlow<TileMapEditorState> = _state.asStateFlow()

    internal val undoHistory = ArrayDeque<MapSnapshot>()
    internal val redoHistory = ArrayDeque<MapSnapshot>()
    internal var strokeBefore: MapSnapshot? = null
    internal var dragStart: Cell? = null
    internal var lastCell: Cell? = null
    internal var clipboard: MapClipboard? = null
    internal var pasteMode = false
    internal var pasteOrigin: Cell? = null

    internal data class Cell(val x: Int, val y: Int)
    internal data class MapClipboard(
        val width: Int,
        val height: Int,
        val tiles: IntArray,
        val flips: ByteArray,
    )
    internal data class MapSnapshot(val tiles: IntArray, val flips: ByteArray) {
        fun contentEquals(other: MapSnapshot): Boolean =
            tiles.contentEquals(other.tiles) && flips.contentEquals(other.flips)
    }

    @Synchronized
    fun selectTool(tool: TileMapTool) {
        update { copy(tool = tool, selection = if (this.tool == tool) selection else null) }
    }

    @Synchronized
    fun selectTile(tileIndex: Int) {
        if (tileIndex < TileMap.EMPTY) return
        update {
            copy(
                selectedTile = tileIndex,
                selectedTiles = listOf(tileIndex),
                selectedTileWidth = 1,
                selectedTileHeight = 1,
            )
        }
    }

    @Synchronized
    fun selectTileRange(
        left: Int,
        top: Int,
        width: Int,
        height: Int,
        sheetColumns: Int,
    ) {
        require(left >= 0 && top >= 0 && width > 0 && height > 0 && sheetColumns > 0) {
            "Tile selection must have positive dimensions and non-negative coordinates."
        }
        val selected = buildList {
            for (y in top until top + height) {
                for (x in left until left + width) add(y * sheetColumns + x)
            }
        }
        update {
            copy(
                selectedTile = selected.first(),
                selectedTiles = selected,
                selectedTileWidth = width,
                selectedTileHeight = height,
            )
        }
    }

    @Synchronized
    fun showStatus(message: String) {
        update { copy(status = message) }
    }

    /** Toggles horizontal mirroring of the brush used for the next paint. */
    @Synchronized
    fun toggleBrushFlipX() {
        val next = !_state.value.brushFlipX
        update {
            copy(
                brushFlipX = next,
                status = if (next) "Brush mirrored horizontally" else "Horizontal brush mirror off",
            )
        }
    }

    /** Toggles vertical mirroring of the brush used for the next paint. */
    @Synchronized
    fun toggleBrushFlipY() {
        val next = !_state.value.brushFlipY
        update {
            copy(
                brushFlipY = next,
                status = if (next) "Brush mirrored vertically" else "Vertical brush mirror off",
            )
        }
    }

    /** Clears both brush mirror toggles. */
    @Synchronized
    fun clearBrushFlips() {
        update { copy(brushFlipX = false, brushFlipY = false, status = "") }
    }

    /** Shows or hides the movable frame that marks one game-screen of cells. */
    @Synchronized
    fun setScreenOverlayVisible(visible: Boolean) {
        update {
            copy(
                screenOverlayVisible = visible,
                overlayX = overlayX.coerceIn(0, max(0, width - overlayWidth)),
                overlayY = overlayY.coerceIn(0, max(0, height - overlayHeight)),
            )
        }
    }

    /** Moves the screen frame to a map cell, keeping it inside the map. */
    @Synchronized
    fun moveScreenOverlay(x: Int, y: Int) {
        update {
            copy(
                overlayX = x.coerceIn(0, max(0, width - overlayWidth)),
                overlayY = y.coerceIn(0, max(0, height - overlayHeight)),
            )
        }
    }

    /** Creates a project flag and immediately enables it on [tileIndex]. */
    fun tileAt(x: Int, y: Int): Int = map[x, y]

    @Synchronized
    fun flipXAt(x: Int, y: Int): Boolean = map.flipXAt(x, y)

    @Synchronized
    fun flipYAt(x: Int, y: Int): Boolean = map.flipYAt(x, y)

    @Synchronized
    fun fit(viewWidth: Float, viewHeight: Float) {
        if (viewWidth <= 0f || viewHeight <= 0f) return
        val current = _state.value
        val zoom = minOf(
            ((viewWidth - 24f) / current.width).toInt(),
            ((viewHeight - 24f) / current.height).toInt(),
        ).coerceIn(1, MAX_ZOOM)
        update {
            copy(
                zoom = zoom,
                offsetX = 0f,
                offsetY = 0f,
                viewAdjusted = false,
                status = "",
            )
        }
    }

    @Synchronized
    fun zoomAt(x: Float, y: Float, direction: Int, viewWidth: Float, viewHeight: Float) {
        val current = _state.value
        val nextZoom = (current.zoom + direction).coerceIn(1, MAX_ZOOM)
        if (nextZoom == current.zoom) return
        val left = (viewWidth - current.width * current.zoom) / 2f + current.offsetX
        val top = (viewHeight - current.height * current.zoom) / 2f + current.offsetY
        val cellX = (x - left) / current.zoom
        val cellY = (y - top) / current.zoom
        val centeredLeft = (viewWidth - current.width * nextZoom) / 2f
        val centeredTop = (viewHeight - current.height * nextZoom) / 2f
        update {
            copy(
                zoom = nextZoom,
                offsetX = x - cellX * nextZoom - centeredLeft,
                offsetY = y - cellY * nextZoom - centeredTop,
                viewAdjusted = true,
            )
        }
    }

    @Synchronized
    fun panBy(deltaX: Float, deltaY: Float) {
        update {
            copy(
                offsetX = offsetX + deltaX,
                offsetY = offsetY + deltaY,
                viewAdjusted = true,
            )
        }
    }

    @Synchronized
    fun hoverAt(x: Float?, y: Float?, viewWidth: Float, viewHeight: Float) {
        val cell = if (x == null || y == null) null else cellAt(x, y, viewWidth, viewHeight)
        update { copy(hoverX = cell?.x, hoverY = cell?.y) }
        if (pasteMode) pasteOrigin = cell
    }

    @Synchronized
    fun beginStroke(x: Float, y: Float, viewWidth: Float, viewHeight: Float): Boolean {
        val cell = cellAt(x, y, viewWidth, viewHeight) ?: return false
        if (pasteMode) {
            pasteOrigin = cell
            pasteSelection()
            pasteMode = false
            strokeBefore = null
            dragStart = null
            lastCell = null
            return true
        }
        dragStart = cell
        lastCell = cell
        when (_state.value.tool) {
            TileMapTool.PENCIL -> {
                strokeBefore = snapshot()
                if (paintBrush(cell)) bumpChange()
            }
            TileMapTool.FILL -> floodFill(cell)
            TileMapTool.LINE, TileMapTool.CIRCLE, TileMapTool.RECTANGLE -> updatePreview(cell)
            TileMapTool.SELECT -> updateSelection(cell)
        }
        return true
    }

    @Synchronized
    fun dragTo(x: Float, y: Float, viewWidth: Float, viewHeight: Float) {
        hoverAt(x, y, viewWidth, viewHeight)
        val start = dragStart ?: return
        val cell = cellAt(x, y, viewWidth, viewHeight)
            ?: cellAtClamped(x, y, viewWidth, viewHeight)
            ?: return
        when (_state.value.tool) {
            TileMapTool.PENCIL -> {
                val previous = lastCell
                if (previous != null && paintBrushLine(previous, cell)) bumpChange()
                lastCell = cell
            }
            TileMapTool.LINE, TileMapTool.CIRCLE, TileMapTool.RECTANGLE -> updatePreview(cell)
            TileMapTool.SELECT -> updateSelection(cell)
            TileMapTool.FILL -> Unit
        }
        if (start == cell && _state.value.tool == TileMapTool.SELECT) updateSelection(start)
    }

    @Synchronized
    fun endStroke() {
        when (_state.value.tool) {
            TileMapTool.PENCIL -> strokeBefore?.let(::recordHistory)
            TileMapTool.LINE, TileMapTool.CIRCLE, TileMapTool.RECTANGLE -> {
                val before = snapshot()
                val start = dragStart
                if (start != null) {
                    _state.value.preview.forEach { cell -> paintBrush(Cell(cell.x, cell.y)) }
                    if (recordHistory(before)) bumpChange()
                }
            }
            TileMapTool.FILL, TileMapTool.SELECT -> Unit
        }
        strokeBefore = null
        dragStart = null
        lastCell = null
        update { copy(preview = emptyList(), revision = revision + 1) }
    }


    internal inline fun update(transform: TileMapEditorState.() -> TileMapEditorState) {
        _state.value = _state.value.transform()
    }

    internal companion object {
        const val MAX_ZOOM = 64
        const val MAX_MAP_SIZE = 4096
        const val MAX_HISTORY = 20
    }
}
