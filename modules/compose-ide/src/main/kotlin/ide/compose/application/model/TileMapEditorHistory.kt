package ide.compose.application.model


@Synchronized
internal fun TileMapEditorModel.canUndo(): Boolean = undoHistory.isNotEmpty()

@Synchronized
internal fun TileMapEditorModel.canRedo(): Boolean = redoHistory.isNotEmpty()

@Synchronized
internal fun TileMapEditorModel.undo() {
    if (undoHistory.isEmpty()) return
    redoHistory.addLast(snapshot())
    restore(undoHistory.removeLast())
}

@Synchronized
internal fun TileMapEditorModel.redo() {
    if (redoHistory.isEmpty()) return
    undoHistory.addLast(snapshot())
    while (undoHistory.size > TileMapEditorModel.MAX_HISTORY) undoHistory.removeFirst()
    restore(redoHistory.removeLast())
}

@Synchronized
internal fun TileMapEditorModel.resize(width: Int, height: Int): Boolean {
    require(width in 1..TileMapEditorModel.MAX_MAP_SIZE && height in 1..TileMapEditorModel.MAX_MAP_SIZE) {
        "Map dimensions must be between 1 and $TileMapEditorModel.MAX_MAP_SIZE tiles."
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
