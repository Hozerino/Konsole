package ide.compose.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntRect
import kotlin.math.roundToInt
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ColorsSettingsTab(
    draft: StudioThemeSettings,
    base: StudioThemeSpec,
    previewTheme: StudioThemeSpec,
    advanced: Boolean,
    onModeChange: (Boolean) -> Unit,
    onDraftChange: (StudioThemeSettings) -> Unit,
) {
    val colors = studioTheme.colors
    val resolved = previewTheme.colors
    StudioSegmentedControl(
        labels = listOf("Simple", "Advanced"),
        selectedIndex = if (advanced) 1 else 0,
        onSelect = { onModeChange(it == 1) },
    )
    if (!advanced) {
        Text(
            "Edit primary colors. Related borders, bevels, selection tones, checker shades, and status lights follow automatically.",
            color = colors.TextMuted,
            fontSize = 10.sp,
            lineHeight = 15.sp,
        )
        StudioColorGroup.entries.forEach { group ->
            val tokens = StudioColorToken.entries.filter { it.group == group && it.simple }
            if (tokens.isNotEmpty()) {
                StudioSectionLabel(group.label)
                Column(
                    Modifier.fillMaxWidth().studioEtchedBorder(colors).padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    tokens.forEach { token ->
                        ColorTokenRow(
                            token = token,
                            resolved = token.get(resolved),
                            overridden = token in draft.overrides,
                            showAuto = false,
                            onColorChange = { color ->
                                onDraftChange(draft.withOverride(base, token, color))
                            },
                            onReset = { onDraftChange(draft.resetToken(token)) },
                        )
                    }
                }
            }
        }
    } else {
        Text(
            "Edit every theme token. Values marked auto follow their source until you set a custom value here.",
            color = colors.TextMuted,
            fontSize = 10.sp,
            lineHeight = 15.sp,
        )
        StudioColorGroup.entries.forEach { group ->
            val tokens = StudioColorToken.entries.filter { it.group == group }
            StudioSectionLabel(group.label)
            Column(
                Modifier.fillMaxWidth().studioEtchedBorder(colors).padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                tokens.forEach { token ->
                    val overridden = token in draft.overrides
                    ColorTokenRow(
                        token = token,
                        resolved = token.get(resolved),
                        overridden = overridden,
                        showAuto = token.derivedFrom != null && !overridden,
                        onColorChange = { color ->
                            onDraftChange(draft.withOverride(base, token, color))
                        },
                        onReset = { onDraftChange(draft.resetToken(token)) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun ColorTokenRow(
    token: StudioColorToken,
    resolved: Color,
    overridden: Boolean,
    showAuto: Boolean,
    onColorChange: (Color) -> Unit,
    onReset: () -> Unit,
) {
    val colors = studioTheme.colors
    var pickerOpen by remember { mutableStateOf(false) }
    var swatchAnchor by remember { mutableStateOf(IntRect.Zero) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 26.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(Modifier.width(150.dp)) {
            Text(
                token.label,
                color = colors.Text,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val hint = when {
                showAuto -> "Auto from ${token.derivedFrom?.label ?: "source"}"
                overridden -> "Custom"
                else -> ""
            }
            if (hint.isNotEmpty()) {
                Text(
                    hint,
                    color = if (overridden) colors.Accent else colors.TextFaint,
                    fontSize = 8.sp,
                    lineHeight = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box {
            StudioColorSwatchButton(
                color = resolved,
                active = pickerOpen,
                onClick = { pickerOpen = !pickerOpen },
                modifier = Modifier.onGloballyPositioned { coordinates ->
                    val bounds = coordinates.boundsInWindow()
                    swatchAnchor = IntRect(
                        bounds.left.roundToInt(),
                        bounds.top.roundToInt(),
                        bounds.right.roundToInt(),
                        bounds.bottom.roundToInt(),
                    )
                },
            )
            if (pickerOpen) {
                StudioColorPickerPopup(
                    title = token.label,
                    initial = resolved,
                    anchorBounds = swatchAnchor,
                    onColorChange = onColorChange,
                    onDismiss = { pickerOpen = false },
                )
            }
        }
        ColorHexField(
            resolved = resolved,
            onColorChange = onColorChange,
            modifier = Modifier.width(104.dp),
        )
        StudioButton(
            text = "Reset",
            onClick = onReset,
            enabled = overridden,
            compact = true,
            variant = StudioButtonVariant.Ghost,
        )
    }
}

@Composable
internal fun ColorHexField(
    resolved: Color,
    onColorChange: (Color) -> Unit,
    modifier: Modifier = Modifier,
) {
    val canonical = remember(resolved) { resolved.toStudioHex() }
    var text by remember(canonical) { mutableStateOf(canonical) }
    StudioTextField(
        value = text,
        onValueChange = { input ->
            text = input
            parseStudioHex(input)?.let(onColorChange)
        },
        modifier = modifier,
        monospace = true,
        minHeight = 22.dp,
    )
}
