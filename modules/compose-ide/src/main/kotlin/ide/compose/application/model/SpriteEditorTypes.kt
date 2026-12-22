package ide.compose.application.model

import konsole.Colors
import konsole.PaletteEntry

enum class SpriteTool(val label: String) {
    PENCIL("Pencil"),
    FILL("Fill"),
    SELECT("Select"),
    LINE("Line"),
    CIRCLE("Circle"),
    RECTANGLE("Rectangle"),
}

data class SpriteSelection(val left: Int, val top: Int, val width: Int, val height: Int)
data class SpritePastePreview(val x: Int, val y: Int, val width: Int, val height: Int, val pixels: IntArray)

data class SpriteEditorState(
    val tool: SpriteTool = SpriteTool.PENCIL,
    val palette: List<Int> = emptyList(),
    val paletteEntries: List<PaletteEntry> = emptyList(),
    val selectedColor: Int = Colors.TRANSPARENT,
    val selectedColorPixelCount: Int = 0,
    val revision: Int = 0,
    val pixelRevision: Int = 0,
    val zoom: Int = 1,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val viewAdjusted: Boolean = false,
    val hoverX: Int? = null,
    val hoverY: Int? = null,
    val selection: SpriteSelection? = null,
    val isDirty: Boolean = false,
    val paletteDirty: Boolean = false,
    val status: String = "",
) {
    val hasUnsavedChanges: Boolean
        get() = isDirty || paletteDirty
}
