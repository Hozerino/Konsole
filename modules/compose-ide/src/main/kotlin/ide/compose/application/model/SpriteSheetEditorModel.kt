package ide.compose.application.model

import konsole.Colors
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SpriteSheetEditorModel(
    internal val sheetPath: Path,
    internal val palettePath: Path,
) {
    internal val sourceImage = ImageIO.read(sheetPath.toFile())
        ?: throw IllegalArgumentException("Unsupported or invalid PNG image at $sheetPath")
    val width: Int = sourceImage.width
    val height: Int = sourceImage.height
    internal var pixels = IntArray(width * height) { index ->
        sourceImage.getRGB(index % width, index / width).toRgba()
    }
    internal val pixelCounts = pixels.asSequence().groupingBy { it }.eachCount().toMutableMap()

    internal val _state = MutableStateFlow(loadPalette())
    val state: StateFlow<SpriteEditorState> = _state.asStateFlow()
    internal val undoHistory = ArrayDeque<IntArray>()
    internal val redoHistory = ArrayDeque<IntArray>()
    internal var strokeBefore: IntArray? = null
    internal var dragStart: Pixel? = null
    internal var lastPixel: Pixel? = null
    internal var preview = emptyList<Pixel>()
    internal var selectionStart: Pixel? = null
    internal var selectionEnd: Pixel? = null
    internal var clipboard: Clipboard? = null
    internal var pasteMode = false
    internal var pasteOrigin: Pixel? = null

    val zoom: Int
        get() = _state.value.zoom

    internal data class Pixel(val x: Int, val y: Int)
    internal data class Clipboard(val width: Int, val height: Int, val pixels: IntArray)

    @Synchronized
    fun pixelsSnapshot(): IntArray = pixels.copyOf()

    @Synchronized
    fun selectedColor(color: Int) {
        if (color != Colors.TRANSPARENT && color !in _state.value.palette) return
        update {
            copy(
                selectedColor = color,
                selectedColorPixelCount = pixelCounts[color] ?: 0,
                status = "",
            )
        }
    }

    @Synchronized
    fun selectTool(tool: SpriteTool) {
        if (_state.value.tool != tool) {
            selectionStart = null
            selectionEnd = null
            updateSelection()
        }
        update { copy(tool = tool) }
    }

    val tileColumns: Int
        get() = width / TILE_SIZE

    val tileRows: Int
        get() = height / TILE_SIZE

    /** Number of addressable 8x8 tiles on this sheet. */
    val tileCount: Int
        get() = tileColumns * tileRows

    @Synchronized
    fun fit(viewWidth: Float, viewHeight: Float) {
        if (viewWidth <= 0f || viewHeight <= 0f) return
        val zoom = minOf(
            ((viewWidth - 24f) / width).toInt(),
            ((viewHeight - 24f) / height).toInt(),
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
        val left = (viewWidth - width * current.zoom) / 2f + current.offsetX
        val top = (viewHeight - height * current.zoom) / 2f + current.offsetY
        val imageX = (x - left) / current.zoom
        val imageY = (y - top) / current.zoom
        val centeredLeft = (viewWidth - width * nextZoom) / 2f
        val centeredTop = (viewHeight - height * nextZoom) / 2f
        update {
            copy(
                zoom = nextZoom,
                offsetX = x - imageX * nextZoom - centeredLeft,
                offsetY = y - imageY * nextZoom - centeredTop,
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
        val pixel = if (x == null || y == null) null else pixelAt(x, y, viewWidth, viewHeight)
        update {
            copy(
                hoverX = pixel?.x,
                hoverY = pixel?.y,
                status = if (pixel == null) status else "",
            )
        }
        if (pasteMode) pasteOrigin = pixel
    }

    @Synchronized
    fun beginStroke(x: Float, y: Float, viewWidth: Float, viewHeight: Float): Boolean {
        val pixel = pixelAt(x, y, viewWidth, viewHeight) ?: return false
        if (pasteMode) {
            pasteOrigin = pixel
            pasteSelection()
            pasteMode = false
            return true
        }
        dragStart = pixel
        lastPixel = pixel
        when (_state.value.tool) {
            SpriteTool.PENCIL -> {
                strokeBefore = pixels.copyOf()
                if (setPixel(pixel.x, pixel.y, _state.value.selectedColor)) bumpPixelRevision()
            }
            SpriteTool.FILL -> floodFill(pixel)
            SpriteTool.LINE, SpriteTool.CIRCLE, SpriteTool.RECTANGLE -> updatePreview(pixel)
            SpriteTool.SELECT -> {
                selectionStart = pixel
                selectionEnd = pixel
                updateSelection()
            }
        }
        return true
    }

    @Synchronized
    fun dragTo(x: Float, y: Float, viewWidth: Float, viewHeight: Float) {
        val pixel = pixelAt(x, y, viewWidth, viewHeight)
        hoverAt(x, y, viewWidth, viewHeight)
        val start = dragStart ?: return
        val clamped = pixel ?: pixelAtClamped(x, y, viewWidth, viewHeight)
        when (_state.value.tool) {
            SpriteTool.PENCIL -> {
                if (pixel != null) {
                    val previous = lastPixel
                    if (previous != null) paintLine(previous, pixel, _state.value.selectedColor)
                    lastPixel = pixel
                }
            }
            SpriteTool.LINE, SpriteTool.CIRCLE, SpriteTool.RECTANGLE ->
                if (clamped != null) updatePreview(clamped)
            SpriteTool.SELECT -> {
                selectionEnd = clamped
                updateSelection()
            }
            SpriteTool.FILL -> Unit
        }
        if (start == clamped && _state.value.tool == SpriteTool.SELECT) selectionEnd = start
    }

    @Synchronized
    fun endStroke() {
        when (_state.value.tool) {
            SpriteTool.PENCIL -> strokeBefore?.let(::recordHistory)
            SpriteTool.LINE, SpriteTool.CIRCLE, SpriteTool.RECTANGLE -> commitPreview()
            else -> Unit
        }
        strokeBefore = null
        dragStart = null
        lastPixel = null
        preview = emptyList()
        bumpRevision()
    }

    @Synchronized
    fun cancelPaste() {
        pasteMode = false
        update { copy(status = "Paste cancelled") }
    }

    @Synchronized
    fun showStatus(message: String) {
        update { copy(status = message) }
    }

    @Synchronized
    fun canUndo(): Boolean = undoHistory.isNotEmpty()

    fun canRedo(): Boolean = redoHistory.isNotEmpty()

    fun undo() {
        if (undoHistory.isEmpty()) return
        redoHistory.addLast(pixels.copyOf())
        restore(undoHistory.removeLast())
    }

    @Synchronized
    fun redo() {
        if (redoHistory.isEmpty()) return
        undoHistory.addLast(pixels.copyOf())
        while (undoHistory.size > MAX_HISTORY) undoHistory.removeFirst()
        restore(redoHistory.removeLast())
    }

    @Synchronized
    fun copySelection() {
        val selection = currentSelection() ?: return
        val copiedPixels = IntArray(selection.width * selection.height)
        for (y in 0 until selection.height) {
            for (x in 0 until selection.width) {
                copiedPixels[y * selection.width + x] =
                    pixels[(selection.top + y) * width + selection.left + x]
            }
        }
        clipboard = Clipboard(selection.width, selection.height, copiedPixels)
        update { copy(status = "Selection copied") }
    }

    @Synchronized
    fun cutSelection() {
        if (currentSelection() == null) return
        copySelection()
        deleteSelection()
    }

    @Synchronized
    fun deleteSelection() {
        val selection = currentSelection() ?: return
        performEdit {
            for (y in 0 until selection.height) {
                for (x in 0 until selection.width) {
                    setPixel(selection.left + x, selection.top + y, Colors.TRANSPARENT)
                }
            }
        }
        selectionStart = null
        selectionEnd = null
        updateSelection()
    }

    @Synchronized
    fun startPaste() {
        if (clipboard == null) return
        pasteMode = true
        pasteOrigin = currentPixel()
        update { copy(status = "Click the sheet to place the selection; Esc to cancel") }
    }




    internal inline fun update(transform: SpriteEditorState.() -> SpriteEditorState) {
        _state.value = _state.value.transform()
    }


    internal companion object {
        const val TILE_SIZE = 8
        const val MAX_ZOOM = 64
        const val MAX_HISTORY = 10
    }
}
