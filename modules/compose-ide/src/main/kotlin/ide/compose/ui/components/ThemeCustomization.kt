package ide.compose.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import java.util.Locale

/** Curated groups shown in the simple color editor. */
internal enum class StudioColorGroup(val label: String) {
    Chrome("Core chrome"),
    Workspace("Workspace"),
    Syntax("Syntax"),
    Status("Status"),
    Flags("Flags"),
}

/**
 * Every editable color token in [StudioColors]. Tokens are ordered by group so
 * the advanced editor and persisted JSON can iterate them deterministically.
 */
internal enum class StudioColorToken(
    val id: String,
    val label: String,
    val group: StudioColorGroup,
    val simple: Boolean = false,
) {
    // Core chrome.
    Window("window", "Window / panels", StudioColorGroup.Chrome, simple = true),
    Panel("panel", "Panel", StudioColorGroup.Chrome),
    PanelRaised("panelRaised", "Raised panel", StudioColorGroup.Chrome),
    TitleBar("titleBar", "Title bar", StudioColorGroup.Chrome, simple = true),
    TitleBarInactive("titleBarInactive", "Inactive title bar", StudioColorGroup.Chrome),
    TitleBarText("titleBarText", "Title text", StudioColorGroup.Chrome),
    TitleBarTextInactive("titleBarTextInactive", "Inactive title text", StudioColorGroup.Chrome),
    Text("text", "Text", StudioColorGroup.Chrome, simple = true),
    TextMuted("textMuted", "Muted text", StudioColorGroup.Chrome),
    TextFaint("textFaint", "Faint text", StudioColorGroup.Chrome),
    TextBright("textBright", "Bright text", StudioColorGroup.Chrome),
    Accent("accent", "Accent / focus", StudioColorGroup.Chrome, simple = true),
    AccentText("accentText", "Accent text", StudioColorGroup.Chrome),
    AccentSoft("accentSoft", "Accent soft fill", StudioColorGroup.Chrome),
    Selection("selection", "Selection", StudioColorGroup.Chrome, simple = true),
    SelectionBorder("selectionBorder", "Selection border", StudioColorGroup.Chrome),
    OnSelection("onSelection", "Text on selection", StudioColorGroup.Chrome),
    Border("border", "Border", StudioColorGroup.Chrome),
    BorderStrong("borderStrong", "Strong border", StudioColorGroup.Chrome),
    BevelLight("bevelLight", "Bevel light", StudioColorGroup.Chrome),
    BevelSoftLight("bevelSoftLight", "Bevel soft light", StudioColorGroup.Chrome),
    BevelShadow("bevelShadow", "Bevel shadow", StudioColorGroup.Chrome),
    BevelDark("bevelDark", "Bevel dark", StudioColorGroup.Chrome),
    Hover("hover", "Hover tint", StudioColorGroup.Chrome),
    Pressed("pressed", "Pressed face", StudioColorGroup.Chrome),
    PressedStrong("pressedStrong", "Pressed strong", StudioColorGroup.Chrome),
    PressedBorder("pressedBorder", "Pressed border", StudioColorGroup.Chrome),
    Scrim("scrim", "Modal scrim", StudioColorGroup.Chrome),

    // Workspace and editors.
    Desktop("desktop", "Desktop", StudioColorGroup.Workspace, simple = true),
    WorkspaceBackground("workspaceBackground", "Workspace", StudioColorGroup.Workspace, simple = true),
    WorkspaceCheckerLight("workspaceCheckerLight", "Checker light", StudioColorGroup.Workspace),
    WorkspaceCheckerDark("workspaceCheckerDark", "Checker dark", StudioColorGroup.Workspace),
    WorkspaceGrid("workspaceGrid", "Workspace grid", StudioColorGroup.Workspace),
    WorkspaceGridStrong("workspaceGridStrong", "Strong grid", StudioColorGroup.Workspace),
    WorkspaceGuide("workspaceGuide", "Workspace guide", StudioColorGroup.Workspace),
    EditorBackground("editorBackground", "Editor background", StudioColorGroup.Workspace, simple = true),
    InputBackground("inputBackground", "Input background", StudioColorGroup.Workspace),

    // Syntax and search.
    CodeKeyword("codeKeyword", "Keyword", StudioColorGroup.Syntax, simple = true),
    CodeString("codeString", "String", StudioColorGroup.Syntax, simple = true),
    CodeNumber("codeNumber", "Number", StudioColorGroup.Syntax, simple = true),
    CodeType("codeType", "Type", StudioColorGroup.Syntax, simple = true),
    CodeComment("codeComment", "Comment", StudioColorGroup.Syntax, simple = true),
    SearchHighlight("searchHighlight", "Search highlight", StudioColorGroup.Syntax, simple = true),
    SearchHighlightActive("searchHighlightActive", "Active search highlight", StudioColorGroup.Syntax),

    // Status colors.
    Success("success", "Success", StudioColorGroup.Status, simple = true),
    Warning("warning", "Warning", StudioColorGroup.Status, simple = true),
    Error("error", "Error", StudioColorGroup.Status, simple = true),
    Info("info", "Info", StudioColorGroup.Status, simple = true),
    StatusBuilding("statusBuilding", "Building status", StudioColorGroup.Status),
    StatusRunning("statusRunning", "Running status", StudioColorGroup.Status),
    StatusCrashed("statusCrashed", "Crashed status", StudioColorGroup.Status),

    // Flag markers.
    Flag1("flag1", "Flag 1", StudioColorGroup.Flags, simple = true),
    Flag2("flag2", "Flag 2", StudioColorGroup.Flags, simple = true),
    Flag3("flag3", "Flag 3", StudioColorGroup.Flags, simple = true),
    Flag4("flag4", "Flag 4", StudioColorGroup.Flags, simple = true),
    Flag5("flag5", "Flag 5", StudioColorGroup.Flags, simple = true),
    Flag6("flag6", "Flag 6", StudioColorGroup.Flags, simple = true),
    Flag7("flag7", "Flag 7", StudioColorGroup.Flags, simple = true),
    Flag8("flag8", "Flag 8", StudioColorGroup.Flags, simple = true);

    /** Tokens whose tone follows another token unless explicitly overridden. */
    val derivedFrom: StudioColorToken?
        get() = when (this) {
            Panel, PanelRaised, Border, BorderStrong, BevelLight, BevelSoftLight,
            BevelShadow, BevelDark, Hover, Pressed, PressedStrong, PressedBorder -> Window
            TitleBarInactive, TitleBarText, TitleBarTextInactive -> TitleBar
            TextMuted, TextFaint, TextBright -> Text
            AccentText, AccentSoft -> Accent
            SelectionBorder, OnSelection -> Selection
            WorkspaceCheckerLight, WorkspaceCheckerDark, WorkspaceGrid, WorkspaceGridStrong ->
                WorkspaceBackground
            InputBackground -> EditorBackground
            SearchHighlightActive -> SearchHighlight
            StatusBuilding -> Info
            StatusRunning -> Success
            StatusCrashed -> Error
            else -> null
        }

    fun get(colors: StudioColors): Color = when (this) {
        Window -> colors.Window
        Panel -> colors.Panel
        PanelRaised -> colors.PanelRaised
        TitleBar -> colors.TitleBar
        TitleBarInactive -> colors.TitleBarInactive
        TitleBarText -> colors.TitleBarText
        TitleBarTextInactive -> colors.TitleBarTextInactive
        Text -> colors.Text
        TextMuted -> colors.TextMuted
        TextFaint -> colors.TextFaint
        TextBright -> colors.TextBright
        Accent -> colors.Accent
        AccentText -> colors.AccentText
        AccentSoft -> colors.AccentSoft
        Selection -> colors.Selection
        SelectionBorder -> colors.SelectionBorder
        OnSelection -> colors.OnSelection
        Border -> colors.Border
        BorderStrong -> colors.BorderStrong
        BevelLight -> colors.BevelLight
        BevelSoftLight -> colors.BevelSoftLight
        BevelShadow -> colors.BevelShadow
        BevelDark -> colors.BevelDark
        Hover -> colors.Hover
        Pressed -> colors.Pressed
        PressedStrong -> colors.PressedStrong
        PressedBorder -> colors.PressedBorder
        Scrim -> colors.Scrim
        Desktop -> colors.Desktop
        WorkspaceBackground -> colors.WorkspaceBackground
        WorkspaceCheckerLight -> colors.WorkspaceCheckerLight
        WorkspaceCheckerDark -> colors.WorkspaceCheckerDark
        WorkspaceGrid -> colors.WorkspaceGrid
        WorkspaceGridStrong -> colors.WorkspaceGridStrong
        WorkspaceGuide -> colors.WorkspaceGuide
        EditorBackground -> colors.EditorBackground
        InputBackground -> colors.InputBackground
        CodeKeyword -> colors.CodeKeyword
        CodeString -> colors.CodeString
        CodeNumber -> colors.CodeNumber
        CodeType -> colors.CodeType
        CodeComment -> colors.CodeComment
        SearchHighlight -> colors.SearchHighlight
        SearchHighlightActive -> colors.SearchHighlightActive
        Success -> colors.Success
        Warning -> colors.Warning
        Error -> colors.Error
        Info -> colors.Info
        StatusBuilding -> colors.StatusBuilding
        StatusRunning -> colors.StatusRunning
        StatusCrashed -> colors.StatusCrashed
        Flag1 -> colors.FlagColors.getOrElse(0) { colors.Accent }
        Flag2 -> colors.FlagColors.getOrElse(1) { colors.Accent }
        Flag3 -> colors.FlagColors.getOrElse(2) { colors.Accent }
        Flag4 -> colors.FlagColors.getOrElse(3) { colors.Accent }
        Flag5 -> colors.FlagColors.getOrElse(4) { colors.Accent }
        Flag6 -> colors.FlagColors.getOrElse(5) { colors.Accent }
        Flag7 -> colors.FlagColors.getOrElse(6) { colors.Accent }
        Flag8 -> colors.FlagColors.getOrElse(7) { colors.Accent }
    }

    fun set(colors: StudioColors, value: Color): StudioColors = when (this) {
        Window -> colors.copy(Window = value)
        Panel -> colors.copy(Panel = value)
        PanelRaised -> colors.copy(PanelRaised = value)
        TitleBar -> colors.copy(TitleBar = value)
        TitleBarInactive -> colors.copy(TitleBarInactive = value)
        TitleBarText -> colors.copy(TitleBarText = value)
        TitleBarTextInactive -> colors.copy(TitleBarTextInactive = value)
        Text -> colors.copy(Text = value)
        TextMuted -> colors.copy(TextMuted = value)
        TextFaint -> colors.copy(TextFaint = value)
        TextBright -> colors.copy(TextBright = value)
        Accent -> colors.copy(Accent = value)
        AccentText -> colors.copy(AccentText = value)
        AccentSoft -> colors.copy(AccentSoft = value)
        Selection -> colors.copy(Selection = value)
        SelectionBorder -> colors.copy(SelectionBorder = value)
        OnSelection -> colors.copy(OnSelection = value)
        Border -> colors.copy(Border = value)
        BorderStrong -> colors.copy(BorderStrong = value)
        BevelLight -> colors.copy(BevelLight = value)
        BevelSoftLight -> colors.copy(BevelSoftLight = value)
        BevelShadow -> colors.copy(BevelShadow = value)
        BevelDark -> colors.copy(BevelDark = value)
        Hover -> colors.copy(Hover = value)
        Pressed -> colors.copy(Pressed = value)
        PressedStrong -> colors.copy(PressedStrong = value)
        PressedBorder -> colors.copy(PressedBorder = value)
        Scrim -> colors.copy(Scrim = value)
        Desktop -> colors.copy(Desktop = value)
        WorkspaceBackground -> colors.copy(WorkspaceBackground = value)
        WorkspaceCheckerLight -> colors.copy(WorkspaceCheckerLight = value)
        WorkspaceCheckerDark -> colors.copy(WorkspaceCheckerDark = value)
        WorkspaceGrid -> colors.copy(WorkspaceGrid = value)
        WorkspaceGridStrong -> colors.copy(WorkspaceGridStrong = value)
        WorkspaceGuide -> colors.copy(WorkspaceGuide = value)
        EditorBackground -> colors.copy(EditorBackground = value)
        InputBackground -> colors.copy(InputBackground = value)
        CodeKeyword -> colors.copy(CodeKeyword = value)
        CodeString -> colors.copy(CodeString = value)
        CodeNumber -> colors.copy(CodeNumber = value)
        CodeType -> colors.copy(CodeType = value)
        CodeComment -> colors.copy(CodeComment = value)
        SearchHighlight -> colors.copy(SearchHighlight = value)
        SearchHighlightActive -> colors.copy(SearchHighlightActive = value)
        Success -> colors.copy(Success = value)
        Warning -> colors.copy(Warning = value)
        Error -> colors.copy(Error = value)
        Info -> colors.copy(Info = value)
        StatusBuilding -> colors.copy(StatusBuilding = value)
        StatusRunning -> colors.copy(StatusRunning = value)
        StatusCrashed -> colors.copy(StatusCrashed = value)
        Flag1 -> colors.copy(FlagColors = colors.FlagColors.replacingFlag(0, value))
        Flag2 -> colors.copy(FlagColors = colors.FlagColors.replacingFlag(1, value))
        Flag3 -> colors.copy(FlagColors = colors.FlagColors.replacingFlag(2, value))
        Flag4 -> colors.copy(FlagColors = colors.FlagColors.replacingFlag(3, value))
        Flag5 -> colors.copy(FlagColors = colors.FlagColors.replacingFlag(4, value))
        Flag6 -> colors.copy(FlagColors = colors.FlagColors.replacingFlag(5, value))
        Flag7 -> colors.copy(FlagColors = colors.FlagColors.replacingFlag(6, value))
        Flag8 -> colors.copy(FlagColors = colors.FlagColors.replacingFlag(7, value))
    }

    companion object {
        fun fromId(id: String): StudioColorToken? =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}

private fun List<Color>.replacingFlag(index: Int, value: Color): List<Color> {
    val updated = toMutableList()
    while (updated.size <= index) updated.add(value)
    updated[index] = value
    return updated
}

/**
 * Auto-derives related tones from an edited source token. Only tokens whose
 * source chain contains an explicit override are derived, so untouched presets
 * keep their authored values exactly.
 */
internal fun deriveStudioColor(token: StudioColorToken, source: Color, isDark: Boolean): Color {
    val sourceLuminance = source.luminance()
    val lightSource = sourceLuminance > 0.42f
    val contrast = if (lightSource) Color.Black else Color.White
    return when (token) {
        StudioColorToken.Panel -> source
        StudioColorToken.PanelRaised ->
            lerp(source, Color.White, if (isDark) 0.06f else 0.12f)
        StudioColorToken.TitleBarInactive -> {
            val gray = Color(sourceLuminance, sourceLuminance, sourceLuminance)
            lerp(source, gray, 0.72f)
        }
        StudioColorToken.TitleBarText -> contrast
        StudioColorToken.TitleBarTextInactive -> lerp(contrast, source, 0.35f)
        StudioColorToken.TextMuted -> source.copy(alpha = 0.72f)
        StudioColorToken.TextFaint -> source.copy(alpha = 0.50f)
        StudioColorToken.TextBright -> source
        StudioColorToken.AccentText ->
            if (sourceLuminance > 0.5f) Color(0xFF17130A) else Color.White
        StudioColorToken.AccentSoft -> source.copy(alpha = 0.20f)
        StudioColorToken.SelectionBorder -> lerp(source, contrast, 0.30f)
        StudioColorToken.OnSelection -> contrast
        StudioColorToken.Border -> lerp(source, contrast, 0.35f)
        StudioColorToken.BorderStrong -> lerp(source, contrast, 0.75f)
        StudioColorToken.BevelLight ->
            lerp(source, Color.White, if (isDark) 0.24f else 0.55f)
        StudioColorToken.BevelSoftLight ->
            lerp(source, Color.White, if (isDark) 0.10f else 0.16f)
        StudioColorToken.BevelShadow ->
            lerp(source, Color.Black, if (isDark) 0.50f else 0.32f)
        StudioColorToken.BevelDark ->
            lerp(source, Color.Black, if (isDark) 0.72f else 0.92f)
        StudioColorToken.Hover ->
            if (lightSource) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.08f)
        StudioColorToken.Pressed ->
            lerp(source, contrast, if (isDark) 0.12f else 0.18f)
        StudioColorToken.PressedStrong ->
            lerp(source, contrast, if (isDark) 0.28f else 0.50f)
        StudioColorToken.PressedBorder -> lerp(source, contrast, 0.55f)
        StudioColorToken.WorkspaceCheckerLight -> lerp(source, contrast, 0.28f)
        StudioColorToken.WorkspaceCheckerDark -> lerp(source, contrast, 0.12f)
        StudioColorToken.WorkspaceGrid -> contrast.copy(alpha = 0.35f)
        StudioColorToken.WorkspaceGridStrong -> contrast.copy(alpha = 0.75f)
        StudioColorToken.InputBackground -> source
        StudioColorToken.SearchHighlightActive -> lerp(source, Color(0xFFFF8800), 0.35f)
        StudioColorToken.StatusBuilding,
        StudioColorToken.StatusRunning,
        StudioColorToken.StatusCrashed -> source
        else -> source
    }
}

