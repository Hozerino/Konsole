package ide.compose.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import konsole.PaletteFormat
import java.awt.Color as AwtColor
import javax.swing.JColorChooser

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
    val input: Color,
    val border: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val selection: Color,
    val error: Color,
    val success: Color,
)

internal val StudioPaletteStyle = PaletteEditorStyle(
    tile = StudioTheme.EditorBackground,
    tileRaised = StudioTheme.PanelRaised,
    input = StudioTheme.InputBackground,
    border = StudioTheme.Border,
    text = StudioTheme.Text,
    muted = StudioTheme.TextMuted,
    accent = StudioTheme.Accent,
    onAccent = Color(0xFF241A10),
    selection = StudioTheme.Selection,
    error = StudioTheme.Error,
    success = StudioTheme.Success,
)

/**
 * A palette editor that teaches the alias model while staying efficient:
 * swatches show every color at a glance, and the selected color gets one
 * focused form for naming, recoloring, and removal.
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
) {
    val selected = items.firstOrNull { it.key == selectedKey }
    val tileWidth: Dp = if (compact) 86.dp else 108.dp

    Column(modifier, verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    title,
                    color = style.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                )
                Box(
                    Modifier.background(style.tileRaised, RoundedCornerShape(20.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp),
                ) {
                    Text("${items.count { it.editable }}", color = style.muted, fontSize = 9.sp)
                }
            }
            Button(
                onClick = {
                    pickRgbaColor(selected?.color ?: OPAQUE_WHITE)?.let(onAddColor)
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = style.accent,
                    contentColor = style.onAccent,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.height(30.dp),
            ) {
                Text("+ $addLabel", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        Text(subtitle, color = style.muted, fontSize = 11.sp, lineHeight = 15.sp)

        if (items.isEmpty()) {
            Box(
                Modifier.fillMaxWidth()
                    .background(style.tile, RoundedCornerShape(6.dp))
                    .border(1.dp, style.border, RoundedCornerShape(6.dp))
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
                    PaletteTile(
                        item = item,
                        selected = item.key == selectedKey,
                        style = style,
                        width = tileWidth,
                        compact = compact,
                        onClick = { onSelect(item.key) },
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
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    Modifier.padding(top = 4.dp)
                        .size(6.dp)
                        .background(style.accent, RoundedCornerShape(50)),
                )
                Text(status, color = style.muted, fontSize = 10.sp, lineHeight = 14.sp)
            }
        }
    }
}

@Composable
private fun PaletteTile(
    item: PaletteEditorItem,
    selected: Boolean,
    style: PaletteEditorStyle,
    width: Dp,
    compact: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(7.dp)
    Column(
        Modifier.width(width)
            .clip(shape)
            .background(
                if (selected) style.selection.copy(alpha = 0.20f) else style.tile,
                shape,
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) style.accent else style.border,
                shape = shape,
            )
            .clickable(onClick = onClick)
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box {
            PaletteColorSwatch(
                color = item.color,
                style = style,
                modifier = Modifier.fillMaxWidth().height(if (compact) 26.dp else 30.dp),
                shape = RoundedCornerShape(4.dp),
            )
            if (selected) {
                SelectedBadge(
                    style = style,
                    modifier = Modifier.align(Alignment.TopEnd).padding(3.dp),
                )
            }
        }
        Text(
            item.alias.ifBlank { if (item.editable) "Unnamed" else "Eraser" },
            color = if (item.alias.isBlank() && item.editable) style.error else style.text,
            fontSize = 10.sp,
            fontWeight = if (item.alias.isBlank()) FontWeight.Normal else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!compact) {
            Text(
                "#" + PaletteFormat.hex(item.color).take(6),
                color = style.muted,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PaletteColorDetails(
    item: PaletteEditorItem,
    style: PaletteEditorStyle,
    allowEmptyAliases: Boolean,
    takenAliases: Set<String>,
    sameColorAliases: List<String>,
    onRename: (String, String) -> Unit,
    onChangeColor: ((String, Int) -> Unit)?,
    onRemove: ((String) -> Unit)?,
) {
    val shape = RoundedCornerShape(7.dp)
    Column(
        Modifier.fillMaxWidth()
            .background(style.tile, shape)
            .border(1.dp, style.border, shape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PaletteColorSwatch(
                color = item.color,
                style = style,
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(6.dp),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    item.alias.ifBlank { if (item.editable) "Unnamed color" else "Eraser" },
                    color = if (item.alias.isBlank() && item.editable) style.error else style.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (item.editable) {
                    Text(
                        "#" + PaletteFormat.hex(item.color),
                        color = style.muted,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                item.usage?.let { usage ->
                    Text(usage, color = style.muted, fontSize = 10.sp, lineHeight = 13.sp)
                }
                if (sameColorAliases.isNotEmpty()) {
                    Text(
                        "Same value as ${sameColorAliases.joinToString()}.",
                        color = style.muted,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                    )
                }
            }
        }

        if (!item.editable) {
            Text(
                "The eraser clears pixels back to transparent. It is always available and cannot be renamed.",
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
            canApply -> "Press Enter or choose Rename to apply this name."
            trimmed.isEmpty() -> "Optional. Name this color before using it in code."
            else -> "This is how the color appears in code."
        }

        OutlinedTextField(
            value = aliasDraft,
            onValueChange = { aliasDraft = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Code name", fontSize = 10.sp) },
            singleLine = true,
            isError = validationError != null,
            textStyle = TextStyle(fontSize = 12.sp),
            supportingText = {
                Text(
                    supportingMessage,
                    color = when {
                        validationError != null -> style.error
                        canApply -> style.success
                        else -> style.muted
                    },
                    fontSize = 10.sp,
                    maxLines = 2,
                )
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(
                onDone = { if (canApply) onRename(item.key, trimmed) },
            ),
            colors = paletteFieldColors(style),
        )

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = { onRename(item.key, trimmed) },
                enabled = canApply,
                colors = ButtonDefaults.buttonColors(
                    containerColor = style.accent,
                    contentColor = style.onAccent,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.height(30.dp),
            ) {
                Text(if (item.alias.isBlank()) "Name color" else "Rename", fontSize = 10.sp)
            }
            if (onChangeColor != null) {
                OutlinedButton(
                    onClick = {
                        pickRgbaColor(item.color)?.let { color -> onChangeColor(item.key, color) }
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = style.accent),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(30.dp),
                ) {
                    Text("Change…", fontSize = 10.sp)
                }
            }
            if (onRemove != null) {
                Spacer(Modifier.weight(1f))
                OutlinedButton(
                    onClick = { onRemove(item.key) },
                    enabled = item.removable,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = style.error,
                        disabledContentColor = style.muted,
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(30.dp),
                ) {
                    Text("Remove", fontSize = 10.sp)
                }
            }
        }

        if (onRemove != null && !item.removable && item.removeHint != null) {
            Text(item.removeHint, color = style.muted, fontSize = 10.sp, lineHeight = 14.sp)
        }
    }
}

@Composable
private fun PaletteColorSwatch(
    color: Int,
    style: PaletteEditorStyle,
    modifier: Modifier,
    shape: Shape,
) {
    Box(modifier.clip(shape)) {
        if ((color and 0xff) < 0xff) {
            Canvas(Modifier.fillMaxSize()) {
                val cell = 6.dp.toPx()
                val first = Color(0xFF50565E)
                val second = Color(0xFF393E45)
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
    }
}

@Composable
private fun SelectedBadge(style: PaletteEditorStyle, modifier: Modifier) {
    Canvas(modifier.size(16.dp)) {
        drawCircle(style.accent)
        val stroke = 1.7.dp.toPx()
        drawLine(
            color = style.onAccent,
            start = Offset(size.width * 0.28f, size.height * 0.53f),
            end = Offset(size.width * 0.44f, size.height * 0.68f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = style.onAccent,
            start = Offset(size.width * 0.44f, size.height * 0.68f),
            end = Offset(size.width * 0.74f, size.height * 0.34f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
internal fun paletteFieldColors(style: PaletteEditorStyle) = OutlinedTextFieldDefaults.colors(
    focusedTextColor = style.text,
    unfocusedTextColor = style.text,
    focusedContainerColor = style.input,
    unfocusedContainerColor = style.input,
    focusedBorderColor = style.accent,
    unfocusedBorderColor = style.border,
    focusedLabelColor = style.accent,
    unfocusedLabelColor = style.muted,
    cursorColor = style.accent,
    errorBorderColor = style.error,
    errorLabelColor = style.error,
    errorSupportingTextColor = style.error,
    focusedSupportingTextColor = style.muted,
    unfocusedSupportingTextColor = style.muted,
)

/** Converts an RGBA8888 palette value into a Compose color. */
internal fun rgbaToComposeColor(value: Int): Color = Color(
    red = (value ushr 24 and 0xff) / 255f,
    green = (value ushr 16 and 0xff) / 255f,
    blue = (value ushr 8 and 0xff) / 255f,
    alpha = (value and 0xff) / 255f,
)

/**
 * Validates a palette name while the user types. Returns `null` when the name
 * can be applied, or a short message explaining what to fix.
 */
internal fun paletteAliasIssue(
    alias: String,
    takenAliases: Set<String>,
    allowEmpty: Boolean,
): String? {
    val trimmed = alias.trim()
    if (trimmed.isEmpty()) {
        return if (allowEmpty) null else "Enter a name for this color."
    }
    PaletteFormat.aliasError(trimmed)?.let { return it }
    if (trimmed in takenAliases) {
        return "Another color already uses the name '$trimmed'."
    }
    return null
}

private fun pickRgbaColor(initial: Int): Int? {
    val alpha = if (initial and 0xff == 0) 0xff else initial and 0xff
    val current = AwtColor(
        initial ushr 24 and 0xff,
        initial ushr 16 and 0xff,
        initial ushr 8 and 0xff,
        alpha,
    )
    val chosen = JColorChooser.showDialog(null, "Choose Palette Color", current) ?: return null
    return (chosen.red shl 24) or (chosen.green shl 16) or (chosen.blue shl 8) or alpha
}

private const val OPAQUE_WHITE = 0xFFFFFFFF.toInt()
