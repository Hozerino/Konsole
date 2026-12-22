package ide.compose.ui.palette

import ide.compose.ui.components.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import konsole.PaletteFormat

/**
 * One color presented by the palette editor. The editor does not own the
 * palette: callers map their model onto these items and persist edits through
 * the callbacks.
 */
internal data class PaletteEditorItem(
    val key: String,
    val color: Int,
    val alias: String,
    val usage: String? = null,
    val editable: Boolean = true,
    val removable: Boolean = true,
    val removeHint: String? = null,
)

/** Theme values shared by the startup and spritesheet palette editors. */
internal data class PaletteEditorStyle(
    val tile: Color,
    val tileRaised: Color,
    val border: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val selection: Color,
    val error: Color,
    val success: Color,
)

@Composable
internal fun studioPaletteStyle(): PaletteEditorStyle {
    val colors = studioTheme.colors
    return PaletteEditorStyle(
        tile = colors.InputBackground,
        tileRaised = colors.PanelRaised,
        border = colors.Border,
        text = colors.Text,
        muted = colors.TextMuted,
        accent = colors.Accent,
        onAccent = colors.OnSelection,
        selection = colors.Selection,
        error = colors.Error,
        success = colors.Success,
    )
}

/**
 * Palette editor that teaches the alias model while staying dense: swatches
 * show every color at a glance, and the selected color gets one form.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PaletteEditor(
    items: List<PaletteEditorItem>,
    selectedKey: String?,
    style: PaletteEditorStyle,
    onSelect: (String) -> Unit,
    onAddColor: (Int) -> Unit,
    onRename: (String, String) -> Unit,
    modifier: Modifier = Modifier,
    title: String = "PALETTE",
    subtitle: String = "Use these names in code, for example graphics.cls(\"BLUE\").",
    addLabel: String = "Add color",
    emptyMessage: String = "No colors yet. Add one to get started.",
    allowEmptyAliases: Boolean = false,
    onChangeColor: ((String, Int) -> Unit)? = null,
    onRemove: ((String) -> Unit)? = null,
    status: String? = null,
    compact: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = studioTheme.colors
    val selected = items.firstOrNull { it.key == selectedKey }
    val tileWidth: Dp = if (compact) 84.dp else 104.dp

    Column(modifier, verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Text(
                    title.uppercase(),
                    color = style.text,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                )
                Text(
                    items.count { it.editable }.toString().padStart(2, '0'),
                    color = style.accent,
                    fontFamily = studioTheme.type.mono,
                    fontSize = 11.sp,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                StudioButton(
                    "+ $addLabel",
                    onClick = {
                        pickRgbaColor(selected?.color ?: OPAQUE_WHITE)?.let(onAddColor)
                    },
                    compact = true,
                    variant = StudioButtonVariant.Secondary,
                )
                trailing?.invoke()
            }
        }

        Text(subtitle, color = style.muted, fontSize = 11.sp, lineHeight = 15.sp)

        if (items.isEmpty()) {
            Box(
                Modifier.fillMaxWidth()
                    .studioSunkenBevel(colors.InputBackground, colors)
                    .padding(horizontal = 12.dp, vertical = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(emptyMessage, color = style.muted, fontSize = 11.sp)
            }
        } else {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items.forEach { item ->
                    val itemColorChange = if (item.editable && onChangeColor != null) {
                        { color: Int -> onChangeColor(item.key, color) }
                    } else {
                        null
                    }
                    PaletteTile(
                        item = item,
                        selected = item.key == selectedKey,
                        style = style,
                        width = tileWidth,
                        compact = compact,
                        onClick = { onSelect(item.key) },
                        onColorChange = itemColorChange,
                    )
                }
            }
        }

        selected?.let { item ->
            PaletteColorDetails(
                item = item,
                style = style,
                allowEmptyAliases = allowEmptyAliases,
                takenAliases = items.asSequence()
                    .filter { it.key != item.key }
                    .map { it.alias.trim() }
                    .filter { it.isNotEmpty() }
                    .toSet(),
                sameColorAliases = items.asSequence()
                    .filter { it.key != item.key && it.color == item.color }
                    .map { it.alias.ifBlank { "#" + PaletteFormat.hex(it.color).take(6) } }
                    .toList(),
                onRename = onRename,
                onChangeColor = onChangeColor,
                onRemove = onRemove,
            )
        }

        if (!status.isNullOrBlank()) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(Modifier.padding(top = 4.dp).size(5.dp).background(style.accent))
                Text(status, color = style.muted, fontSize = 10.sp, lineHeight = 14.sp)
            }
        }
    }
}
