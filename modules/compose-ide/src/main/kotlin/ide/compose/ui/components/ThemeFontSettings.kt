package ide.compose.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun FontsSettingsTab(
    draft: StudioThemeSettings,
    onDraftChange: (StudioThemeSettings) -> Unit,
) {
    val colors = studioTheme.colors
    Text(
        "Choose an IDE font for panels, buttons, and menus, and a separate code font for editors and code previews.",
        color = colors.TextMuted,
        fontSize = 10.sp,
        lineHeight = 15.sp,
    )
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            StudioSectionLabel("IDE font")
            Column(
                Modifier.fillMaxWidth().studioSunkenBevel(colors.InputBackground, colors).padding(3.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                StudioFonts.uiOptions.forEach { option ->
                    FontChoiceRow(
                        option = option,
                        selected = draft.uiFontId == option.id,
                        onSelect = { onDraftChange(draft.copy(uiFontId = option.id)) },
                    )
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            StudioSectionLabel("Code font")
            Column(
                Modifier.fillMaxWidth().studioSunkenBevel(colors.InputBackground, colors).padding(3.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                StudioFonts.codeOptions.forEach { option ->
                    FontChoiceRow(
                        option = option,
                        selected = draft.monoFontId == option.id,
                        onSelect = { onDraftChange(draft.copy(monoFontId = option.id)) },
                    )
                }
            }
        }
    }
    StudioDivider()
    StudioSectionLabel("Font preview")
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FontSample(
            caption = "IDE text",
            sample = "Aa Bb Cc 0123 — Panels, menus, buttons",
            family = StudioFonts.uiOption(draft.uiFontId).family,
            modifier = Modifier.weight(1f),
        )
        FontSample(
            caption = "Code text",
            sample = "fun main() { graphics.cls(0) }",
            family = StudioFonts.codeOption(draft.monoFontId).family,
            modifier = Modifier.weight(1f),
        )
    }
    Text(
        "Bundled fonts travel with the IDE and work offline. System options use the operating system's generic sans, serif, or monospace families.",
        color = colors.TextMuted,
        fontSize = 10.sp,
        lineHeight = 15.sp,
    )
}

@Composable
internal fun FontChoiceRow(
    option: StudioFontOption,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val colors = studioTheme.colors
    val foreground = if (selected) colors.OnSelection else colors.Text
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 28.dp)
            .background(if (selected) colors.Selection else Color.Transparent)
            .then(
                if (selected) Modifier.border(1.dp, colors.SelectionBorder) else Modifier,
            )
            .clickable(onClick = onSelect)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.size(14.dp).studioSunkenBevel(
                if (selected) colors.SelectionBorder else colors.InputBackground,
                colors,
            ),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                StudioGlyph(StudioGlyphKind.Check, colors.OnSelection, Modifier.size(9.dp))
            }
        }
        Text(
            option.label,
            Modifier.weight(1f),
            color = foreground,
            fontFamily = option.family,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            if (option.bundled) "BUNDLED" else "SYSTEM",
            color = if (selected) foreground.copy(alpha = 0.75f) else colors.TextFaint,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
            maxLines = 1,
        )
    }
}

@Composable
internal fun FontSample(
    caption: String,
    sample: String,
    family: FontFamily,
    modifier: Modifier = Modifier,
) {
    val colors = studioTheme.colors
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(caption, color = colors.TextMuted, fontSize = 9.sp)
        Box(
            Modifier.fillMaxWidth()
                .studioSunkenBevel(colors.EditorBackground, colors)
                .padding(horizontal = 6.dp, vertical = 5.dp),
        ) {
            Text(
                sample,
                color = colors.Text,
                fontFamily = family,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
