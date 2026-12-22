package ide.compose.application.model

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal fun TileMapEditorModel.linePoints(from: TileMapEditorModel.Cell, to: TileMapEditorModel.Cell): List<TileMapEditorModel.Cell> {
    val points = ArrayList<TileMapEditorModel.Cell>()
    var x = from.x
    var y = from.y
    val dx = abs(to.x - from.x)
    val sx = if (from.x < to.x) 1 else -1
    val dy = -abs(to.y - from.y)
    val sy = if (from.y < to.y) 1 else -1
    var error = dx + dy
    while (true) {
        points.add(TileMapEditorModel.Cell(x, y))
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

internal fun TileMapEditorModel.rectanglePoints(from: TileMapEditorModel.Cell, to: TileMapEditorModel.Cell): List<TileMapEditorModel.Cell> {
    val left = min(from.x, to.x)
    val right = max(from.x, to.x)
    val top = min(from.y, to.y)
    val bottom = max(from.y, to.y)
    val points = linkedSetOf<TileMapEditorModel.Cell>()
    for (x in left..right) {
        points += TileMapEditorModel.Cell(x, top)
        points += TileMapEditorModel.Cell(x, bottom)
    }
    for (y in top..bottom) {
        points += TileMapEditorModel.Cell(left, y)
        points += TileMapEditorModel.Cell(right, y)
    }
    return points.toList()
}

internal fun TileMapEditorModel.circlePoints(center: TileMapEditorModel.Cell, radius: Int): List<TileMapEditorModel.Cell> {
    if (radius == 0) return listOf(center)
    val points = linkedSetOf<TileMapEditorModel.Cell>()
    var x = radius
    var y = 0
    var error = 0
    while (x >= y) {
        points += TileMapEditorModel.Cell(center.x + x, center.y + y)
        points += TileMapEditorModel.Cell(center.x + y, center.y + x)
        points += TileMapEditorModel.Cell(center.x - y, center.y + x)
        points += TileMapEditorModel.Cell(center.x - x, center.y + y)
        points += TileMapEditorModel.Cell(center.x - x, center.y - y)
        points += TileMapEditorModel.Cell(center.x - y, center.y - x)
        points += TileMapEditorModel.Cell(center.x + y, center.y - x)
        points += TileMapEditorModel.Cell(center.x + x, center.y - y)
        y++
        if (error <= 0) error += 2 * y + 1
        if (error > 0) {
            x--
            error -= 2 * x + 1
        }
    }
    return points.toList()
}
