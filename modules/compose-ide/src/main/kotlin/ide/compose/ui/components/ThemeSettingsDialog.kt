package ide.compose.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntRect
import kotlin.math.roundToInt
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.domain.ProjectPropertiesDocument

private enum class SettingsTab(val label: String) {
    Theme("Theme"),
    Colors("Colors"),
    Fonts("Fonts"),
    Preview("Preview"),
    Project("Project"),
}

/**
 * Shared theme customization dialog opened from the top Settings button on
 * both the start screen and the editor window. Edits stay in a local draft
 * with a live preview until Apply; Cancel discards them.
 */
@Composable
internal fun ThemeSettingsDialog(
    currentSettings: StudioThemeSettings,
    onCancel: () -> Unit,
    onApply: (StudioThemeSettings) -> Unit,
    projectProperties: ProjectPropertiesDocument? = null,
    onSaveProjectProperties: ((String) -> String?)? = null,
    projectNeedsUpdate: Boolean = false,
    onForceUpdateProject: (() -> String?)? = null,
) {
    var draft by remember { mutableStateOf(currentSettings.sanitized()) }
    var tab by remember { mutableStateOf(SettingsTab.Theme) }
    var advancedColors by remember { mutableStateOf(false) }
    var projectDraft by remember(projectProperties?.path) {
        mutableStateOf(projectProperties?.content.orEmpty())
    }
    var projectError by remember { mutableStateOf<String?>(null) }
    var confirmingForceUpdate by remember(projectProperties?.path) { mutableStateOf(false) }
    var forceUpdateError by remember(projectProperties?.path) { mutableStateOf<String?>(null) }
    val base = StudioThemes.resolve(draft.baseId)
    val previewTheme = remember(draft) { StudioThemeResolver.resolve(draft) }
    val tabs = if (projectProperties != null) {
        SettingsTab.entries
    } else {
        SettingsTab.entries.filter { it != SettingsTab.Project }
    }
    val currentTab = if (tab == SettingsTab.Project && projectProperties == null) {
        SettingsTab.Theme
    } else {
        tab
    }

    StudioDialog(
        title = "Settings",
        onDismissRequest = onCancel,
        width = 860.dp,
        actions = {
            StudioButton(
                "Reset",
                onClick = {
                    if (currentTab == SettingsTab.Project) {
                        projectDraft = projectProperties?.content.orEmpty()
                        projectError = null
                        confirmingForceUpdate = false
                        forceUpdateError = null
                    } else {
                        draft = draft.resetToPresetDefaults()
                    }
                },
                variant = StudioButtonVariant.Ghost,
            )
            Spacer(Modifier.weight(1f))
            StudioButton("Cancel", onClick = onCancel, variant = StudioButtonVariant.Ghost)
            StudioButton(
                "Apply",
                onClick = {
                    val document = projectProperties
                    val saveError = if (document != null && projectDraft != document.content) {
                        onSaveProjectProperties?.invoke(projectDraft)
                    } else {
                        null
                    }
                    if (saveError != null) {
                        projectError = saveError
                    } else {
                        onApply(draft.sanitized())
                    }
                },
                variant = StudioButtonVariant.Primary,
            )
        },
    ) {
        StudioSegmentedControl(
            labels = tabs.map { it.label },
            selectedIndex = tabs.indexOf(currentTab).coerceAtLeast(0),
            onSelect = { tab = tabs[it] },
        )
        Row(
            Modifier.fillMaxWidth().height(430.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (currentTab) {
                    SettingsTab.Theme -> ThemeSettingsTab(
                        draft = draft,
                        previewTheme = previewTheme,
                        onDraftChange = { draft = it },
                    )
                    SettingsTab.Colors -> ColorsSettingsTab(
                        draft = draft,
                        base = base,
                        previewTheme = previewTheme,
                        advanced = advancedColors,
                        onModeChange = { advancedColors = it },
                        onDraftChange = { draft = it },
                    )
                    SettingsTab.Fonts -> FontsSettingsTab(
                        draft = draft,
                        onDraftChange = { draft = it },
                    )
                    SettingsTab.Preview -> PreviewSettingsTab(
                        draft = draft,
                        base = base,
                        previewTheme = previewTheme,
                    )
                    SettingsTab.Project -> {
                        val document = projectProperties
                        if (document != null) {
                            ProjectSettingsTab(
                                document = document,
                                content = projectDraft,
                                error = projectError,
                                projectNeedsUpdate = projectNeedsUpdate,
                                forceUpdateAvailable = onForceUpdateProject != null,
                                forceUpdateError = forceUpdateError,
                                confirmingForceUpdate = confirmingForceUpdate,
                                onContentChange = { content ->
                                    projectDraft = content
                                    projectError = null
                                },
                                onRequestForceUpdate = {
                                    confirmingForceUpdate = true
                                    forceUpdateError = null
                                },
                                onCancelForceUpdate = {
                                    confirmingForceUpdate = false
                                    forceUpdateError = null
                                },
                                onConfirmForceUpdate = {
                                    val updateError = onForceUpdateProject?.invoke()
                                    confirmingForceUpdate = false
                                    forceUpdateError = updateError
                                },
                            )
                        }
                    }
                }
            }
            Column(Modifier.width(272.dp).fillMaxHeight()) {
                ThemePreviewPanel(
                    theme = previewTheme,
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                )
            }
        }
    }
}

