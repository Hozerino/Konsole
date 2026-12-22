package ide.compose.application.model

import konsole.Colors
import konsole.PaletteEntry
import konsole.PaletteFormat
import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO

@Synchronized
internal fun SpriteSheetEditorModel.saveAssets() {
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

internal fun SpriteSheetEditorModel.writePalette(entries: List<PaletteEntry>) {
    Files.createDirectories(palettePath.parent)
    Files.writeString(palettePath, PaletteFormat.format(entries))
}

@Synchronized
internal fun SpriteSheetEditorModel.savePalette() {
    writePalette(_state.value.paletteEntries)
    update { copy(paletteDirty = false) }
}

@Synchronized
internal fun SpriteSheetEditorModel.exportTo(path: Path) {
    val image = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
    for (y in 0 until height) {
        for (x in 0 until width) image.setRGB(x, y, pixels[y * width + x].toArgb())
    }
    if (!ImageIO.write(image, "png", path.toFile())) {
        throw IllegalStateException("No PNG writer is available for $path")
    }
}

internal fun SpriteSheetEditorModel.loadPalette(): SpriteEditorState {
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
