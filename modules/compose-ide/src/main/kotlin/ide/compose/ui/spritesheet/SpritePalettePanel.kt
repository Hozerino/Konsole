package ide.compose.ui.spritesheet

import ide.compose.application.model.*
import ide.compose.ui.components.*
import ide.compose.ui.palette.PaletteEditor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.key
import androidx.compose.ui.unit.dp
import ide.compose.application.model.SpriteSheetEditorModel
import ide.compose.application.model.SpriteEditorState
import ide.compose.ui.palette.PaletteEditorItem
import ide.compose.ui.palette.studioPaletteStyle
import konsole.Colors

@Composable
internal fun PalettePanel(
    editor: SpriteSheetEditorModel,
    state: SpriteEditorState,
    modifier: Modifier,
) {
    val usage = remember(state.pixelRevision, state.palette) { editor.pixelCountsSnapshot() }
    val colorItems = state.palette.mapIndexed { index, color ->
        val alias = state.paletteEntries.firstOrNull { it.color == color }?.alias.orEmpty()
        val count = usage[color] ?: 0
        val pixels = if (count == 1) "pixel" else "pixels"
        PaletteEditorItem(
            key = paletteKey(index),
            color = color,
            alias = alias,
            usage = if (count > 0) {
                "Used by $count $pixels on this sheet."
            } else {
                "Not used on this sheet yet."
            },
            removable = state.palette.size > 1 && count == 0,
            removeHint = when {
                state.palette.size <= 1 -> "Keep at least one paint color."
                count > 0 -> "Recolor the $count $pixels first, then remove this color."
                else -> null
            },
        )
    }
    val eraser = PaletteEditorItem(
        key = ERASER_KEY,
        color = Colors.TRANSPARENT,
        alias = "",
        usage = "Clears pixels back to transparent.",
        editable = false,
        removable = false,
    )
    val items = listOf(eraser) + colorItems
    val selectedKey = when {
        state.selectedColor == Colors.TRANSPARENT -> ERASER_KEY
        else -> state.palette.indexOf(state.selectedColor)
            .takeIf { it >= 0 }
            ?.let(::paletteKey)
    }

    val colors = studioTheme.colors
    val scrollState = rememberScrollState()
    Box(
        modifier.studioRaisedBevel(colors.Panel, colors),
    ) {
        Column(
            Modifier.fillMaxSize()
                .padding(10.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PaletteEditor(
                items = items,
                selectedKey = selectedKey,
                style = studioPaletteStyle(),
                title = "PALETTE",
                subtitle = "Pick a swatch to paint with it. Named colors can be used in code.",
                addLabel = "Add color",
                allowEmptyAliases = true,
                compact = true,
                onSelect = { key ->
                    if (key == ERASER_KEY) {
                        editor.selectedColor(Colors.TRANSPARENT)
                    } else {
                        paletteIndex(key)?.let { editor.state.value.palette.getOrNull(it) }
                            ?.let(editor::selectedColor)
                    }
                },
                onAddColor = { color -> editor.addPaletteColor(color) },
                onRename = { key, alias ->
                    paletteIndex(key)?.let { editor.state.value.palette.getOrNull(it) }
                        ?.let { color -> editor.renamePaletteColor(color, alias) }
                },
                onChangeColor = { key, color ->
                    paletteIndex(key)?.let { editor.state.value.palette.getOrNull(it) }
                        ?.let { previous -> editor.recolorPaletteColor(previous, color) }
                },
                onRemove = { key ->
                    paletteIndex(key)?.let { editor.state.value.palette.getOrNull(it) }
                        ?.let(editor::removePaletteColor)
                },
                status = state.status.ifBlank { null },
                trailing = {
                    StudioHelpPopover(
                        title = "Canvas shortcuts",
                        shortcuts = listOf(
                            "Wheel" to "Zoom",
                            "Space / middle" to "Pan",
                            "Ctrl+Z / Y" to "Undo / redo",
                            "Ctrl+X / C / V" to "Cut / copy / paste",
                            "Delete" to "Clear selection",
                            "Esc" to "Cancel paste",
                        ),
                    )
                },
            )
        }
        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(scrollState),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
                .padding(vertical = 4.dp, horizontal = 2.dp),
            style = androidx.compose.foundation.ScrollbarStyle(
                minimalHeight = 28.dp,
                thickness = 10.dp,
                shape = androidx.compose.ui.graphics.RectangleShape,
                hoverDurationMillis = 250,
                unhoverColor = colors.Border,
                hoverColor = colors.Accent,
            ),
        )
    }
}

internal fun paletteKey(index: Int): String = "color:$index"

internal fun paletteIndex(key: String): Int? = key.removePrefix("color:").toIntOrNull()

internal const val ERASER_KEY = "eraser"
