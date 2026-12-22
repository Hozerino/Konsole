package ide.compose.application.model

import konsole.TileMap
import kotlin.math.abs
import kotlin.math.min

internal fun TileMapEditorModel.paint(
    cell: TileMapEditorModel.Cell,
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

internal fun TileMapEditorModel.paintBrushLine(from: TileMapEditorModel.Cell, to: TileMapEditorModel.Cell): Boolean {
    var changed = false
    linePoints(from, to).forEach { cell ->
        if (paintBrush(cell)) changed = true
    }
    return changed
}

internal fun TileMapEditorModel.paintBrush(origin: TileMapEditorModel.Cell): Boolean {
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
            val target = TileMapEditorModel.Cell(origin.x + x, origin.y + y)
            if (target.x !in 0 until map.width || target.y !in 0 until map.height) continue
            val tile = selected.selectedTiles[sourceY * width + sourceX]
            if (paint(target, tile, flipX, flipY)) changed = true
        }
    }
    return changed
}

internal fun TileMapEditorModel.floodFill(start: TileMapEditorModel.Cell) {
    val target = map[start.x, start.y]
    val before = snapshot()
    val fillCells = ArrayList<TileMapEditorModel.Cell>()
    val visited = BooleanArray(map.width * map.height)
    val queue = ArrayDeque<TileMapEditorModel.Cell>()
    queue.addLast(start)
    while (queue.isNotEmpty()) {
        val cell = queue.removeFirst()
        val index = cell.y * map.width + cell.x
        if (visited[index] || map[cell.x, cell.y] != target) continue
        visited[index] = true
        fillCells += cell
        if (cell.x > 0) queue.addLast(TileMapEditorModel.Cell(cell.x - 1, cell.y))
        if (cell.x < map.width - 1) queue.addLast(TileMapEditorModel.Cell(cell.x + 1, cell.y))
        if (cell.y > 0) queue.addLast(TileMapEditorModel.Cell(cell.x, cell.y - 1))
        if (cell.y < map.height - 1) queue.addLast(TileMapEditorModel.Cell(cell.x, cell.y + 1))
    }
    fillCells.forEach(::paintBrush)
    if (recordHistory(before)) bumpChange()
}

internal fun TileMapEditorModel.updatePreview(end: TileMapEditorModel.Cell) {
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

internal fun TileMapEditorModel.updateSelection(end: TileMapEditorModel.Cell) {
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

internal fun TileMapEditorModel.pasteSelection() {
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
                TileMapEditorModel.Cell(targetX, targetY),
                copied.tiles[index],
                flips and TileMap.FLIP_X != 0,
                flips and TileMap.FLIP_Y != 0,
            )
        }
    }
    if (recordHistory(before)) bumpChange()
    update { copy(selection = null, status = "Pasted selection") }
}

internal fun TileMapEditorModel.snapshot(): TileMapEditorModel.MapSnapshot = TileMapEditorModel.MapSnapshot(map.tiles(), map.flips())

internal fun TileMapEditorModel.currentCell(): TileMapEditorModel.Cell? {
    val x = _state.value.hoverX ?: return null
    val y = _state.value.hoverY ?: return null
    return TileMapEditorModel.Cell(x, y)
}

internal fun TileMapEditorModel.recordHistory(before: TileMapEditorModel.MapSnapshot): Boolean {
    if (before.contentEquals(snapshot())) return false
    undoHistory.addLast(before)
    while (undoHistory.size > TileMapEditorModel.MAX_HISTORY) undoHistory.removeFirst()
    redoHistory.clear()
    return true
}

internal fun TileMapEditorModel.restore(snapshot: TileMapEditorModel.MapSnapshot) {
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

internal fun TileMapEditorModel.bumpChange() {
    update { copy(isDirty = true, revision = revision + 1) }
}

internal fun TileMapEditorModel.cellAt(x: Float, y: Float, viewWidth: Float, viewHeight: Float): TileMapEditorModel.Cell? {
    val current = _state.value
    val left = (viewWidth - current.width * current.zoom) / 2f + current.offsetX
    val top = (viewHeight - current.height * current.zoom) / 2f + current.offsetY
    val cellX = ((x - left) / current.zoom).toInt()
    val cellY = ((y - top) / current.zoom).toInt()
    return if (cellX in 0 until current.width && cellY in 0 until current.height) {
        TileMapEditorModel.Cell(cellX, cellY)
    } else {
        null
    }
}

internal fun TileMapEditorModel.cellAtClamped(x: Float, y: Float, viewWidth: Float, viewHeight: Float): TileMapEditorModel.Cell? {
    val current = _state.value
    val left = (viewWidth - current.width * current.zoom) / 2f + current.offsetX
    val top = (viewHeight - current.height * current.zoom) / 2f + current.offsetY
    return TileMapEditorModel.Cell(
        ((x - left) / current.zoom).toInt().coerceIn(0, current.width - 1),
        ((y - top) / current.zoom).toInt().coerceIn(0, current.height - 1),
    )
}
