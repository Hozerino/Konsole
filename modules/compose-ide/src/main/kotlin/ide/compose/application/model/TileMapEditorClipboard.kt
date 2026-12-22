package ide.compose.application.model

import konsole.TileMap

@Synchronized
internal fun TileMapEditorModel.copySelection() {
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
    clipboard = TileMapEditorModel.MapClipboard(selection.width, selection.height, tiles, flips)
    update { copy(status = "Selection copied") }
}

@Synchronized
internal fun TileMapEditorModel.cutSelection() {
    if (_state.value.selection == null) return
    copySelection()
    deleteSelection()
}

@Synchronized
internal fun TileMapEditorModel.deleteSelection() {
    val selection = _state.value.selection ?: return
    val before = snapshot()
    for (y in selection.top until selection.top + selection.height) {
        for (x in selection.left until selection.left + selection.width) {
            paint(TileMapEditorModel.Cell(x, y), TileMap.EMPTY)
        }
    }
    if (recordHistory(before)) bumpChange()
    update { copy(selection = null) }
}

@Synchronized
internal fun TileMapEditorModel.startPaste() {
    if (clipboard == null) return
    pasteMode = true
    pasteOrigin = currentCell()
    update { copy(status = "Click the map to place the selection; Esc to cancel") }
}

@Synchronized
internal fun TileMapEditorModel.cancelPaste() {
    pasteMode = false
    update { copy(status = "Paste cancelled") }
}

/** True while the editor is waiting for a click to place the clipboard. */
@Synchronized
internal fun TileMapEditorModel.isPasting(): Boolean = pasteMode

/** The clipped clipboard block that will be placed at the current hover cell. */
@Synchronized
internal fun TileMapEditorModel.pastePreview(): TileMapPastePreview? {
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
internal fun TileMapEditorModel.brushPreview(): List<TileMapPreviewCell> {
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
