package ide.compose.ui.palette

import ide.compose.ui.components.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import konsole.PaletteFormat
import java.awt.Cursor
import kotlin.math.roundToInt

@Composable
internal fun PaletteTile(
    item: PaletteEditorItem,
    selected: Boolean,
    style: PaletteEditorStyle,
    width: Dp,
    compact: Boolean,
    onClick: () -> Unit,
    onColorChange: ((Int) -> Unit)?,
) {
    val colors = studioTheme.colors
    val interaction = remember(item.key) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction)
    val down = press > 0.001f
    val hoverFace = androidx.compose.ui.graphics.lerp(colors.Panel, colors.BevelLight, 0.22f)
    val surfaceModifier = when {
        selected && down -> Modifier.studioSunkenBevel(colors.PressedStrong, colors)
        selected -> Modifier.studioRaisedBevel(
            background = colors.Selection,
            colors = colors,
            outline = colors.SelectionBorder,
        )
        down -> Modifier.studioSunkenBevel(colors.Pressed, colors)
        hovered -> Modifier.studioRaisedBevel(hoverFace, colors)
        else -> Modifier.studioRaisedBevel(colors.Panel, colors)
    }
    Column(
        Modifier.width(width)
            .then(surfaceModifier)
            .studioPressedInset(press, colors.BevelDark, colors.BevelLight)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box {
            PaletteColorSwatch(
                color = item.color,
                style = style,
                modifier = Modifier.fillMaxWidth().height(if (compact) 24.dp else 28.dp),
                onColorChange = onColorChange,
                editTitle = item.alias.ifBlank { "Palette color" },
            )
            if (selected) {
                Box(
                    Modifier.align(Alignment.TopStart)
                        .size(5.dp)
                        .background(style.onAccent),
                )
            }
        }
        Text(
            item.alias.ifBlank { if (item.editable) "Unnamed" else "Eraser" },
            color = when {
                item.alias.isBlank() && item.editable ->
                    if (selected) colors.SearchHighlight else style.error
                selected -> style.onAccent
                else -> style.text
            },
            fontSize = 10.sp,
            fontWeight = if (item.alias.isBlank()) FontWeight.Normal else FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!compact) {
            Text(
                "#" + PaletteFormat.hex(item.color).take(6),
                color = if (selected) style.onAccent.copy(alpha = 0.85f) else style.muted,
                fontFamily = studioTheme.type.mono,
                fontSize = 11.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
internal fun PaletteColorDetails(
    item: PaletteEditorItem,
    style: PaletteEditorStyle,
    allowEmptyAliases: Boolean,
    takenAliases: Set<String>,
    sameColorAliases: List<String>,
    onRename: (String, String) -> Unit,
    onChangeColor: ((String, Int) -> Unit)?,
    onRemove: ((String) -> Unit)?,
) {
    val colors = studioTheme.colors
    Column(
        Modifier.fillMaxWidth()
            .studioEtchedBorder(colors, background = colors.Panel)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PaletteColorSwatch(
                color = item.color,
                style = style,
                modifier = Modifier.size(34.dp),
                onColorChange = if (item.editable && onChangeColor != null) {
                    { color -> onChangeColor(item.key, color) }
                } else {
                    null
                },
                editTitle = item.alias.ifBlank { "Palette color" },
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    item.alias.ifBlank { if (item.editable) "Unnamed color" else "Eraser" },
                    color = if (item.alias.isBlank() && item.editable) style.error else style.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.editable) {
                    Text(
                        "#" + PaletteFormat.hex(item.color),
                        color = style.muted,
                        fontFamily = studioTheme.type.mono,
                        fontSize = 11.sp,
                    )
                }
                item.usage?.let { usage ->
                    Text(usage, color = style.muted, fontSize = 10.sp, lineHeight = 14.sp)
                }
                if (sameColorAliases.isNotEmpty()) {
                    Text(
                        "Same value as ${sameColorAliases.joinToString()}.",
                        color = style.muted,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                    )
                }
            }
        }

        if (!item.editable) {
            Text(
                "The eraser clears pixels back to transparent. It cannot be renamed.",
                color = style.muted,
                fontSize = 10.sp,
                lineHeight = 14.sp,
            )
            return@Column
        }

        var aliasDraft by remember(item.key, item.alias) { mutableStateOf(item.alias) }
        val trimmed = aliasDraft.trim()
        val validationError = paletteAliasIssue(trimmed, takenAliases, allowEmptyAliases)
        val canApply = validationError == null && trimmed != item.alias
        val supportingMessage = validationError ?: when {
            canApply -> "Press Enter or Rename to apply this name."
            trimmed.isEmpty() -> "Optional. Name this color before using it in code."
            else -> "This is how the color appears in code."
        }

        StudioTextField(
            value = aliasDraft,
            onValueChange = { aliasDraft = it },
            modifier = Modifier.fillMaxWidth(),
            label = "Code name",
            placeholder = "BLUE",
            isError = validationError != null,
            supportingText = supportingMessage,
            supportingColor = when {
                validationError != null -> style.error
                canApply -> style.success
                else -> style.muted
            },
            onDone = { if (canApply) onRename(item.key, trimmed) },
        )

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioButton(
                "Save name",
                onClick = { onRename(item.key, trimmed) },
                enabled = canApply,
                variant = StudioButtonVariant.Primary,
                compact = true,
            )
            if (onChangeColor != null) {
                StudioButton(
                    "Change…",
                    onClick = {
                        pickRgbaColor(item.color)?.let { color -> onChangeColor(item.key, color) }
                    },
                    compact = true,
                )
            }
            if (onRemove != null) {
                Spacer(Modifier.weight(1f))
                StudioButton(
                    "Remove",
                    onClick = { onRemove(item.key) },
                    enabled = item.removable,
                    variant = StudioButtonVariant.Danger,
                    compact = true,
                )
            }
        }

        if (onRemove != null && !item.removable && item.removeHint != null) {
            Text(item.removeHint, color = style.muted, fontSize = 10.sp, lineHeight = 14.sp)
        }
    }
}