/** User-editable theme state: a base preset, token overrides, and font picks. */
internal data class StudioThemeSettings(
    val baseId: String = StudioThemes.default.id,
    val overrides: Map<StudioColorToken, Color> = emptyMap(),
    val uiFontId: String = StudioFonts.DefaultUiId,
    val monoFontId: String = StudioFonts.DefaultCodeId,
) {
    fun withOverride(base: StudioThemeSpec, token: StudioColorToken, color: Color): StudioThemeSettings {
        val updated = overrides.toMutableMap()
        if (color == token.get(base.colors)) {
            updated.remove(token)
        } else {
            updated[token] = color
        }
        return copy(overrides = updated)
    }

    fun resetToken(token: StudioColorToken): StudioThemeSettings =
        copy(overrides = overrides - token)

    fun resetColors(): StudioThemeSettings = copy(overrides = emptyMap())

    fun resetToPresetDefaults(): StudioThemeSettings =
        StudioThemeSettings(baseId = StudioThemes.resolve(baseId).id)

    fun sanitized(): StudioThemeSettings = copy(
        baseId = StudioThemes.resolve(baseId).id,
        uiFontId = StudioFonts.uiOption(uiFontId).id,
        monoFontId = StudioFonts.codeOption(monoFontId).id,
        overrides = overrides.filterKeys { it in StudioColorToken.entries },
    )
}

