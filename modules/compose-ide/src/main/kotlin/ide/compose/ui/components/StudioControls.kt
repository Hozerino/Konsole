package ide.compose.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

internal enum class StudioButtonVariant { Primary, Secondary, Ghost, Danger }

/**
 * Flat, square action control. Hover is the only motion; there are no shadows
 * or rounded corners to soften the chrome.
 */
@Composable
internal fun StudioButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    variant: StudioButtonVariant = StudioButtonVariant.Secondary,
    compact: Boolean = false,
    leading: (@Composable (Color) -> Unit)? = null,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction, enabled)
    val height = if (compact) StudioMetric.ControlSmall else StudioMetric.Control
    val contentColor = when {
        !enabled -> StudioTheme.TextFaint
        variant == StudioButtonVariant.Primary -> StudioTheme.AccentText
        variant == StudioButtonVariant.Danger -> StudioTheme.Error
        press > 0f -> pressColor(StudioTheme.Text, StudioTheme.TextBright, press)
        else -> StudioTheme.Text
    }
    val baseBackground = when {
        !enabled -> Color.Transparent
        variant == StudioButtonVariant.Primary ->
            if (hovered) lerp(StudioTheme.Accent, Color.White, 0.10f) else StudioTheme.Accent
        hovered && variant == StudioButtonVariant.Danger -> StudioTheme.Error.copy(alpha = 0.12f)
        hovered -> StudioTheme.PanelRaised
        else -> Color.Transparent
    }
    val pressedBackground = when (variant) {
        StudioButtonVariant.Primary -> lerp(StudioTheme.Accent, Color.Black, 0.20f)
        StudioButtonVariant.Danger -> StudioTheme.Error.copy(alpha = 0.26f)
        StudioButtonVariant.Secondary,
        StudioButtonVariant.Ghost,
        -> StudioTheme.Pressed
    }
    val background = if (enabled) pressColor(baseBackground, pressedBackground, press) else baseBackground
    val baseBorder = when {
        !enabled -> StudioTheme.Border
        variant == StudioButtonVariant.Primary -> StudioTheme.Accent
        variant == StudioButtonVariant.Danger -> StudioTheme.Error.copy(alpha = 0.45f)
        variant == StudioButtonVariant.Secondary -> StudioTheme.BorderStrong
        else -> Color.Transparent
    }
    val pressedBorder = when (variant) {
        StudioButtonVariant.Primary -> lerp(StudioTheme.Accent, Color.White, 0.35f)
        StudioButtonVariant.Danger -> StudioTheme.Error
        StudioButtonVariant.Secondary,
        StudioButtonVariant.Ghost,
        -> StudioTheme.PressedBorder
    }
    val borderColor = if (enabled) pressColor(baseBorder, pressedBorder, press) else baseBorder

    Row(
        modifier
            .height(height)
            .background(background)
            .border(1.dp, borderColor)
            .studioPressedInset(press)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = if (compact) 8.dp else 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (leading != null) {
            leading(contentColor)
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text,
            color = contentColor,
            fontSize = 11.sp,
            fontWeight = if (variant == StudioButtonVariant.Primary) FontWeight.SemiBold else FontWeight.Medium,
            letterSpacing = 0.2.sp,
            maxLines = 1,
        )
    }
}

/** Square icon control used by toolbars, inspectors, and tab strips. */
@Composable
internal fun StudioIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    size: Dp = StudioMetric.ControlSmall,
    content: @Composable (Color) -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction, enabled)
    val color = when {
        !enabled -> StudioTheme.TextFaint.copy(alpha = 0.55f)
        selected || press > 0f -> StudioTheme.TextBright
        else -> StudioTheme.Text
    }
    val baseBackground = when {
        selected -> StudioTheme.Selection
        hovered && enabled -> StudioTheme.PanelRaised
        else -> Color.Transparent
    }
    val pressedBackground = if (selected) StudioTheme.PressedStrong else StudioTheme.Pressed
    val background = if (enabled) pressColor(baseBackground, pressedBackground, press) else baseBackground
    val baseBorder = if (selected) StudioTheme.SelectionBorder else Color.Transparent
    val pressedBorder = if (selected) StudioTheme.Accent else StudioTheme.PressedBorder
    val borderColor = if (enabled) pressColor(baseBorder, pressedBorder, press) else baseBorder
    Box(
        modifier
            .size(size)
            .background(background)
            .border(1.dp, borderColor)
            .studioPressedInset(press)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        content(color)
    }
}

