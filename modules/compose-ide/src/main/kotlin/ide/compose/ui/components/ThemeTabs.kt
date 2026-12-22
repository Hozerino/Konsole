package ide.compose.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ThemeSettingsTab(
    draft: StudioThemeSettings,
    previewTheme: StudioThemeSpec,
    onDraftChange: (StudioThemeSettings) -> Unit,
) {
    val colors = studioTheme.colors
    StudioSectionLabel("Base preset")
    Text(
        "Start from a preset, then customize colors and fonts. Switching presets clears color overrides but keeps font choices.",
        color = colors.TextMuted,
        fontSize = 10.sp,
        lineHeight = 15.sp,
    )
    StudioThemes.presets.forEach { preset ->
        val selected = draft.baseId == preset.id
        val presetColors = preset.colors
        Row(
            Modifier.fillMaxWidth()
                .studioRaisedBevel(
                    background = if (selected) colors.Selection else colors.Panel,
                    colors = colors,
                    outline = if (selected) colors.BorderStrong else colors.Border,
                )
                .clickable {
                    onDraftChange(draft.copy(baseId = preset.id, overrides = emptyMap()))
                }
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                listOf(
                    presetColors.Window,
                    presetColors.Panel,
                    presetColors.Accent,
                    presetColors.EditorBackground,
                    presetColors.Text,
                ).forEach { swatch ->
                    Box(
                        Modifier.size(16.dp)
                            .background(swatch)
                            .border(
                                1.dp,
                                if (selected) colors.OnSelection.copy(alpha = 0.5f) else colors.Border,
                            ),
                    )
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    preset.name,
                    color = if (selected) colors.OnSelection else colors.Text,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    if (preset.isDark) {
                        "Dark K98 recolor with pixel fonts"
                    } else {
                        "Classic K98 chrome with pixel fonts"
                    },
                    color = if (selected) colors.OnSelection.copy(alpha = 0.8f) else colors.TextMuted,
                    fontSize = 10.sp,
                )
            }
            if (selected) {
                StudioGlyph(StudioGlyphKind.Check, colors.OnSelection, Modifier.size(12.dp))
            }
        }
    }
    StudioDivider()
    Text(
        "Current theme: ${previewTheme.name}",
        color = colors.Text,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
    )
    Text(
        "${overrideCountLabel(draft.overrides.size)} • IDE: " +
            "${StudioFonts.uiOption(draft.uiFontId).label} • Code: " +
            StudioFonts.codeOption(draft.monoFontId).label,
        color = colors.TextMuted,
        fontSize = 10.sp,
        lineHeight = 15.sp,
    )
}
