package ide.compose.application.model

import konsole.TileFlagData
import konsole.TileFlagsFormat
import konsole.TileMap
import konsole.TileMapFormat
import java.nio.file.Files
import java.nio.file.Path
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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

/**
 * Owns the editable tile map and its tile-flag registry. The map is
 * intentionally separate from the spritesheet editor: the spritesheet owns the
 * pixels, while this model owns the grid and the named flags attached to each
 * spritesheet tile.
 */
class TileMapEditorModel(
    private val mapPath: Path,
    defaultWidth: Int,
    defaultHeight: Int,
    tileWidth: Int = 8,
    tileHeight: Int = 8,
    private val tileFlagsPath: Path? = null,
    screenWidth: Int = 64,
    screenHeight: Int = 64,
) {
    private var flagsStatus = ""
    private val screenPixelWidth = screenWidth.coerceAtLeast(1)
    private val screenPixelHeight = screenHeight.coerceAtLeast(1)
    private val overlayTileWidth = ceilDiv(screenPixelWidth, tileWidth.coerceAtLeast(1))
    private val overlayTileHeight = ceilDiv(screenPixelHeight, tileHeight.coerceAtLeast(1))

    private fun ceilDiv(value: Int, divisor: Int): Int = (value + divisor - 1) / divisor
    private var map: TileMap = loadOrCreate(defaultWidth, defaultHeight, tileWidth, tileHeight)
    private val initialFlags: TileFlagData = loadOrCreateFlags()
    private val _state = MutableStateFlow(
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

    private val undoHistory = ArrayDeque<MapSnapshot>()
    private val redoHistory = ArrayDeque<MapSnapshot>()
    private var strokeBefore: MapSnapshot? = null
    private var dragStart: Cell? = null
    private var lastCell: Cell? = null
    private var clipboard: MapClipboard? = null
    private var pasteMode = false
    private var pasteOrigin: Cell? = null

    private data class Cell(val x: Int, val y: Int)
    private data class MapClipboard(
        val width: Int,
        val height: Int,
        val tiles: IntArray,
        val flips: ByteArray,
    )
    private data class MapSnapshot(val tiles: IntArray, val flips: ByteArray) {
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
    @Synchronized
    fun createFlag(name: String, tileIndex: Int): Boolean {
        if (tileFlagsPath == null) {
            update { copy(status = "Tile flags are unavailable for this project") }
            return false
        }
        if (tileIndex < 0) {
            update { copy(status = "Select a spritesheet tile before creating a flag") }
            return false
        }
        val trimmed = name.trim()
        TileFlagsFormat.nameError(trimmed)?.let { error ->
            update { copy(status = error) }
            return false
        }
        val current = _state.value
        if (trimmed in current.flagNames) {
            update { copy(status = "Flag '$trimmed' already exists") }
            return false
        }
        val tileFlags = current.tileFlags.toMutableMap()
        tileFlags[tileIndex] = tileFlags[tileIndex].orEmpty() + trimmed
        update {
            copy(
                flagNames = flagNames + trimmed,
                tileFlags = tileFlags,
                flagsDirty = true,
                flagRevision = flagRevision + 1,
                status = "Created '$trimmed' and enabled it on tile $tileIndex",
            )
        }
        return true
    }

    /** Renames a flag everywhere. Game code is not rewritten. */
    @Synchronized
    fun renameFlag(oldName: String, newName: String): Boolean {
        val current = _state.value
        if (oldName !in current.flagNames) {
            update { copy(status = "Flag '$oldName' does not exist") }
            return false
        }
        val trimmed = newName.trim()
        TileFlagsFormat.nameError(trimmed)?.let { error ->
            update { copy(status = error) }
            return false
        }
        if (trimmed != oldName && trimmed in current.flagNames) {
            update { copy(status = "Flag '$trimmed' already exists") }
            return false
        }
        val renamedTiles = current.tileFlags.mapValues { (_, flags) ->
            if (oldName in flags) (flags - oldName) + trimmed else flags
        }
        update {
            copy(
                flagNames = flagNames.map { if (it == oldName) trimmed else it },
                tileFlags = renamedTiles,
                flagsDirty = true,
                flagRevision = flagRevision + 1,
                status = "Renamed '$oldName' to '$trimmed'",
            )
        }
        return true
    }

    /** Deletes a flag from the registry and from every tile. */
    @Synchronized
    fun deleteFlag(name: String): Boolean {
        val current = _state.value
        if (name !in current.flagNames) {
            update { copy(status = "Flag '$name' does not exist") }
            return false
        }
        val updatedTiles = current.tileFlags.mapNotNull { (tile, flags) ->
            val remaining = flags - name
            if (remaining.isEmpty()) null else tile to remaining
        }.toMap()
        update {
            copy(
                flagNames = flagNames - name,
                tileFlags = updatedTiles,
                flagsDirty = true,
                flagRevision = flagRevision + 1,
                status = "Deleted '$name'",
            )
        }
        return true
    }

    /** Enables or disables [name] on [tileIndex]. */
    @Synchronized
    fun toggleFlag(name: String, enabled: Boolean, tileIndex: Int) {
        if (tileIndex < 0) {
            update { copy(status = "Select a spritesheet tile before changing flags") }
            return
        }
        val current = _state.value
        if (name !in current.flagNames) {
            update { copy(status = "Flag '$name' does not exist") }
            return
        }
        val tileFlags = current.tileFlags.toMutableMap()
        val flags = tileFlags[tileIndex].orEmpty().toMutableSet()
        if (enabled) flags += name else flags -= name
        if (flags.isEmpty()) tileFlags.remove(tileIndex) else tileFlags[tileIndex] = flags
        update {
            copy(
                tileFlags = tileFlags,
                flagsDirty = true,
                flagRevision = flagRevision + 1,
                status = "",
            )
        }
    }

    /** Number of tiles that currently use [name]. */
    @Synchronized
    fun flagUsage(name: String): Int = _state.value.tileFlags.values.count { name in it }

    @Synchronized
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

    @Synchronized
    fun copySelection() {
        val selection = _state.value.selection ?: return
        val count = selection.width * selection.height
        val tiles = IntArray(count)
        val flips = ByteArray(count)
        for (y in 0 until selection.height) {
            for (x in 0 until selection.width) {
                val cellX = selection.left + x
                val cellY = selection.top + y
                val index = y * selection.width + x
                tiles[index] = map[cellX, cellY]
                flips[index] = map.flipBits(cellX, cellY).toByte()
            }
        }
        clipboard = MapClipboard(selection.width, selection.height, tiles, flips)
        update { copy(status = "Selection copied") }
    }

    @Synchronized
    fun cutSelection() {
        if (_state.value.selection == null) return
        copySelection()
        deleteSelection()
    }

    @Synchronized
    fun deleteSelection() {
        val selection = _state.value.selection ?: return
        val before = snapshot()
        for (y in selection.top until selection.top + selection.height) {
            for (x in selection.left until selection.left + selection.width) {
                paint(Cell(x, y), TileMap.EMPTY)
            }
        }
        if (recordHistory(before)) bumpChange()
        update { copy(selection = null) }
    }

    @Synchronized
    fun startPaste() {
        if (clipboard == null) return
        pasteMode = true
        pasteOrigin = currentCell()
        update { copy(status = "Click the map to place the selection; Esc to cancel") }
    }

    @Synchronized
    fun cancelPaste() {
        pasteMode = false
        update { copy(status = "Paste cancelled") }
    }

    /** True while the editor is waiting for a click to place the clipboard. */
    @Synchronized
    fun isPasting(): Boolean = pasteMode

    /** The clipped clipboard block that will be placed at the current hover cell. */
    @Synchronized
    fun pastePreview(): TileMapPastePreview? {
        if (!pasteMode) return null
        val copied = clipboard ?: return null
        val origin = pasteOrigin ?: currentCell() ?: return null
        return TileMapPastePreview(
            origin.x,
            origin.y,
            copied.width,
            copied.height,
            copied.tiles.copyOf(),
            copied.flips.copyOf(),
        )
    }

    /**
     * The brush block that a pencil click would place at the current hover
     * cell, already mirrored by the brush flip toggles and clipped to the map.
     */
    @Synchronized
    fun brushPreview(): List<TileMapPreviewCell> {
        if (pasteMode) return emptyList()
        val current = _state.value
        if (current.tool != TileMapTool.PENCIL && current.tool != TileMapTool.FILL) {
            return emptyList()
        }
        val originX = current.hoverX ?: return emptyList()
        val originY = current.hoverY ?: return emptyList()
        val width = current.selectedTileWidth
        val height = current.selectedTileHeight
        if (width <= 0 || height <= 0 || current.selectedTiles.size < width * height) {
            return emptyList()
        }
        val flipX = current.brushFlipX
        val flipY = current.brushFlipY
        val cells = ArrayList<TileMapPreviewCell>(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val sourceX = if (flipX) width - 1 - x else x
                val sourceY = if (flipY) height - 1 - y else y
                val tile = current.selectedTiles[sourceY * width + sourceX]
                val targetX = originX + x
                val targetY = originY + y
                if (targetX !in 0 until map.width || targetY !in 0 until map.height) continue
                cells += TileMapPreviewCell(
                    targetX,
                    targetY,
                    tile,
                    flipX && tile != TileMap.EMPTY,
                    flipY && tile != TileMap.EMPTY,
                )
            }
        }
        return cells
    }

    @Synchronized
    fun canUndo(): Boolean = undoHistory.isNotEmpty()

    @Synchronized
    fun canRedo(): Boolean = redoHistory.isNotEmpty()

    @Synchronized
    fun undo() {
        if (undoHistory.isEmpty()) return
        redoHistory.addLast(snapshot())
        restore(undoHistory.removeLast())
    }

    @Synchronized
    fun redo() {
        if (redoHistory.isEmpty()) return
        undoHistory.addLast(snapshot())
        while (undoHistory.size > MAX_HISTORY) undoHistory.removeFirst()
        restore(redoHistory.removeLast())
    }

    @Synchronized
    fun resize(width: Int, height: Int): Boolean {
        require(width in 1..MAX_MAP_SIZE && height in 1..MAX_MAP_SIZE) {
            "Map dimensions must be between 1 and $MAX_MAP_SIZE tiles."
        }
        if (width == map.width && height == map.height) return true
        val resized = map.resized(width, height)
        map = resized
        undoHistory.clear()
        redoHistory.clear()
        update {
            copy(
                width = width,
                height = height,
                isDirty = true,
                revision = revision + 1,
                status = "Resized map to ${width}x$height tiles",
            )
        }
        return true
    }

    @Synchronized
    fun save() {
        writeMap(mapPath)
        writeFlags(_state.value.flagNames, _state.value.tileFlags)
        update { copy(isDirty = false, flagsDirty = false, status = "Saved tile map and tile flags") }
    }

    /** Writes only the tile-flag registry, used before Compile & Run. */
    @Synchronized
    fun saveFlags() {
        val current = _state.value
        writeFlags(current.flagNames, current.tileFlags)
        update { copy(flagsDirty = false) }
    }

    /** Exports the grid to [path] for live Compile & Run staging. */
    @Synchronized
    fun exportTo(path: Path) {
        writeMap(path)
    }

    private fun writeMap(path: Path, map: TileMap = this.map) {
        Files.createDirectories(path.parent)
        Files.writeString(path, TileMapFormat.format(map))
    }

    private fun writeFlags(names: List<String>, tiles: Map<Int, Set<String>>) {
        val path = tileFlagsPath ?: return
        Files.createDirectories(path.parent)
        Files.writeString(path, TileFlagsFormat.format(TileFlagData(names, tiles)))
    }

    private fun loadOrCreateFlags(): TileFlagData {
        val path = tileFlagsPath ?: return TileFlagData(emptyList())
        val exists = Files.isRegularFile(path)
        val data = try {
            if (exists) TileFlagsFormat.parse(Files.readString(path)) else TileFlagData(emptyList())
        } catch (error: IllegalArgumentException) {
            flagsStatus = "Could not read tile flags: ${error.message}"
            TileFlagData(emptyList())
        }
        if (!exists) writeFlags(data.names, data.tiles)
        return data
    }

    private fun loadOrCreate(
        defaultWidth: Int,
        defaultHeight: Int,
        tileWidth: Int,
        tileHeight: Int,
    ): TileMap {
        if (Files.isRegularFile(mapPath)) {
            val loaded = TileMapFormat.parse(Files.readString(mapPath))
            if (loaded.tileWidth == tileWidth && loaded.tileHeight == tileHeight) return loaded
            val configured = TileMap(
                loaded.width,
                loaded.height,
                loaded.tiles(),
                tileWidth,
                tileHeight,
                loaded.flips(),
            )
            writeMap(mapPath, configured)
            return configured
        }
        val width = defaultWidth.coerceIn(1, MAX_MAP_SIZE)
        val height = defaultHeight.coerceIn(1, MAX_MAP_SIZE)
        val created = TileMap(
            width,
            height,
            IntArray(width * height) { TileMap.EMPTY },
            tileWidth,
            tileHeight,
        )
        writeMap(mapPath, created)
        return created
    }

    private fun paint(
        cell: Cell,
        tile: Int,
        flipX: Boolean = false,
        flipY: Boolean = false,
    ): Boolean {
        val resolvedFlipX = flipX && tile != TileMap.EMPTY
        val resolvedFlipY = flipY && tile != TileMap.EMPTY
        if (map[cell.x, cell.y] == tile &&
            map.flipXAt(cell.x, cell.y) == resolvedFlipX &&
            map.flipYAt(cell.x, cell.y) == resolvedFlipY
        ) {
            return false
        }
        map.setFlipped(cell.x, cell.y, tile, resolvedFlipX, resolvedFlipY)
        return true
    }

    private fun paintBrushLine(from: Cell, to: Cell): Boolean {
        var changed = false
        linePoints(from, to).forEach { cell ->
            if (paintBrush(cell)) changed = true
        }
        return changed
    }

    private fun paintBrush(origin: Cell): Boolean {
        var changed = false
        val selected = _state.value
        val width = selected.selectedTileWidth
        val height = selected.selectedTileHeight
        if (width <= 0 || height <= 0 || selected.selectedTiles.size < width * height) {
            return false
        }
        val flipX = selected.brushFlipX
        val flipY = selected.brushFlipY
        for (y in 0 until height) {
            for (x in 0 until width) {
                val sourceX = if (flipX) width - 1 - x else x
                val sourceY = if (flipY) height - 1 - y else y
                val target = Cell(origin.x + x, origin.y + y)
                if (target.x !in 0 until map.width || target.y !in 0 until map.height) continue
                val tile = selected.selectedTiles[sourceY * width + sourceX]
                if (paint(target, tile, flipX, flipY)) changed = true
            }
        }
        return changed
    }

    private fun floodFill(start: Cell) {
        val target = map[start.x, start.y]
        val before = snapshot()
        val fillCells = ArrayList<Cell>()
        val visited = BooleanArray(map.width * map.height)
        val queue = ArrayDeque<Cell>()
        queue.addLast(start)
        while (queue.isNotEmpty()) {
            val cell = queue.removeFirst()
            val index = cell.y * map.width + cell.x
            if (visited[index] || map[cell.x, cell.y] != target) continue
            visited[index] = true
            fillCells += cell
            if (cell.x > 0) queue.addLast(Cell(cell.x - 1, cell.y))
            if (cell.x < map.width - 1) queue.addLast(Cell(cell.x + 1, cell.y))
            if (cell.y > 0) queue.addLast(Cell(cell.x, cell.y - 1))
            if (cell.y < map.height - 1) queue.addLast(Cell(cell.x, cell.y + 1))
        }
        fillCells.forEach(::paintBrush)
        if (recordHistory(before)) bumpChange()
    }

    private fun updatePreview(end: Cell) {
        val start = dragStart ?: return
        val points = when (_state.value.tool) {
            TileMapTool.LINE -> linePoints(start, end)
            TileMapTool.CIRCLE -> circlePoints(
                start,
                abs(start.x - end.x).coerceAtLeast(abs(start.y - end.y)),
            )
            TileMapTool.RECTANGLE -> rectanglePoints(start, end)
            else -> emptyList()
        }
        val visible = points
            .filter { it.x in 0 until map.width && it.y in 0 until map.height }
            .map { TileMapCell(it.x, it.y) }
        update { copy(preview = visible, revision = revision + 1) }
    }

    private fun updateSelection(end: Cell) {
        val start = dragStart ?: return
        val left = min(start.x, end.x)
        val top = min(start.y, end.y)
        update {
            copy(
                selection = TileMapRect(
                    left,
                    top,
                    abs(start.x - end.x) + 1,
                    abs(start.y - end.y) + 1,
                ),
                revision = revision + 1,
            )
        }
    }

    private fun pasteSelection() {
        val copied = clipboard ?: return
        val origin = pasteOrigin ?: return
        val before = snapshot()
        for (y in 0 until copied.height) {
            for (x in 0 until copied.width) {
                val targetX = origin.x + x
                val targetY = origin.y + y
                if (targetX !in 0 until map.width || targetY !in 0 until map.height) continue
                val index = y * copied.width + x
                val flips = copied.flips[index].toInt()
                paint(
                    Cell(targetX, targetY),
                    copied.tiles[index],
                    flips and TileMap.FLIP_X != 0,
                    flips and TileMap.FLIP_Y != 0,
                )
            }
        }
        if (recordHistory(before)) bumpChange()
        update { copy(selection = null, status = "Pasted selection") }
    }

    private fun snapshot(): MapSnapshot = MapSnapshot(map.tiles(), map.flips())

    private fun currentCell(): Cell? {
        val x = _state.value.hoverX ?: return null
        val y = _state.value.hoverY ?: return null
        return Cell(x, y)
    }

    private fun recordHistory(before: MapSnapshot): Boolean {
        if (before.contentEquals(snapshot())) return false
        undoHistory.addLast(before)
        while (undoHistory.size > MAX_HISTORY) undoHistory.removeFirst()
        redoHistory.clear()
        return true
    }

    private fun restore(snapshot: MapSnapshot) {
        map = TileMap(
            map.width,
            map.height,
            snapshot.tiles,
            map.tileWidth,
            map.tileHeight,
            snapshot.flips,
        )
        _state.value = _state.value.copy(
            isDirty = true,
            revision = _state.value.revision + 1,
        )
    }

    private fun bumpChange() {
        update { copy(isDirty = true, revision = revision + 1) }
    }

    private fun cellAt(x: Float, y: Float, viewWidth: Float, viewHeight: Float): Cell? {
        val current = _state.value
        val left = (viewWidth - current.width * current.zoom) / 2f + current.offsetX
        val top = (viewHeight - current.height * current.zoom) / 2f + current.offsetY
        val cellX = ((x - left) / current.zoom).toInt()
        val cellY = ((y - top) / current.zoom).toInt()
        return if (cellX in 0 until current.width && cellY in 0 until current.height) {
            Cell(cellX, cellY)
        } else {
            null
        }
    }

    private fun cellAtClamped(x: Float, y: Float, viewWidth: Float, viewHeight: Float): Cell? {
        val current = _state.value
        val left = (viewWidth - current.width * current.zoom) / 2f + current.offsetX
        val top = (viewHeight - current.height * current.zoom) / 2f + current.offsetY
        return Cell(
            ((x - left) / current.zoom).toInt().coerceIn(0, current.width - 1),
            ((y - top) / current.zoom).toInt().coerceIn(0, current.height - 1),
        )
    }

    private fun linePoints(from: Cell, to: Cell): List<Cell> {
        val points = ArrayList<Cell>()
        var x = from.x
        var y = from.y
        val dx = abs(to.x - from.x)
        val sx = if (from.x < to.x) 1 else -1
        val dy = -abs(to.y - from.y)
        val sy = if (from.y < to.y) 1 else -1
        var error = dx + dy
        while (true) {
            points.add(Cell(x, y))
            if (x == to.x && y == to.y) break
            val doubled = 2 * error
            if (doubled >= dy) {
                error += dy
                x += sx
            }
            if (doubled <= dx) {
                error += dx
                y += sy
            }
        }
        return points
    }

    private fun rectanglePoints(from: Cell, to: Cell): List<Cell> {
        val left = min(from.x, to.x)
        val right = max(from.x, to.x)
        val top = min(from.y, to.y)
        val bottom = max(from.y, to.y)
        val points = linkedSetOf<Cell>()
        for (x in left..right) {
            points += Cell(x, top)
            points += Cell(x, bottom)
        }
        for (y in top..bottom) {
            points += Cell(left, y)
            points += Cell(right, y)
        }
        return points.toList()
    }

    private fun circlePoints(center: Cell, radius: Int): List<Cell> {
        if (radius == 0) return listOf(center)
        val points = linkedSetOf<Cell>()
        var x = radius
        var y = 0
        var error = 0
        while (x >= y) {
            points += Cell(center.x + x, center.y + y)
            points += Cell(center.x + y, center.y + x)
            points += Cell(center.x - y, center.y + x)
            points += Cell(center.x - x, center.y + y)
            points += Cell(center.x - x, center.y - y)
            points += Cell(center.x - y, center.y - x)
            points += Cell(center.x + y, center.y - x)
            points += Cell(center.x + x, center.y - y)
            y++
            if (error <= 0) error += 2 * y + 1
            if (error > 0) {
                x--
                error -= 2 * x + 1
            }
        }
        return points.toList()
    }

    private inline fun update(transform: TileMapEditorState.() -> TileMapEditorState) {
        _state.value = _state.value.transform()
    }

    private companion object {
        const val MAX_ZOOM = 64
        const val MAX_MAP_SIZE = 4096
        const val MAX_HISTORY = 20
    }
}