/** Compact checkbox that matches the square control language. */
@Composable
internal fun StudioCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction, enabled)
    Row(
        modifier
            .height(StudioMetric.ControlSmall)
            .background(pressColor(Color.Transparent, StudioTheme.Pressed, press))
            .border(1.dp, pressColor(Color.Transparent, StudioTheme.PressedBorder, press))
            .studioPressedInset(press)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = { onCheckedChange(!checked) },
            )
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        val boxBackground = if (checked) {
            pressColor(StudioTheme.Accent, lerp(StudioTheme.Accent, Color.Black, 0.18f), press)
        } else {
            Color.Transparent
        }
        val boxBorder = when {
            !enabled -> StudioTheme.Border
            checked -> pressColor(StudioTheme.Accent, lerp(StudioTheme.Accent, Color.White, 0.35f), press)
            press > 0f -> pressColor(
                if (hovered) StudioTheme.BorderStrong else StudioTheme.Border,
                StudioTheme.PressedBorder,
                press,
            )
            hovered -> StudioTheme.BorderStrong
            else -> StudioTheme.Border
        }
        Box(
            Modifier.size(13.dp)
                .background(boxBackground)
                .border(1.dp, boxBorder),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                StudioGlyph(StudioGlyphKind.Check, StudioTheme.AccentText, Modifier.size(9.dp))
            }
        }
        Text(
            label,
            color = when {
                !enabled -> StudioTheme.TextFaint
                else -> pressColor(StudioTheme.Text, StudioTheme.TextBright, press)
            },
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Single-line text field with the IDE's flat border treatment. */
@Composable
internal fun StudioTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    enabled: Boolean = true,
    isError: Boolean = false,
    monospace: Boolean = false,
    supportingText: String? = null,
    supportingColor: Color = StudioTheme.TextMuted,
    minHeight: Dp = StudioMetric.Control,
    onDone: (() -> Unit)? = null,
    onCancel: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
) {
    var focused by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (label != null) {
            Text(
                label.uppercase(),
                color = if (isError) StudioTheme.Error else StudioTheme.TextMuted,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.7.sp,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            textStyle = TextStyle(
                color = if (enabled) StudioTheme.Text else StudioTheme.TextFaint,
                fontFamily = if (monospace) FontFamily.Monospace else FontFamily.SansSerif,
                fontSize = if (monospace) 11.sp else 12.sp,
            ),
            cursorBrush = SolidColor(StudioTheme.Accent),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                .onFocusChanged { focused = it.isFocused }
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) {
                        false
                    } else {
                        when {
                            event.key == Key.Enter && onDone != null -> {
                                onDone()
                                true
                            }
                            event.key == Key.Escape && onCancel != null -> {
                                onCancel()
                                true
                            }
                            else -> false
                        }
                    }
                },
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth()
                        .heightIn(min = minHeight)
                        .background(StudioTheme.InputBackground)
                        .border(
                            1.dp,
                            when {
                                isError -> StudioTheme.Error
                                focused -> StudioTheme.Accent
                                else -> StudioTheme.Border
                            },
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(
                            placeholder,
                            color = StudioTheme.TextFaint,
                            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.SansSerif,
                            fontSize = if (monospace) 11.sp else 12.sp,
                        )
                    }
                    inner()
                }
            },
        )
        if (supportingText != null) {
            Text(
                supportingText,
                color = if (isError) StudioTheme.Error else supportingColor,
                fontSize = 10.sp,
                lineHeight = 14.sp,
            )
        }
    }
}