@Composable
internal fun PaletteColorSwatch(
    color: Int,
    style: PaletteEditorStyle,
    modifier: Modifier,
    onColorChange: ((Int) -> Unit)? = null,
    editTitle: String = "Palette color",
) {
    val colors = studioTheme.colors
    val editable = onColorChange != null
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    var pickerOpen by remember { mutableStateOf(false) }
    var anchorBounds by remember { mutableStateOf(IntRect.Zero) }
    val latestOnColorChange by rememberUpdatedState(onColorChange)
    val highlighted = editable && (hovered || pickerOpen)
    val interactionModifier = if (editable) {
        Modifier
            .pointerHoverIcon(PointerIcon(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)))
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = { pickerOpen = !pickerOpen },
            )
            .onGloballyPositioned { coordinates ->
                val bounds = coordinates.boundsInWindow()
                anchorBounds = IntRect(
                    bounds.left.roundToInt(),
                    bounds.top.roundToInt(),
                    bounds.right.roundToInt(),
                    bounds.bottom.roundToInt(),
                )
            }
    } else {
        Modifier
    }
    Box(
        modifier
            .then(interactionModifier)
            .background(if (highlighted) style.accent else style.border)
            .padding(if (highlighted) 2.dp else 1.dp),
    ) {
        Box(Modifier.fillMaxSize().clipToBounds()) {
            if ((color and 0xff) < 0xff) {
                Canvas(Modifier.fillMaxSize()) {
                    val cell = 6.dp.toPx()
                    val first = colors.WorkspaceCheckerLight
                    val second = colors.WorkspaceCheckerDark
                    var y = 0f
                    var row = 0
                    while (y < size.height) {
                        var x = 0f
                        var column = row
                        while (x < size.width) {
                            drawRect(
                                color = if (column % 2 == 0) first else second,
                                topLeft = Offset(x, y),
                                size = Size(cell, cell),
                            )
                            x += cell
                            column++
                        }
                        y += cell
                        row++
                    }
                }
            }
            Box(Modifier.fillMaxSize().background(rgbaToComposeColor(color)))
            if (highlighted) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
                StudioGlyph(
                    StudioGlyphKind.Pencil,
                    Color.White,
                    Modifier.align(Alignment.Center).size(11.dp),
                )
            }
        }
        if (pickerOpen && onColorChange != null) {
            StudioColorPickerPopup(
                title = editTitle,
                initial = rgbaToComposeColor(color),
                anchorBounds = anchorBounds,
                onColorChange = { next -> latestOnColorChange?.invoke(composeColorToRgba(next)) },
                onDismiss = { pickerOpen = false },
            )
        }
    }
}
