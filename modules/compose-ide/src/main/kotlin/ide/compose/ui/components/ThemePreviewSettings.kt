package ide.compose.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun PreviewSettingsTab(
    draft: StudioThemeSettings,
    base: StudioThemeSpec,
    previewTheme: StudioThemeSpec,
) {
    val colors = studioTheme.colors
    StudioSectionLabel("Current selection")
    Text(
        "Preset: ${base.name}" +
            if (draft.overrides.isNotEmpty()) " with ${draft.overrides.size} override(s)" else "",
        color = colors.Text,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
    )
    Text(
        "IDE font: ${StudioFonts.uiOption(draft.uiFontId).label}",
        color = colors.TextMuted,
        fontSize = 10.sp,
    )
    Text(
        "Code font: ${StudioFonts.codeOption(draft.monoFontId).label}",
        color = colors.TextMuted,
        fontSize = 10.sp,
    )
    StudioDivider()
    val resolved = previewTheme.colors
    PreviewSwatchRow(
        "Chrome",
        listOf(
            resolved.Window,
            resolved.Panel,
            resolved.TitleBar,
            resolved.Accent,
            resolved.Selection,
            resolved.Text,
        ),
    )
    PreviewSwatchRow(
        "Workspace",
        listOf(
            resolved.Desktop,
            resolved.WorkspaceBackground,
            resolved.WorkspaceCheckerLight,
            resolved.WorkspaceCheckerDark,
            resolved.EditorBackground,
            resolved.InputBackground,
        ),
    )
    PreviewSwatchRow(
        "Syntax",
        listOf(
            resolved.CodeKeyword,
            resolved.CodeString,
            resolved.CodeNumber,
            resolved.CodeType,
            resolved.CodeComment,
            resolved.SearchHighlight,
        ),
    )
    PreviewSwatchRow(
        "Status",
        listOf(
            resolved.Success,
            resolved.Warning,
            resolved.Error,
            resolved.Info,
            resolved.StatusBuilding,
            resolved.StatusRunning,
            resolved.StatusCrashed,
        ),
    )
    PreviewSwatchRow("Flags", resolved.FlagColors)
    Text(
        "The live preview on the right updates as you edit. Apply saves settings in the install folder; Cancel discards changes.",
        color = colors.TextMuted,
        fontSize = 10.sp,
        lineHeight = 15.sp,
    )
}

@Composable
internal fun PreviewSwatchRow(label: String, swatches: List<Color>) {
    val colors = studioTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = colors.Text, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            swatches.forEach { color ->
                Box(Modifier.size(22.dp).background(color).border(1.dp, colors.BorderStrong))
            }
        }
    }
}

@Composable
internal fun ThemePreviewPanel(theme: StudioThemeSpec, modifier: Modifier = Modifier) {
    StudioAppTheme(theme = theme) {
        val colors = studioTheme.colors
        Column(modifier.verticalScroll(rememberScrollState())) {
            Column(
                Modifier.fillMaxWidth()
                    .studioRaisedBevel(colors.Window, colors, outline = colors.BorderStrong)
                    .padding(3.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth()
                        .height(24.dp)
                        .background(colors.TitleBar)
                        .padding(horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(6.dp).studioThinRaised(colors, colors.BevelSoftLight))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        "KONSOLE",
                        color = colors.TitleBarText,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                    )
                    Spacer(Modifier.weight(1f))
                    Text("Preview", color = colors.TitleBarTextInactive, fontSize = 9.sp)
                }
                Column(
                    Modifier.fillMaxWidth().background(colors.Panel).padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Text(
                        "Live preview",
                        color = colors.Text,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "Interface text and muted helper copy.",
                        color = colors.TextMuted,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StudioButton(
                            "Primary",
                            onClick = {},
                            variant = StudioButtonVariant.Primary,
                            compact = true,
                        )
                        StudioButton("Button", onClick = {}, compact = true)
                    }
                    Box(
                        Modifier.fillMaxWidth()
                            .studioSunkenBevel(colors.EditorBackground, colors)
                            .padding(6.dp),
                    ) {
                        Text(
                            previewCode(colors),
                            color = colors.Text,
                            fontFamily = studioTheme.type.mono,
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                        )
                    }
                    Text(
                        "Selected row text",
                        Modifier.fillMaxWidth()
                            .background(colors.Selection)
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        color = colors.OnSelection,
                        fontSize = 10.sp,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        listOf(
                            colors.Success,
                            colors.Warning,
                            colors.Error,
                            colors.Info,
                            colors.StatusBuilding,
                            colors.StatusRunning,
                            colors.StatusCrashed,
                        ).forEach { color ->
                            Box(Modifier.size(10.dp).background(color).border(1.dp, colors.Border))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        colors.FlagColors.take(8).forEach { color ->
                            Box(Modifier.size(14.dp).background(color).border(1.dp, colors.Border))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun previewCode(colors: StudioColors) = buildAnnotatedString {
    withStyle(SpanStyle(color = colors.CodeKeyword)) { append("fun ") }
    withStyle(SpanStyle(color = colors.CodeType)) { append("main") }
    append("() {\n  ")
    withStyle(SpanStyle(color = colors.CodeType)) { append("graphics") }
    append(".")
    withStyle(SpanStyle(color = colors.CodeKeyword)) { append("cls") }
    append("(")
    withStyle(SpanStyle(color = colors.CodeNumber)) { append("0") }
    append(") ")
    withStyle(SpanStyle(color = colors.CodeComment)) { append("// draw") }
    append("\n}")
}

internal fun overrideCountLabel(count: Int): String =
    if (count == 1) "1 color override" else "$count color overrides"