/** Square modal used for file operations and close prompts. */
@Composable
internal fun StudioDialog(
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 420.dp,
    actions: @Composable RowScope.() -> Unit,
    body: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismissRequest) {
        Column(
            modifier
                .width(width)
                .background(StudioTheme.Panel)
                .border(1.dp, StudioTheme.BorderStrong)
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                title,
                color = StudioTheme.TextBright,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { body() }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
    }
}

/** Tiny uppercase label used to title sections without visual weight. */
@Composable
internal fun StudioSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text.uppercase(),
            Modifier.weight(1f),
            color = StudioTheme.TextMuted,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.9.sp,
        )
        trailing?.invoke()
    }
}

/** Two-or-more quiet tabs used inside inspectors and side panels. */
@Composable
internal fun StudioSegmentedControl(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth()
            .height(StudioMetric.ControlSmall)
            .background(StudioTheme.InputBackground)
            .border(1.dp, StudioTheme.Border)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val interaction = remember(label) { MutableInteractionSource() }
            val hovered by interaction.collectIsHoveredAsState()
            val press = rememberStudioPressLevel(interaction)
            val baseBackground = when {
                selected -> StudioTheme.Selection
                hovered -> StudioTheme.Hover
                else -> Color.Transparent
            }
            val pressedBackground = if (selected) StudioTheme.PressedStrong else StudioTheme.Pressed
            val baseBorder = if (selected) StudioTheme.SelectionBorder else Color.Transparent
            val pressedBorder = if (selected) StudioTheme.Accent else StudioTheme.PressedBorder
            Box(
                Modifier.weight(1f)
                    .fillMaxHeight()
                    .background(pressColor(baseBackground, pressedBackground, press))
                    .border(1.dp, pressColor(baseBorder, pressedBorder, press))
                    .studioPressedInset(press)
                    .hoverable(interaction)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = { onSelect(index) },
                    )
                    .drawBehind {
                        val color = when {
                            selected -> StudioTheme.Accent
                            press > 0.001f -> StudioTheme.Accent.copy(alpha = press * 0.8f)
                            else -> Color.Transparent
                        }
                        if (color.alpha > 0f) {
                            val stroke = 2.dp.toPx()
                            drawRect(
                                color,
                                topLeft = Offset(0f, size.height - stroke),
                                size = Size(size.width, stroke),
                            )
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label.uppercase(),
                    color = when {
                        selected -> StudioTheme.TextBright
                        press > 0f -> pressColor(StudioTheme.TextMuted, StudioTheme.TextBright, press)
                        else -> StudioTheme.TextMuted
                    },
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp,
                )
            }
        }
    }
}

