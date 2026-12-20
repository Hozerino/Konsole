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
import androidx.compose.foundation.layout.offset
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
 * Classic K98 push button: gray bevel, black default outline for primary
 * actions, inverted bevel and a one-pixel content nudge while held.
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
    val colors = studioTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction, enabled)
    val down = enabled && press > 0.001f
    val height = if (compact) StudioMetric.ControlSmall else StudioMetric.Control
    val contentColor = when {
        !enabled -> colors.TextFaint
        variant == StudioButtonVariant.Danger -> colors.Error
        down -> colors.Text
        hovered -> colors.Text
        else -> colors.Text
    }
    val restingFace = when {
        hovered && enabled -> lerp(colors.Panel, colors.BevelLight, 0.22f)
        else -> colors.Panel
    }
    val surfaceModifier = when {
        down -> Modifier.studioSunkenBevel(colors.Pressed, colors)
        variant == StudioButtonVariant.Ghost && !hovered && enabled -> Modifier
        else -> Modifier.studioRaisedBevel(
            background = restingFace,
            colors = colors,
            enabled = enabled,
            outline = if (variant == StudioButtonVariant.Primary && enabled) colors.BorderStrong else null,
        )
    }

    Box(
        modifier
            .height(height)
            .then(surfaceModifier)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = if (compact) 8.dp else 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.offset(
                x = if (down) 1.dp else 0.dp,
                y = if (down) 1.dp else 0.dp,
            ),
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
                fontFamily = studioTheme.type.ui,
                fontSize = 11.sp,
                fontWeight = if (variant == StudioButtonVariant.Primary) FontWeight.Bold else FontWeight.Normal,
                letterSpacing = 0.1.sp,
                maxLines = 1,
            )
        }
    }
}

/** Classic beveled gear plus label used by top chrome to open Settings. */
@Composable
internal fun StudioSettingsButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StudioButton(
        text = "Settings",
        onClick = onClick,
        modifier = modifier,
        compact = true,
        leading = { color ->
            StudioGlyph(StudioGlyphKind.Gear, color, Modifier.size(12.dp))
        },
    )
}

/** Square icon control used by toolbars, inspectors, and tab strips. */
@Composable
internal fun StudioIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    size: Dp = StudioMetric.ControlSmall,
    contentColor: Color? = null,
    content: @Composable (Color) -> Unit,
) {
    val colors = studioTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction, enabled)
    val down = enabled && press > 0.001f
    val color = contentColor ?: when {
        !enabled -> colors.TextFaint.copy(alpha = 0.55f)
        selected -> colors.OnSelection
        else -> colors.Text
    }
    val surfaceModifier = when {
        selected && down -> Modifier.studioSunkenBevel(colors.PressedStrong, colors)
        selected -> Modifier.studioRaisedBevel(
            background = colors.Selection,
            colors = colors,
            outline = colors.SelectionBorder,
        )
        down -> Modifier.studioSunkenBevel(colors.Pressed, colors)
        hovered && enabled -> Modifier.studioRaisedBevel(
            background = lerp(colors.Panel, colors.BevelLight, 0.22f),
            colors = colors,
        )
        else -> Modifier
    }
    Box(
        modifier
            .size(size)
            .then(surfaceModifier)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.offset(
                x = if (down && !selected) 1.dp else 0.dp,
                y = if (down && !selected) 1.dp else 0.dp,
            ),
        ) {
            content(color)
        }
    }
}

