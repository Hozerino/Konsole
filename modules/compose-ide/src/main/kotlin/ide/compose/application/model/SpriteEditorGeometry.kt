package ide.compose.application.model

import kotlin.math.abs

internal fun SpriteSheetEditorModel.linePoints(from: SpriteSheetEditorModel.Pixel, to: SpriteSheetEditorModel.Pixel): List<SpriteSheetEditorModel.Pixel> {
    val points = ArrayList<SpriteSheetEditorModel.Pixel>()
    var x = from.x
    var y = from.y
    val dx = abs(to.x - from.x)
    val sx = if (from.x < to.x) 1 else -1
    val dy = -abs(to.y - from.y)
    val sy = if (from.y < to.y) 1 else -1
    var error = dx + dy
    while (true) {
        points.add(SpriteSheetEditorModel.Pixel(x, y))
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

internal fun SpriteSheetEditorModel.rectanglePoints(from: SpriteSheetEditorModel.Pixel, to: SpriteSheetEditorModel.Pixel): List<SpriteSheetEditorModel.Pixel> {
    val left = minOf(from.x, to.x)
    val right = maxOf(from.x, to.x)
    val top = minOf(from.y, to.y)
    val bottom = maxOf(from.y, to.y)
    val points = LinkedHashSet<SpriteSheetEditorModel.Pixel>()
    for (x in left..right) {
        points.add(SpriteSheetEditorModel.Pixel(x, top))
        points.add(SpriteSheetEditorModel.Pixel(x, bottom))
    }
    for (y in top..bottom) {
        points.add(SpriteSheetEditorModel.Pixel(left, y))
        points.add(SpriteSheetEditorModel.Pixel(right, y))
    }
    return points.toList()
}

internal fun SpriteSheetEditorModel.circlePoints(center: SpriteSheetEditorModel.Pixel, radius: Int): List<SpriteSheetEditorModel.Pixel> {
    if (radius <= 0) return listOf(center)
    val points = LinkedHashSet<SpriteSheetEditorModel.Pixel>()
    var x = radius
    var y = 0
    var error = 0
    while (x >= y) {
        points.add(SpriteSheetEditorModel.Pixel(center.x + x, center.y + y))
        points.add(SpriteSheetEditorModel.Pixel(center.x + y, center.y + x))
        points.add(SpriteSheetEditorModel.Pixel(center.x - y, center.y + x))
        points.add(SpriteSheetEditorModel.Pixel(center.x - x, center.y + y))
        points.add(SpriteSheetEditorModel.Pixel(center.x - x, center.y - y))
        points.add(SpriteSheetEditorModel.Pixel(center.x - y, center.y - x))
        points.add(SpriteSheetEditorModel.Pixel(center.x + y, center.y - x))
        points.add(SpriteSheetEditorModel.Pixel(center.x + x, center.y - y))
        y++
        if (error <= 0) error += 2 * y + 1
        if (error > 0) {
            x--
            error -= 2 * x + 1
        }
    }
    return points.toList()
}

internal fun Int.toArgb(): Int =
    ((this ushr 24 and 0xff) shl 16) or
        ((this ushr 16 and 0xff) shl 8) or
        (this ushr 8 and 0xff) or
        ((this and 0xff) shl 24)

internal fun Int.toRgba(): Int =
    ((this ushr 16 and 0xff) shl 24) or
        ((this ushr 8 and 0xff) shl 16) or
        ((this and 0xff) shl 8) or
        (this ushr 24 and 0xff)
