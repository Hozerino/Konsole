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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
