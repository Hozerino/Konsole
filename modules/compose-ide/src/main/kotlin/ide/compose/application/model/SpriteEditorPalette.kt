package ide.compose.application.model

import konsole.Colors
import konsole.PaletteEntry
import konsole.PaletteFormat

@Synchronized
internal fun SpriteSheetEditorModel.addPaletteColor(color: Int) {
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
internal fun SpriteSheetEditorModel.recolorPaletteColor(color: Int, newColor: Int) {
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
internal fun SpriteSheetEditorModel.renameSelectedColor(alias: String) {
    renamePaletteColor(_state.value.selectedColor, alias)
}

/**
 * Names [color] without changing the active paint color. The spritesheet
 * palette shows every distinct color once, so only the first entry for a
 * color is renamed when duplicate aliases exist in the palette file.
 */
@Synchronized
internal fun SpriteSheetEditorModel.renamePaletteColor(color: Int, alias: String) {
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
internal fun SpriteSheetEditorModel.removeSelectedPaletteColor() {
    removePaletteColor(_state.value.selectedColor)
}

/** Removes [color] from the palette when no pixel still uses it. */
@Synchronized
internal fun SpriteSheetEditorModel.removePaletteColor(color: Int) {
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
internal fun SpriteSheetEditorModel.pixelCount(color: Int): Int = pixels.count { it == color }

/** A consistent snapshot of per-color pixel usage for palette summaries. */
@Synchronized
internal fun SpriteSheetEditorModel.pixelCountsSnapshot(): Map<Int, Int> = pixelCounts.toMap()

@Synchronized
internal fun SpriteSheetEditorModel.selectionBounds(): SpriteSelection? = currentSelection()

@Synchronized
internal fun SpriteSheetEditorModel.previewPixels(): List<Pair<Int, Int>> = preview.map { it.x to it.y }

@Synchronized
internal fun SpriteSheetEditorModel.pastePreview(): SpritePastePreview? {
    if (!pasteMode) return null
    val copied = clipboard ?: return null
    val origin = pasteOrigin ?: currentPixel() ?: return null
    return SpritePastePreview(
        origin.x, origin.y, copied.width, copied.height, copied.pixels.copyOf(),
    )
}