/** Small keyboard-shortcut popover so inspectors stay free of cheat sheets. */
@Composable
internal fun StudioHelpPopover(
    title: String,
    shortcuts: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        StudioIconButton(
            onClick = { expanded = !expanded },
            selected = expanded,
            size = 22.dp,
        ) { color ->
            StudioGlyph(StudioGlyphKind.Help, color, Modifier.size(12.dp))
        }
        if (expanded) {
            Popup(
                alignment = Alignment.TopEnd,
                offset = with(LocalDensity.current) { IntOffset(0, 26.dp.roundToPx()) },
                onDismissRequest = { expanded = false },
                properties = PopupProperties(focusable = true),
            ) {
                Column(
                    Modifier.width(236.dp)
                        .background(StudioTheme.PanelRaised)
                        .border(1.dp, StudioTheme.BorderStrong)
                        .padding(10.dp)
                        .onPreviewKeyEvent { event ->
                            if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                                expanded = false
                                true
                            } else {
                                false
                            }
                        },
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        title.uppercase(),
                        color = StudioTheme.TextMuted,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                    )
                    shortcuts.forEach { (keys, action) ->
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                keys,
                                Modifier.width(100.dp),
                                color = StudioTheme.Text,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                            )
                            Text(action, color = StudioTheme.TextMuted, fontSize = 9.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun StudioDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(StudioTheme.Border))
}

internal data class StudioMenuItem(
    val label: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val danger: Boolean = false,
)

/** Minimal right-click menu; square, one pixel border, quiet hover. */
@Composable
internal fun StudioContextMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    items: List<StudioMenuItem>,
    popupAlignment: Alignment? = null,
    popupOffset: IntOffset = IntOffset.Zero,
) {
    if (!expanded) return
    val menuContent: @Composable () -> Unit = {
        Column(
            Modifier
                .width(172.dp)
                .clipToBounds()
                .background(StudioTheme.PanelRaised)
                .border(1.dp, StudioTheme.BorderStrong)
                .padding(3.dp)
                .onPreviewKeyEvent { event ->
                    if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                        onDismissRequest()
                        true
                    } else {
                        false
                    }
                },
        ) {
            items.forEach { item ->
                val interaction = remember(item) { MutableInteractionSource() }
                val hovered by interaction.collectIsHoveredAsState()
                val press = rememberStudioPressLevel(interaction, item.enabled)
                val baseBackground = if (hovered && item.enabled) StudioTheme.Selection else Color.Transparent
                val pressedBackground = if (item.danger) {
                    StudioTheme.Error.copy(alpha = 0.28f)
                } else {
                    StudioTheme.PressedStrong
                }
                val background = if (item.enabled) {
                    pressColor(baseBackground, pressedBackground, press)
                } else {
                    baseBackground
                }
                val pressedBorder = if (item.danger) {
                    StudioTheme.Error.copy(alpha = 0.75f)
                } else {
                    StudioTheme.PressedBorder
                }
                Box(
                    Modifier.fillMaxWidth()
                        .height(StudioMetric.Row)
                        .background(background)
                        .border(1.dp, pressColor(Color.Transparent, pressedBorder, press))
                        .studioPressedInset(press)
                        .hoverable(interaction)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            enabled = item.enabled,
                            onClick = {
                                onDismissRequest()
                                item.onClick()
                            },
                        )
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        item.label,
                        color = when {
                            !item.enabled -> StudioTheme.TextFaint
                            item.danger -> StudioTheme.Error
                            press > 0f -> pressColor(StudioTheme.Text, StudioTheme.TextBright, press)
                            else -> StudioTheme.Text
                        },
                        fontSize = 11.sp,
                    )
                }
            }
        }
    }
    if (popupAlignment == null) {
        Popup(
            onDismissRequest = onDismissRequest,
            properties = PopupProperties(focusable = true),
            content = menuContent,
        )
    } else {
        Popup(
            alignment = popupAlignment,
            offset = popupOffset,
            onDismissRequest = onDismissRequest,
            properties = PopupProperties(focusable = true),
            content = menuContent,
        )
    }
}

internal fun Modifier.topRule(color: Color = StudioTheme.Border): Modifier = drawBehind {
    val stroke = 1.dp.toPx()
    drawLine(color, Offset(0f, stroke / 2f), Offset(size.width, stroke / 2f), stroke)
}

internal fun Modifier.bottomRule(color: Color = StudioTheme.Border): Modifier = drawBehind {
    val stroke = 1.dp.toPx()
    drawLine(color, Offset(0f, size.height - stroke / 2f), Offset(size.width, size.height - stroke / 2f), stroke)
}

internal fun Modifier.rightRule(color: Color = StudioTheme.Border): Modifier = drawBehind {
    val stroke = 1.dp.toPx()
    drawLine(color, Offset(size.width - stroke / 2f, 0f), Offset(size.width - stroke / 2f, size.height), stroke)
}
