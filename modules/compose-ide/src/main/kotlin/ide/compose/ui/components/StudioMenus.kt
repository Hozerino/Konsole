package ide.compose.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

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