@Composable
private fun ProjectSettingsTab(
    document: ProjectPropertiesDocument,
    content: String,
    error: String?,
    projectNeedsUpdate: Boolean,
    forceUpdateAvailable: Boolean,
    forceUpdateError: String?,
    confirmingForceUpdate: Boolean,
    onContentChange: (String) -> Unit,
    onRequestForceUpdate: () -> Unit,
    onCancelForceUpdate: () -> Unit,
    onConfirmForceUpdate: () -> Unit,
) {
    val colors = studioTheme.colors
    StudioSectionLabel("Project update")
    Text(
        if (projectNeedsUpdate) {
            "This project was opened without updating. Update it to install this IDE's current " +
                "engine library, build script, and project metadata."
        } else {
            "Force an update to reinstall this IDE's engine library, build script, and project " +
                "metadata even when the project already reports the current release."
        },
        color = colors.TextMuted,
        fontSize = 10.sp,
        lineHeight = 15.sp,
    )
    if (forceUpdateError != null) {
        Text(
            forceUpdateError,
            color = colors.Error,
            fontSize = 10.sp,
            lineHeight = 15.sp,
        )
    }
    if (confirmingForceUpdate) {
        Column(
            Modifier.fillMaxWidth()
                .studioRaisedBevel(
                    background = colors.Panel,
                    colors = colors,
                    outline = colors.Warning,
                )
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                "Update this project now?",
                color = colors.Text,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "The current engine library and build script are installed, project metadata is " +
                    "updated, and missing configuration files are created. Game source code and " +
                    "existing art assets are kept. No build is started.",
                color = colors.TextMuted,
                fontSize = 10.sp,
                lineHeight = 15.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioButton(
                    "Update project",
                    onClick = onConfirmForceUpdate,
                    variant = StudioButtonVariant.Primary,
                    compact = true,
                )
                StudioButton(
                    "Back",
                    onClick = onCancelForceUpdate,
                    variant = StudioButtonVariant.Ghost,
                    compact = true,
                )
            }
        }
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StudioButton(
                "Force update project",
                onClick = onRequestForceUpdate,
                enabled = forceUpdateAvailable && content == document.content,
                compact = true,
            )
            if (content != document.content) {
                Text(
                    "Apply or reset property edits before updating.",
                    color = colors.Warning,
                    fontSize = 10.sp,
                    lineHeight = 15.sp,
                )
            }
        }
    }
    StudioDivider()
    StudioSectionLabel("Project settings")
    Text(
        "Shows the project's konsole.properties file. Changes are written when you click Apply.",
        color = colors.TextMuted,
        fontSize = 10.sp,
        lineHeight = 15.sp,
    )
    Row(
        Modifier.fillMaxWidth()
            .studioSunkenBevel(colors.Panel, colors)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            document.path,
            Modifier.weight(1f),
            color = colors.Text,
            fontFamily = studioTheme.type.mono,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            if (document.exists) "FILE" else "NEW FILE",
            color = if (document.exists) colors.TextFaint else colors.Warning,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
        )
    }
    Box(
        Modifier.fillMaxWidth()
            .height(220.dp)
            .studioSunkenBevel(
                background = colors.InputBackground,
                colors = colors,
                accent = if (error != null) colors.Error else null,
            )
            .padding(6.dp),
    ) {
        BasicTextField(
            value = content,
            onValueChange = onContentChange,
            textStyle = TextStyle(
                color = colors.Text,
                fontFamily = studioTheme.type.mono,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            ),
            cursorBrush = SolidColor(colors.Accent),
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        )
    }
    if (error != null) {
        Text(
            error,
            color = colors.Error,
            fontSize = 10.sp,
            lineHeight = 15.sp,
        )
    }
    Text(
        "Properties use key=value lines. screen.width, screen.height, tilemap.width, and " +
            "tilemap.height control the game window and tile map size.",
        color = colors.TextMuted,
        fontSize = 10.sp,
        lineHeight = 15.sp,
    )
}

@Composable
private fun ThemeSettingsTab(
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

@Composable
private fun ColorsSettingsTab(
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
private fun ColorTokenRow(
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
private fun ColorHexField(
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

@Composable
private fun FontsSettingsTab(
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
private fun FontChoiceRow(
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
private fun FontSample(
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

@Composable
private fun PreviewSettingsTab(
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
private fun PreviewSwatchRow(label: String, swatches: List<Color>) {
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
private fun ThemePreviewPanel(theme: StudioThemeSpec, modifier: Modifier = Modifier) {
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
private fun previewCode(colors: StudioColors) = buildAnnotatedString {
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

private fun overrideCountLabel(count: Int): String =
    if (count == 1) "1 color override" else "$count color overrides"