internal object StudioThemeResolver {
    fun resolveColors(base: StudioThemeSpec, overrides: Map<StudioColorToken, Color>): StudioColors {
        val effectiveOverrides = overrides.filter { (token, color) -> color != token.get(base.colors) }
        val cache = mutableMapOf<StudioColorToken, Color>()

        fun hasChainOverride(token: StudioColorToken): Boolean =
            token in effectiveOverrides || token.derivedFrom?.let(::hasChainOverride) == true

        fun resolveToken(token: StudioColorToken): Color {
            cache[token]?.let { return it }
            val explicit = effectiveOverrides[token]
            val derived = token.derivedFrom?.takeIf { hasChainOverride(it) }?.let { source ->
                deriveStudioColor(token, resolveToken(source), base.isDark)
            }
            val value = explicit ?: derived ?: token.get(base.colors)
            cache[token] = value
            return value
        }

        var colors = base.colors
        StudioColorToken.entries.forEach { token ->
            colors = token.set(colors, resolveToken(token))
        }
        return colors
    }

    fun resolve(settings: StudioThemeSettings): StudioThemeSpec {
        val clean = settings.sanitized()
        val base = StudioThemes.resolve(clean.baseId)
        val colors = resolveColors(base, clean.overrides)
        val ui = StudioFonts.uiOption(clean.uiFontId)
        val mono = StudioFonts.codeOption(clean.monoFontId)
        return StudioThemeSpec(
            id = base.id,
            name = base.name,
            isDark = base.isDark,
            colors = colors,
            type = studioTypography(ui.family, mono.family),
        )
    }
}

internal fun Color.toStudioHex(): String {
    val argb = toArgb()
    val alpha = (argb ushr 24) and 0xFF
    return if (alpha == 0xFF) {
        String.format(Locale.ROOT, "#%06X", argb and 0xFFFFFF)
    } else {
        String.format(Locale.ROOT, "#%08X", argb)
    }
}

internal fun parseStudioHex(input: String): Color? {
    val hex = input.trim().removePrefix("#")
    if (hex.length != 6 && hex.length != 8) return null
    if (hex.any { !(it.isDigit() || it.lowercaseChar() in 'a'..'f') }) return null
    val value = hex.toLongOrNull(16) ?: return null
    val argb = if (hex.length == 6) 0xFF000000L or value else value
    return Color(argb.toInt())
}