/** Compact checkbox that matches the sunken K98 field language. */
@Composable
internal fun StudioCheckbox(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val colors = studioTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction, enabled)
    val down = enabled && press > 0.001f
    Row(
        modifier
            .height(StudioMetric.ControlSmall)
            .background(
                when {
                    down -> colors.Pressed
                    hovered && enabled -> colors.Hover
                    else -> Color.Transparent
                },
            )
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = { onCheckedChange(!checked) },
            )
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.size(14.dp)
                .studioSunkenBevel(
                    background = if (enabled) colors.InputBackground else colors.Panel,
                    colors = colors,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                StudioGlyph(
                    StudioGlyphKind.Check,
                    if (enabled) colors.Accent else colors.TextFaint,
                    Modifier.size(9.dp),
                )
            }
        }
        Text(
            label,
            color = if (enabled) colors.Text else colors.TextFaint,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Single-line K98 text field: sunken white well with a navy caret. */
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
    supportingColor: Color = studioTheme.colors.TextMuted,
    minHeight: Dp = StudioMetric.Control,
    onDone: (() -> Unit)? = null,
    onCancel: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
) {
    val colors = studioTheme.colors
    var focused by remember { mutableStateOf(false) }
    val fieldFontSize = if (monospace) 14.sp else 12.sp
    val fieldLineHeight = if (monospace) 17.sp else 16.sp
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (label != null) {
            Text(
                label,
                color = if (isError) colors.Error else colors.Text,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            textStyle = TextStyle(
                color = when {
                    !enabled -> colors.TextFaint
                    isError -> colors.Error
                    else -> colors.Text
                },
                fontFamily = if (monospace) studioTheme.type.mono else studioTheme.type.ui,
                fontSize = fieldFontSize,
                lineHeight = fieldLineHeight,
            ),
            cursorBrush = SolidColor(colors.Accent),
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
                        .studioSunkenBevel(
                            background = if (enabled) colors.InputBackground else colors.Panel,
                            colors = colors,
                            accent = when {
                                isError -> colors.Error
                                focused && enabled -> colors.Accent
                                else -> null
                            },
                        )
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(
                            placeholder,
                            color = colors.TextFaint,
                            fontFamily = if (monospace) studioTheme.type.mono else studioTheme.type.ui,
                            fontSize = fieldFontSize,
                            lineHeight = fieldLineHeight,
                        )
                    }
                    inner()
                }
            },
        )
        if (supportingText != null) {
            Text(
                supportingText,
                color = if (isError) colors.Error else supportingColor,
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
    val colors = studioTheme.colors
    Dialog(onDismissRequest = onDismissRequest) {
        Column(
            modifier
                .width(width)
                .studioRaisedBevel(colors.Panel, colors, outline = colors.BorderStrong)
                .padding(3.dp),
        ) {
            Row(
                Modifier.fillMaxWidth()
                    .height(26.dp)
                    .background(colors.TitleBar)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title,
                    color = colors.TitleBarText,
                    fontFamily = studioTheme.type.ui,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(
                Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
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
}

/** Small bold label used to title sections without visual weight. */
@Composable
internal fun StudioSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = studioTheme.colors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text.uppercase(),
            Modifier.weight(1f),
            color = colors.Text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
        )
        trailing?.invoke()
    }
}

/** Two-or-more quiet buttons used inside inspectors and side panels. */
@Composable
internal fun StudioSegmentedControl(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = studioTheme.colors
    Row(
        modifier.fillMaxWidth()
            .height(StudioMetric.ControlSmall)
            .background(colors.Panel)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val interaction = remember(label) { MutableInteractionSource() }
            val hovered by interaction.collectIsHoveredAsState()
            val press = rememberStudioPressLevel(interaction)
            val down = press > 0.001f
            val surfaceModifier = when {
                selected && down -> Modifier.studioSunkenBevel(colors.PressedStrong, colors)
                selected -> Modifier.studioRaisedBevel(
                    background = colors.Selection,
                    colors = colors,
                    outline = colors.SelectionBorder,
                )
                down -> Modifier.studioSunkenBevel(colors.Pressed, colors)
                hovered -> Modifier.studioRaisedBevel(
                    background = lerp(colors.Panel, colors.BevelLight, 0.22f),
                    colors = colors,
                )
                else -> Modifier.studioRaisedBevel(colors.PanelRaised, colors)
            }
            Box(
                Modifier.weight(1f)
                    .fillMaxHeight()
                    .then(surfaceModifier)
                    .hoverable(interaction)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = { onSelect(index) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label.uppercase(),
                    color = when {
                        selected -> colors.OnSelection
                        else -> colors.Text
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp,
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
    val colors = studioTheme.colors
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
                        .studioRaisedBevel(colors.Panel, colors, outline = colors.BorderStrong)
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
                        color = colors.Text,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp,
                    )
                    shortcuts.forEach { (keys, action) ->
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                keys,
                                Modifier.width(110.dp),
                                color = colors.Accent,
                                fontFamily = studioTheme.type.mono,
                                fontSize = 12.sp,
                            )
                            Text(action, color = colors.TextMuted, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun StudioDivider(modifier: Modifier = Modifier) {
    val colors = studioTheme.colors
    Box(
        modifier.fillMaxWidth()
            .height(2.dp)
            .drawBehind {
                val t = 1.dp.toPx().coerceAtLeast(1f)
                drawRect(colors.BevelShadow, Offset.Zero, Size(size.width, t))
                drawRect(colors.BevelLight, Offset(0f, t), Size(size.width, t))
            },
    )
}

internal data class StudioMenuItem(
    val label: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
    val danger: Boolean = false,
    val description: String? = null,
)

/** Minimal right-click menu; gray raised frame, navy selection bar. */
@Composable
internal fun StudioContextMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    items: List<StudioMenuItem>,
    popupAlignment: Alignment? = null,
    popupOffset: IntOffset = IntOffset.Zero,
) {
    if (!expanded) return
    val colors = studioTheme.colors
    val menuContent: @Composable () -> Unit = {
        Column(
            Modifier
                .width(172.dp)
                .studioRaisedBevel(colors.Panel, colors, outline = colors.BorderStrong)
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
                val down = item.enabled && press > 0.001f
                val active = item.enabled && (hovered || down)
                val background = when {
                    !item.enabled -> Color.Transparent
                    down -> colors.PressedStrong
                    hovered -> colors.Selection
                    else -> Color.Transparent
                }
                Box(
                    Modifier.fillMaxWidth()
                        .height(StudioMetric.Row)
                        .background(background)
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
                            !item.enabled -> colors.TextFaint
                            active -> colors.OnSelection
                            item.danger -> colors.Error
                            else -> colors.Text
                        },
                        fontSize = 11.sp,
                    )
                    val description = item.description
                    if (active && description != null) {
                        Popup(
                            alignment = Alignment.TopStart,
                            offset = with(LocalDensity.current) { IntOffset(178.dp.roundToPx(), 0) },
                            onDismissRequest = {},
                            properties = PopupProperties(focusable = false),
                        ) {
                            Column(
                                Modifier.width(300.dp)
                                    .studioRaisedBevel(colors.Panel, colors, outline = colors.BorderStrong)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    item.label,
                                    color = colors.Text,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp,
                                )
                                Text(
                                    description,
                                    color = colors.TextMuted,
                                    fontSize = 11.sp,
                                    lineHeight = 16.sp,
                                )
                            }
                        }
                    }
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

internal fun Modifier.topRule(color: Color): Modifier = drawBehind {
    val stroke = 1.dp.toPx()
    drawLine(color, Offset(0f, stroke / 2f), Offset(size.width, stroke / 2f), stroke)
}

internal fun Modifier.bottomRule(color: Color): Modifier = drawBehind {
    val stroke = 1.dp.toPx()
    drawLine(color, Offset(0f, size.height - stroke / 2f), Offset(size.width, size.height - stroke / 2f), stroke)
}

internal fun Modifier.rightRule(color: Color): Modifier = drawBehind {
    val stroke = 1.dp.toPx()
    drawLine(color, Offset(size.width - stroke / 2f, 0f), Offset(size.width - stroke / 2f, size.height), stroke)
}
