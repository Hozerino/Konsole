package ide.compose.application.model

import konsole.TileFlagsFormat

@Synchronized
internal fun TileMapEditorModel.createFlag(name: String, tileIndex: Int): Boolean {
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
internal fun TileMapEditorModel.renameFlag(oldName: String, newName: String): Boolean {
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
internal fun TileMapEditorModel.deleteFlag(name: String): Boolean {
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
internal fun TileMapEditorModel.toggleFlag(name: String, enabled: Boolean, tileIndex: Int) {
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
internal fun TileMapEditorModel.flagUsage(name: String): Int = _state.value.tileFlags.values.count { name in it }
