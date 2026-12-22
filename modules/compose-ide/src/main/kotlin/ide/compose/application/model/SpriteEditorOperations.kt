package ide.compose.application.model

import konsole.Colors
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

internal fun SpriteSheetEditorModel.pixelAt(x: Float, y: Float, viewWidth: Float, viewHeight: Float): SpriteSheetEditorModel.Pixel? {
    val current = _state.value
    val left = (viewWidth - width * current.zoom) / 2f + current.offsetX
    val top = (viewHeight - height * current.zoom) / 2f + current.offsetY
    val pixelX = ((x - left) / current.zoom).toInt()
    val pixelY = ((y - top) / current.zoom).toInt()
    return if (pixelX in 0 until width && pixelY in 0 until height) SpriteSheetEditorModel.Pixel(pixelX, pixelY) else null
}

internal fun SpriteSheetEditorModel.pixelAtClamped(x: Float, y: Float, viewWidth: Float, viewHeight: Float): SpriteSheetEditorModel.Pixel {
    val current = _state.value
    val left = (viewWidth - width * current.zoom) / 2f + current.offsetX
    val top = (viewHeight - height * current.zoom) / 2f + current.offsetY
    return SpriteSheetEditorModel.Pixel(
        ((x - left) / current.zoom).toInt().coerceIn(0, width - 1),
        ((y - top) / current.zoom).toInt().coerceIn(0, height - 1),
    )
}

internal fun SpriteSheetEditorModel.currentPixel(): SpriteSheetEditorModel.Pixel? {
    val x = _state.value.hoverX ?: return null
    val y = _state.value.hoverY ?: return null
    return SpriteSheetEditorModel.Pixel(x, y)
}

internal fun SpriteSheetEditorModel.setPixel(x: Int, y: Int, color: Int): Boolean {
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

internal fun SpriteSheetEditorModel.floodFill(start: SpriteSheetEditorModel.Pixel) {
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

internal fun SpriteSheetEditorModel.paintLine(from: SpriteSheetEditorModel.Pixel, to: SpriteSheetEditorModel.Pixel, color: Int) {
    val changed = linePoints(from, to).fold(false) { wasChanged, pixel ->
        setPixel(pixel.x, pixel.y, color) || wasChanged
    }
    if (changed) bumpPixelRevision()
}

internal fun SpriteSheetEditorModel.updatePreview(end: SpriteSheetEditorModel.Pixel) {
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

internal fun SpriteSheetEditorModel.commitPreview() {
    if (preview.isEmpty()) return
    val before = pixels.copyOf()
    preview.forEach { setPixel(it.x, it.y, _state.value.selectedColor) }
    if (!before.contentEquals(pixels)) {
        recordHistory(before)
        bumpPixelRevision()
    }
}

internal fun SpriteSheetEditorModel.updateSelection() {
    _state.value = _state.value.copy(selection = currentSelection(), revision = _state.value.revision + 1)
}

internal fun SpriteSheetEditorModel.currentSelection(): SpriteSelection? {
    val start = selectionStart ?: return null
    val end = selectionEnd ?: return null
    val left = minOf(start.x, end.x)
    val top = minOf(start.y, end.y)
    val selectionWidth = abs(start.x - end.x) + 1
    val selectionHeight = abs(start.y - end.y) + 1
    if (selectionWidth == 1 && selectionHeight == 1) return null
    return SpriteSelection(left, top, selectionWidth, selectionHeight)
}

internal fun SpriteSheetEditorModel.pasteSelection() {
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

internal fun SpriteSheetEditorModel.performEdit(edit: () -> Unit) {
    val before = pixels.copyOf()
    edit()
    if (!before.contentEquals(pixels)) {
        recordHistory(before)
        bumpPixelRevision()
    }
}

internal fun SpriteSheetEditorModel.recordHistory(before: IntArray) {
    if (before.contentEquals(pixels)) return
    undoHistory.addLast(before)
    while (undoHistory.size > SpriteSheetEditorModel.MAX_HISTORY) undoHistory.removeFirst()
    redoHistory.clear()
}

internal fun SpriteSheetEditorModel.restore(snapshot: IntArray) {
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

internal fun SpriteSheetEditorModel.bumpRevision() {
    _state.value = _state.value.copy(revision = _state.value.revision + 1)
}

internal fun SpriteSheetEditorModel.bumpPixelRevision() {
    _state.value = _state.value.copy(
        isDirty = true,
        revision = _state.value.revision + 1,
        pixelRevision = _state.value.pixelRevision + 1,
        selectedColorPixelCount = pixelCounts[_state.value.selectedColor] ?: 0,
    )
}
