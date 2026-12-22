package ide.compose.application.model

import konsole.TileFlagData
import konsole.TileFlagsFormat
import konsole.TileMap
import konsole.TileMapFormat
import java.nio.file.Files
import java.nio.file.Path

@Synchronized
internal fun TileMapEditorModel.save() {
    writeMap(mapPath)
    writeFlags(_state.value.flagNames, _state.value.tileFlags)
    update { copy(isDirty = false, flagsDirty = false, status = "Saved tile map and tile flags") }
}

/** Writes only the tile-flag registry, used before Compile & Run. */
@Synchronized
internal fun TileMapEditorModel.saveFlags() {
    val current = _state.value
    writeFlags(current.flagNames, current.tileFlags)
    update { copy(flagsDirty = false) }
}

/** Exports the grid to [path] for live Compile & Run staging. */
@Synchronized
internal fun TileMapEditorModel.exportTo(path: Path) {
    writeMap(path)
}

internal fun TileMapEditorModel.writeMap(path: Path, map: TileMap = this.map) {
    Files.createDirectories(path.parent)
    Files.writeString(path, TileMapFormat.format(map))
}

internal fun TileMapEditorModel.writeFlags(names: List<String>, tiles: Map<Int, Set<String>>) {
    val path = tileFlagsPath ?: return
    Files.createDirectories(path.parent)
    Files.writeString(path, TileFlagsFormat.format(TileFlagData(names, tiles)))
}

internal fun TileMapEditorModel.loadOrCreateFlags(): TileFlagData {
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

internal fun TileMapEditorModel.loadOrCreate(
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
    val width = defaultWidth.coerceIn(1, TileMapEditorModel.MAX_MAP_SIZE)
    val height = defaultHeight.coerceIn(1, TileMapEditorModel.MAX_MAP_SIZE)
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
