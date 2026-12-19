package ide.compose.application.model

import konsole.Colors
import konsole.PaletteEntry
import konsole.PaletteFormat
import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

enum class SpriteTool(val label: String) {
    PENCIL("Pencil"),
    FILL("Fill"),
    SELECT("Select"),
    LINE("Line"),
    CIRCLE("Circle"),
    RECTANGLE("Rectangle"),
}

data class SpriteSelection(val left: Int, val top: Int, val width: Int, val height: Int)
data class SpritePastePreview(val x: Int, val y: Int, val width: Int, val height: Int, val pixels: IntArray)

data class SpriteEditorState(
    val tool: SpriteTool = SpriteTool.PENCIL,
    val palette: List<Int> = emptyList(),
    val paletteEntries: List<PaletteEntry> = emptyList(),
    val selectedColor: Int = Colors.TRANSPARENT,
    val selectedColorPixelCount: Int = 0,
    val revision: Int = 0,
    val pixelRevision: Int = 0,
    val zoom: Int = 1,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val viewAdjusted: Boolean = false,
    val hoverX: Int? = null,
    val hoverY: Int? = null,
    val selection: SpriteSelection? = null,
    val isDirty: Boolean = false,
    val paletteDirty: Boolean = false,
    val status: String = "",
) {
    val hasUnsavedChanges: Boolean
        get() = isDirty || paletteDirty
}

class SpriteSheetEditorModel(
    private val sheetPath: Path,
    private val palettePath: Path,
) {
    private val sourceImage = ImageIO.read(sheetPath.toFile())
        ?: throw IllegalArgumentException("Unsupported or invalid PNG image at $sheetPath")
    val width: Int = sourceImage.width
    val height: Int = sourceImage.height
    private var pixels = IntArray(width * height) { index ->
        sourceImage.getRGB(index % width, index / width).toRgba()
    }
    private val pixelCounts = pixels.asSequence().groupingBy { it }.eachCount().toMutableMap()

    private val _state = MutableStateFlow(loadPalette())
    val state: StateFlow<SpriteEditorState> = _state.asStateFlow()
    private val undoHistory = ArrayDeque<IntArray>()
    private val redoHistory = ArrayDeque<IntArray>()
    private var strokeBefore: IntArray? = null
    private var dragStart: Pixel? = null
    private var lastPixel: Pixel? = null
    private var preview = emptyList<Pixel>()
    private var selectionStart: Pixel? = null
    private var selectionEnd: Pixel? = null
    private var clipboard: Clipboard? = null
    private var pasteMode = false
    private var pasteOrigin: Pixel? = null

    val zoom: Int
        get() = _state.value.zoom

    private data class Pixel(val x: Int, val y: Int)
    private data class Clipboard(val width: Int, val height: Int, val pixels: IntArray)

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

    @Synchronized
    fun addPaletteColor(color: Int) {
        val current = _state.value
        if (color and 0xff == 0) {
            update { copy(status = "Transparent is reserved for the eraser") }
        } else if (color in current.palette) {
            update { copy(status = "That color is already in the palette") }
        } else {
            update {
                copy(
                    palette = palette + color,
                    paletteEntries = paletteEntries + PaletteEntry(alias = "", color = color),
                    selectedColor = color,
                    selectedColorPixelCount = 0,
                    paletteDirty = true,
                    status = "Name this color to use it in code",
                )
            }
        }
    }

    /**
     * Changes [color] to [newColor] while keeping its alias. Pixels painted
     * with [color] follow the recolor so the sheet stays in sync with the
     * palette file.
     */
    @Synchronized
    fun recolorPaletteColor(color: Int, newColor: Int) {
        val current = _state.value
        if (color == Colors.TRANSPARENT || color !in current.palette) {
            update { copy(status = "Select a paint color to recolor") }
            return
        }
        if (newColor and 0xff == 0) {
            update { copy(status = "Transparent is reserved for the eraser") }
            return
        }
        if (newColor == color) return
        if (newColor in current.palette) {
            update { copy(status = "That color is already in the palette") }
            return
        }
        val previousCount = pixelCounts[color] ?: 0
        if (previousCount > 0) {
            for (index in pixels.indices) {
                if (pixels[index] == color) pixels[index] = newColor
            }
            pixelCounts.remove(color)
            pixelCounts[newColor] = (pixelCounts[newColor] ?: 0) + previousCount
        } else {
            pixelCounts.remove(color)
        }
        val palette = current.palette.map { if (it == color) newColor else it }
        val entries = current.paletteEntries.map {
            if (it.color == color) it.copy(color = newColor) else it
        }
        val nextSelected = if (current.selectedColor == color) newColor else current.selectedColor
        update {
            copy(
                palette = palette,
                paletteEntries = entries,
                selectedColor = nextSelected,
                selectedColorPixelCount = pixelCounts[nextSelected] ?: 0,
                revision = current.revision + 1,
                pixelRevision = if (previousCount > 0) {
                    current.pixelRevision + 1
                } else {
                    current.pixelRevision
                },
                isDirty = current.isDirty || previousCount > 0,
                paletteDirty = true,
                status = "",
            )
        }
    }

    @Synchronized
    fun renameSelectedColor(alias: String) {
        renamePaletteColor(_state.value.selectedColor, alias)
    }

    /**
     * Names [color] without changing the active paint color. The spritesheet
     * palette shows every distinct color once, so only the first entry for a
     * color is renamed when duplicate aliases exist in the palette file.
     */
    @Synchronized
    fun renamePaletteColor(color: Int, alias: String) {
        val current = _state.value
        if (color == Colors.TRANSPARENT || color !in current.palette) {
            update { copy(status = "Select a paint color to name") }
            return
        }
        val name = alias.trim()
        PaletteFormat.aliasError(name)?.let { error ->
            if (name.isNotEmpty()) {
                update { copy(status = error) }
                return
            }
        }
        val index = current.paletteEntries.indexOfFirst { it.color == color }
        if (name.isNotEmpty() && current.paletteEntries.withIndex().any { (position, entry) ->
                position != index && entry.alias == name
            }
        ) {
            update { copy(status = "Alias '$name' is already in use") }
            return
        }
        val entries = if (index >= 0) {
            current.paletteEntries.toMutableList().also {
                it[index] = it[index].copy(alias = name)
            }
        } else {
            current.paletteEntries + PaletteEntry(alias = name, color = color)
        }
        update {
            copy(
                paletteEntries = entries,
                paletteDirty = true,
                status = if (name.isEmpty()) "Alias cleared" else "Named $name",
            )
        }
    }

    @Synchronized
    fun removeSelectedPaletteColor() {
        removePaletteColor(_state.value.selectedColor)
    }

    /** Removes [color] from the palette when no pixel still uses it. */
    @Synchronized
    fun removePaletteColor(color: Int) {
        val current = _state.value
        when {
            color == Colors.TRANSPARENT || color !in current.palette ->
                update { copy(status = "Select a palette color to remove") }
            current.palette.size <= 1 ->
                update { copy(status = "Keep at least one paint color") }
            (pixelCounts[color] ?: 0) > 0 ->
                update { copy(status = "Recolor the pixels using this color before removing it") }
            else -> {
                val palette = current.palette - color
                val stillSelected = if (current.selectedColor == color) palette.first() else current.selectedColor
                update {
                    copy(
                        palette = palette,
                        paletteEntries = paletteEntries.filterNot { it.color == color },
                        selectedColor = stillSelected,
                        selectedColorPixelCount = pixelCounts[stillSelected] ?: 0,
                        paletteDirty = true,
                        status = "",
                    )
                }
            }
        }
    }

    @Synchronized
    fun pixelCount(color: Int): Int = pixels.count { it == color }

    /** A consistent snapshot of per-color pixel usage for palette summaries. */
    @Synchronized
    fun pixelCountsSnapshot(): Map<Int, Int> = pixelCounts.toMap()

    @Synchronized
    fun selectionBounds(): SpriteSelection? = currentSelection()

    @Synchronized
    fun previewPixels(): List<Pair<Int, Int>> = preview.map { it.x to it.y }

    @Synchronized
    fun pastePreview(): SpritePastePreview? {
        if (!pasteMode) return null
        val copied = clipboard ?: return null
        val origin = pasteOrigin ?: currentPixel() ?: return null
        return SpritePastePreview(
            origin.x, origin.y, copied.width, copied.height, copied.pixels.copyOf(),
        )
    }

    @Synchronized
    fun saveAssets() {
        val pixelsToSave = pixels.copyOf()
        val stateAtSave = _state.value
        val paletteEntriesToSave = stateAtSave.paletteEntries.toList()
        val revisionAtSave = stateAtSave.revision
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        for (y in 0 until height) {
            for (x in 0 until width) image.setRGB(x, y, pixelsToSave[y * width + x].toArgb())
        }
        if (!ImageIO.write(image, "png", sheetPath.toFile())) {
            throw IllegalStateException("No PNG writer is available for $sheetPath")
        }
        Files.createDirectories(palettePath.parent)
        Files.writeString(palettePath, PaletteFormat.format(paletteEntriesToSave))
        update {
            copy(
                isDirty = if (revision == revisionAtSave) false else isDirty,
                paletteDirty = false,
                status = "Saved spritesheet and palette",
            )
        }
    }

    private fun writePalette(entries: List<PaletteEntry>) {
        Files.createDirectories(palettePath.parent)
        Files.writeString(palettePath, PaletteFormat.format(entries))
    }

    @Synchronized
    fun savePalette() {
        writePalette(_state.value.paletteEntries)
        update { copy(paletteDirty = false) }
    }

    @Synchronized
    fun exportTo(path: Path) {
        val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
        for (y in 0 until height) {
            for (x in 0 until width) image.setRGB(x, y, pixels[y * width + x].toArgb())
        }
        if (!ImageIO.write(image, "png", path.toFile())) {
            throw IllegalStateException("No PNG writer is available for $path")
        }
    }

    private fun loadPalette(): SpriteEditorState {
        val exists = Files.isRegularFile(palettePath)
        val entries = if (exists) {
            PaletteFormat.parse(Files.readString(palettePath))
                .filter { it.color and 0xff != 0 }
                .toMutableList()
        } else {
            PaletteFormat.DEFAULT.toMutableList()
        }
        val colors = LinkedHashSet<Int>()
        entries.forEach { colors.add(it.color) }
        val beforeSheetEntries = entries.size
        pixels.forEach { color ->
            if (color and 0xff != 0 && colors.add(color)) {
                entries += PaletteEntry(alias = "", color = color)
            }
        }
        val first = colors.firstOrNull() ?: Colors.TRANSPARENT
        val sheetAddedColors = entries.size > beforeSheetEntries
        // Keep the palette file in sync as soon as the project and spritesheet
        // are read, so the game runtime sees every sheet color even before Save.
        writePalette(entries)
        return SpriteEditorState(
            palette = colors.toList(),
            paletteEntries = entries,
            selectedColor = first,
            selectedColorPixelCount = pixelCounts[first] ?: 0,
            paletteDirty = false,
            status = when {
                !exists -> "Palette created from the spritesheet"
                sheetAddedColors -> "Palette updated from the spritesheet"
                else -> ""
            },
        )
    }

    private fun pixelAt(x: Float, y: Float, viewWidth: Float, viewHeight: Float): Pixel? {
        val current = _state.value
        val left = (viewWidth - width * current.zoom) / 2f + current.offsetX
        val top = (viewHeight - height * current.zoom) / 2f + current.offsetY
        val pixelX = ((x - left) / current.zoom).toInt()
        val pixelY = ((y - top) / current.zoom).toInt()
        return if (pixelX in 0 until width && pixelY in 0 until height) Pixel(pixelX, pixelY) else null
    }

    private fun pixelAtClamped(x: Float, y: Float, viewWidth: Float, viewHeight: Float): Pixel {
        val current = _state.value
        val left = (viewWidth - width * current.zoom) / 2f + current.offsetX
        val top = (viewHeight - height * current.zoom) / 2f + current.offsetY
        return Pixel(
            ((x - left) / current.zoom).toInt().coerceIn(0, width - 1),
            ((y - top) / current.zoom).toInt().coerceIn(0, height - 1),
        )
    }

    private fun currentPixel(): Pixel? {
        val x = _state.value.hoverX ?: return null
        val y = _state.value.hoverY ?: return null
        return Pixel(x, y)
    }

    private fun setPixel(x: Int, y: Int, color: Int): Boolean {
        if (x !in 0 until width || y !in 0 until height) return false
        if (color != Colors.TRANSPARENT && color !in _state.value.palette) return false
        val index = y * width + x
        val previous = pixels[index]
        if (previous == color) return false
        pixels[index] = color
        pixelCounts[previous] = (pixelCounts[previous] ?: 1) - 1
        pixelCounts[color] = (pixelCounts[color] ?: 0) + 1
        return true
    }

    private fun floodFill(start: Pixel) {
        val newColor = _state.value.selectedColor
        val target = pixels[start.y * width + start.x]
        if (target == newColor) return
        val before = pixels.copyOf()
        var fillCount = 0
        val queue = ArrayDeque<Int>()
        queue.addLast(start.y * width + start.x)
        while (queue.isNotEmpty()) {
            val index = queue.removeFirst()
            if (pixels[index] != target) continue
            pixels[index] = newColor
            fillCount++
            val x = index % width
            val y = index / width
            if (x > 0) queue.addLast(index - 1)
            if (x < width - 1) queue.addLast(index + 1)
            if (y > 0) queue.addLast(index - width)
            if (y < height - 1) queue.addLast(index + width)
        }
        pixelCounts[target] = (pixelCounts[target] ?: 0) - fillCount
        pixelCounts[newColor] = (pixelCounts[newColor] ?: 0) + fillCount
        recordHistory(before)
        bumpPixelRevision()
    }

    private fun paintLine(from: Pixel, to: Pixel, color: Int) {
        val changed = linePoints(from, to).fold(false) { wasChanged, pixel ->
            setPixel(pixel.x, pixel.y, color) || wasChanged
        }
        if (changed) bumpPixelRevision()
    }

    private fun updatePreview(end: Pixel) {
        val start = dragStart ?: return
        preview = when (_state.value.tool) {
            SpriteTool.LINE -> linePoints(start, end)
            SpriteTool.CIRCLE -> circlePoints(
                start,
                hypot((end.x - start.x).toDouble(), (end.y - start.y).toDouble()).roundToInt(),
            )
            SpriteTool.RECTANGLE -> rectanglePoints(start, end)
            else -> emptyList()
        }.filter { it.x in 0 until width && it.y in 0 until height }
        bumpRevision()
    }

    private fun commitPreview() {
        if (preview.isEmpty()) return
        val before = pixels.copyOf()
        preview.forEach { setPixel(it.x, it.y, _state.value.selectedColor) }
        if (!before.contentEquals(pixels)) {
            recordHistory(before)
            bumpPixelRevision()
        }
    }

    private fun updateSelection() {
        _state.value = _state.value.copy(selection = currentSelection(), revision = _state.value.revision + 1)
    }

    private fun currentSelection(): SpriteSelection? {
        val start = selectionStart ?: return null
        val end = selectionEnd ?: return null
        val left = minOf(start.x, end.x)
        val top = minOf(start.y, end.y)
        val selectionWidth = abs(start.x - end.x) + 1
        val selectionHeight = abs(start.y - end.y) + 1
        if (selectionWidth == 1 && selectionHeight == 1) return null
        return SpriteSelection(left, top, selectionWidth, selectionHeight)
    }

    private fun pasteSelection() {
        val copied = clipboard ?: return
        val origin = pasteOrigin ?: return
        performEdit {
            for (y in 0 until copied.height) {
                for (x in 0 until copied.width) {
                    setPixel(origin.x + x, origin.y + y, copied.pixels[y * copied.width + x])
                }
            }
        }
        selectionStart = null
        selectionEnd = null
        updateSelection()
    }

    private fun performEdit(edit: () -> Unit) {
        val before = pixels.copyOf()
        edit()
        if (!before.contentEquals(pixels)) {
            recordHistory(before)
            bumpPixelRevision()
        }
    }

    private fun recordHistory(before: IntArray) {
        if (before.contentEquals(pixels)) return
        undoHistory.addLast(before)
        while (undoHistory.size > MAX_HISTORY) undoHistory.removeFirst()
        redoHistory.clear()
    }

    private fun restore(snapshot: IntArray) {
        pixels = snapshot
        pixelCounts.clear()
        pixels.forEach { color -> pixelCounts[color] = (pixelCounts[color] ?: 0) + 1 }
        _state.value = _state.value.copy(
            isDirty = true,
            revision = _state.value.revision + 1,
            pixelRevision = _state.value.pixelRevision + 1,
            selectedColorPixelCount = pixelCounts[_state.value.selectedColor] ?: 0,
        )
    }

    private fun bumpRevision() {
        _state.value = _state.value.copy(revision = _state.value.revision + 1)
    }

    private fun bumpPixelRevision() {
        _state.value = _state.value.copy(
            isDirty = true,
            revision = _state.value.revision + 1,
            pixelRevision = _state.value.pixelRevision + 1,
            selectedColorPixelCount = pixelCounts[_state.value.selectedColor] ?: 0,
        )
    }

    private inline fun update(transform: SpriteEditorState.() -> SpriteEditorState) {
        _state.value = _state.value.transform()
    }

    private fun linePoints(from: Pixel, to: Pixel): List<Pixel> {
        val points = ArrayList<Pixel>()
        var x = from.x
        var y = from.y
        val dx = abs(to.x - from.x)
        val sx = if (from.x < to.x) 1 else -1
        val dy = -abs(to.y - from.y)
        val sy = if (from.y < to.y) 1 else -1
        var error = dx + dy
        while (true) {
            points.add(Pixel(x, y))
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

    private fun rectanglePoints(from: Pixel, to: Pixel): List<Pixel> {
        val left = minOf(from.x, to.x)
        val right = maxOf(from.x, to.x)
        val top = minOf(from.y, to.y)
        val bottom = maxOf(from.y, to.y)
        val points = LinkedHashSet<Pixel>()
        for (x in left..right) {
            points.add(Pixel(x, top))
            points.add(Pixel(x, bottom))
        }
        for (y in top..bottom) {
            points.add(Pixel(left, y))
            points.add(Pixel(right, y))
        }
        return points.toList()
    }

    private fun circlePoints(center: Pixel, radius: Int): List<Pixel> {
        if (radius <= 0) return listOf(center)
        val points = LinkedHashSet<Pixel>()
        var x = radius
        var y = 0
        var error = 0
        while (x >= y) {
            points.add(Pixel(center.x + x, center.y + y))
            points.add(Pixel(center.x + y, center.y + x))
            points.add(Pixel(center.x - y, center.y + x))
            points.add(Pixel(center.x - x, center.y + y))
            points.add(Pixel(center.x - x, center.y - y))
            points.add(Pixel(center.x - y, center.y - x))
            points.add(Pixel(center.x + y, center.y - x))
            points.add(Pixel(center.x + x, center.y - y))
            y++
            if (error <= 0) error += 2 * y + 1
            if (error > 0) {
                x--
                error -= 2 * x + 1
            }
        }
        return points.toList()
    }

    private fun Int.toArgb(): Int =
        ((this ushr 24 and 0xff) shl 16) or
            ((this ushr 16 and 0xff) shl 8) or
            (this ushr 8 and 0xff) or
            ((this and 0xff) shl 24)

    private fun Int.toRgba(): Int =
        ((this ushr 16 and 0xff) shl 24) or
            ((this ushr 8 and 0xff) shl 16) or
            ((this and 0xff) shl 8) or
            (this ushr 24 and 0xff)

    private companion object {
        const val TILE_SIZE = 8
        const val MAX_ZOOM = 64
        const val MAX_HISTORY = 10
    }
}
