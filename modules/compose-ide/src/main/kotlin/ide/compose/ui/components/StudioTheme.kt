package ide.compose.ui.components

import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Every visual decision that distinguishes one IDE theme from another.
 *
 * Screens and controls read these values through [studioTheme]; they must not
 * carry their own colors or font families. Adding a theme means defining one
 * more [StudioThemeSpec] and supplying it to [StudioAppTheme].
 */
@Immutable
internal data class StudioThemeSpec(
    val id: String,
    val name: String,
    val isDark: Boolean,
    val colors: StudioColors,
    val type: StudioTypography,
)

@Immutable
internal data class StudioColors(
    // Classic desktop chrome and working surfaces.
    val Desktop: Color,
    val Window: Color,
    val Panel: Color,
    val PanelRaised: Color,
    val EditorBackground: Color,
    val InputBackground: Color,
    val WorkspaceBackground: Color,
    val WorkspaceCheckerLight: Color,
    val WorkspaceCheckerDark: Color,
    val WorkspaceGrid: Color,
    val WorkspaceGridStrong: Color,
    val WorkspaceGuide: Color,
    val Scrim: Color,

    // Raised and sunken borders.
    val Border: Color,
    val BorderStrong: Color,
    val BevelLight: Color,
    val BevelSoftLight: Color,
    val BevelShadow: Color,
    val BevelDark: Color,
    val Hover: Color,
    val Pressed: Color,
    val PressedStrong: Color,
    val PressedBorder: Color,

    // Title bars and text.
    val TitleBar: Color,
    val TitleBarInactive: Color,
    val TitleBarText: Color,
    val TitleBarTextInactive: Color,
    val Text: Color,
    val TextMuted: Color,
    val TextFaint: Color,
    val TextBright: Color,
    val OnSelection: Color,

    // Focus, selection, and actions.
    val Accent: Color,
    val AccentText: Color,
    val AccentSoft: Color,
    val Selection: Color,
    val SelectionBorder: Color,

    // Status and syntax.
    val Success: Color,
    val Warning: Color,
    val Error: Color,
    val Info: Color,
    val StatusBuilding: Color,
    val StatusRunning: Color,
    val StatusCrashed: Color,
    val CodeKeyword: Color,
    val CodeString: Color,
    val CodeNumber: Color,
    val CodeType: Color,
    val CodeComment: Color,
    val SearchHighlight: Color,
    val SearchHighlightActive: Color,

    // Flag markers. These are UI labels, never project palette data.
    val FlagColors: List<Color>,
)

@Immutable
internal data class StudioTypography(
    val ui: FontFamily,
    val mono: FontFamily,
    val body: TextStyle,
    val small: TextStyle,
    val label: TextStyle,
    val heading: TextStyle,
    val title: TextStyle,
    val display: TextStyle,
    val code: TextStyle,
    val codeSmall: TextStyle,
)

/** A selectable interface or code font. Bundled fonts travel inside the IDE. */
internal data class StudioFontOption(
    val id: String,
    val label: String,
    val bundled: Boolean,
    val family: FontFamily,
)

/**
 * Font catalog and defaults. The bundled pixel fonts stay the offline defaults;
 * generic system families are available as optional alternatives.
 */
internal object StudioFonts {
    const val DefaultUiId = "pixelify"
    const val DefaultCodeId = "vt323"

    /** Fonts travel inside the IDE so portable builds never depend on system fonts. */
    private val PixelUiFamily: FontFamily by lazy {
        FontFamily(
            Font(resource = "ide/fonts/PixelifySans.ttf", weight = FontWeight.Normal),
            Font(resource = "ide/fonts/PixelifySans.ttf", weight = FontWeight.SemiBold),
            Font(resource = "ide/fonts/PixelifySans.ttf", weight = FontWeight.Bold),
        )
    }

    private val PixelMonoFamily: FontFamily by lazy {
        FontFamily(Font(resource = "ide/fonts/VT323-Regular.ttf", weight = FontWeight.Normal))
    }

    val Pixelify = StudioFontOption("pixelify", "Pixelify Sans", bundled = true, family = PixelUiFamily)
    val Vt323 = StudioFontOption("vt323", "VT323", bundled = true, family = PixelMonoFamily)
    val SystemSans = StudioFontOption("system-sans", "System Sans", bundled = false, family = FontFamily.SansSerif)
    val SystemSerif = StudioFontOption("system-serif", "System Serif", bundled = false, family = FontFamily.Serif)
    val SystemMono = StudioFontOption("system-mono", "System Mono", bundled = false, family = FontFamily.Monospace)

    val uiOptions: List<StudioFontOption> = listOf(
        Pixelify,
        Vt323,
        SystemSans,
        SystemSerif,
        SystemMono,
    )

    val codeOptions: List<StudioFontOption> = listOf(
        Vt323,
        SystemMono,
        SystemSans,
        SystemSerif,
    )

    fun uiOption(id: String?): StudioFontOption =
        uiOptions.firstOrNull { it.id == id } ?: Pixelify

    fun codeOption(id: String?): StudioFontOption =
        codeOptions.firstOrNull { it.id == id } ?: Vt323

    fun isUiId(id: String?): Boolean = uiOptions.any { it.id == id }
    fun isCodeId(id: String?): Boolean = codeOptions.any { it.id == id }
}

private val K98Typography = studioTypography(StudioFonts.Pixelify.family, StudioFonts.Vt323.family)

internal fun studioTypography(ui: FontFamily, mono: FontFamily): StudioTypography = StudioTypography(
    ui = ui,
    mono = mono,
    body = TextStyle(fontFamily = ui, fontSize = 12.sp, lineHeight = 16.sp),
    small = TextStyle(fontFamily = ui, fontSize = 11.sp, lineHeight = 14.sp),
    label = TextStyle(
        fontFamily = ui,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.sp,
    ),
    heading = TextStyle(
        fontFamily = ui,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Bold,
    ),
    title = TextStyle(
        fontFamily = ui,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Bold,
    ),
    display = TextStyle(
        fontFamily = ui,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
    ),
    code = TextStyle(fontFamily = mono, fontSize = 16.sp, lineHeight = 20.sp),
    codeSmall = TextStyle(fontFamily = mono, fontSize = 14.sp, lineHeight = 17.sp),
)

internal val K98Theme = StudioThemeSpec(
    id = "k98",
    name = "K98",
    isDark = false,
    colors = StudioColors(
        Desktop = Color(0xFF008080),
        Window = Color(0xFFC0C0C0),
        Panel = Color(0xFFC0C0C0),
        PanelRaised = Color(0xFFC0C0C0),
        EditorBackground = Color(0xFFFFFFFF),
        InputBackground = Color(0xFFFFFFFF),
        WorkspaceBackground = Color(0xFF606060),
        WorkspaceCheckerLight = Color(0xFFA8A8A8),
        WorkspaceCheckerDark = Color(0xFF808080),
        WorkspaceGrid = Color(0x66FFFFFF),
        WorkspaceGridStrong = Color(0xCCFFFFFF),
        WorkspaceGuide = Color(0xFFFFFF00),
        Scrim = Color(0x99000000),

        Border = Color(0xFF808080),
        BorderStrong = Color(0xFF000000),
        BevelLight = Color(0xFFFFFFFF),
        BevelSoftLight = Color(0xFFDFDFDF),
        BevelShadow = Color(0xFF808080),
        BevelDark = Color(0xFF000000),
        Hover = Color(0x14000000),
        Pressed = Color(0xFFA0A0A0),
        PressedStrong = Color(0xFF000060),
        PressedBorder = Color(0xFF000000),

        TitleBar = Color(0xFF000080),
        TitleBarInactive = Color(0xFF808080),
        TitleBarText = Color(0xFFFFFFFF),
        TitleBarTextInactive = Color(0xFFD8D8D8),
        Text = Color(0xFF000000),
        TextMuted = Color(0xFF404040),
        TextFaint = Color(0xFF808080),
        TextBright = Color(0xFF000000),
        OnSelection = Color(0xFFFFFFFF),

        Accent = Color(0xFF000080),
        AccentText = Color(0xFFFFFFFF),
        AccentSoft = Color(0x33000080),
        Selection = Color(0xFF000080),
        SelectionBorder = Color(0xFF000000),

        Success = Color(0xFF008000),
        Warning = Color(0xFF808000),
        Error = Color(0xFFC00000),
        Info = Color(0xFF000080),
        StatusBuilding = Color(0xFF000080),
        StatusRunning = Color(0xFF008000),
        StatusCrashed = Color(0xFFC00000),
        CodeKeyword = Color(0xFF000080),
        CodeString = Color(0xFF800000),
        CodeNumber = Color(0xFF006060),
        CodeType = Color(0xFF604000),
        CodeComment = Color(0xFF008000),
        SearchHighlight = Color(0xFFFFFF00),
        SearchHighlightActive = Color(0xFFFF9900),

        FlagColors = listOf(
            Color(0xFF800000),
            Color(0xFF000080),
            Color(0xFF008000),
            Color(0xFFC00000),
            Color(0xFF800080),
            Color(0xFF808000),
            Color(0xFF006080),
            Color(0xFF604000),
        ),
    ),
    type = K98Typography,
)

/**
 * Sharp is a dark recolor of the K98 chrome and metrics. Palette values come
 * from the IDE's original flat dark theme, while bevels, hover, pressed,
 * selection, and pixel typography follow the K98 control language.
 */
internal val SharpTheme = StudioThemeSpec(
    id = "sharp",
    name = "Sharp",
    isDark = true,
    colors = StudioColors(
        Desktop = Color(0xFF0B0C0F),
        Window = Color(0xFF101216),
        Panel = Color(0xFF17191E),
        PanelRaised = Color(0xFF1F2329),
        EditorBackground = Color(0xFF14161A),
        InputBackground = Color(0xFF0E1013),
        WorkspaceBackground = Color(0xFF23262B),
        WorkspaceCheckerLight = Color(0xFF30343B),
        WorkspaceCheckerDark = Color(0xFF272A30),
        WorkspaceGrid = Color(0x44FFFFFF),
        WorkspaceGridStrong = Color(0x99FFFFFF),
        WorkspaceGuide = Color(0xFFFFD75E),
        Scrim = Color(0xAA000000),

        Border = Color(0xFF292D34),
        BorderStrong = Color(0xFF3A4049),
        BevelLight = Color(0xFF4A525E),
        BevelSoftLight = Color(0xFF2C323B),
        BevelShadow = Color(0xFF0B0C0F),
        BevelDark = Color(0xFF050608),
        Hover = Color(0x0DFFFFFF),
        Pressed = Color(0xFF303845),
        PressedStrong = Color(0xFF394455),
        PressedBorder = Color(0xFF5C687B),

        TitleBar = Color(0xFF1F2A3A),
        TitleBarInactive = Color(0xFF1A1D22),
        TitleBarText = Color(0xFFF0F2F5),
        TitleBarTextInactive = Color(0xFF7B828C),
        Text = Color(0xFFC4CAD2),
        TextMuted = Color(0xFF7B828C),
        TextFaint = Color(0xFF545A63),
        TextBright = Color(0xFFF0F2F5),
        OnSelection = Color(0xFFF0F2F5),

        Accent = Color(0xFFF2C14E),
        AccentText = Color(0xFF17130A),
        AccentSoft = Color(0x26F2C14E),
        Selection = Color(0xFF242B34),
        SelectionBorder = Color(0xFF3D4653),

        Success = Color(0xFF6FBF73),
        Warning = Color(0xFFE0B44C),
        Error = Color(0xFFE06C6C),
        Info = Color(0xFF6FAFD4),
        StatusBuilding = Color(0xFF205FAF),
        StatusRunning = Color(0xFF2ECC40),
        StatusCrashed = Color(0xFFFF3B30),
        CodeKeyword = Color(0xFFE0A458),
        CodeString = Color(0xFF8FBF7A),
        CodeNumber = Color(0xFF6FB3D9),
        CodeType = Color(0xFFD6C68A),
        CodeComment = Color(0xFF5D646E),
        SearchHighlight = Color(0x553D3720),
        SearchHighlightActive = Color(0xAA6B5A1C),

        FlagColors = listOf(
            Color(0xFFE06C6C),
            Color(0xFF6FAFD4),
            Color(0xFF8FBF7A),
            Color(0xFFF2C14E),
            Color(0xFFC99AE0),
            Color(0xFFD6C68A),
            Color(0xFF6FD4C8),
            Color(0xFFB58C6A),
        ),
    ),
    type = K98Typography,
)

internal object StudioThemes {
    val presets: List<StudioThemeSpec> = listOf(K98Theme, SharpTheme)
    val default: StudioThemeSpec = K98Theme

    fun byId(id: String?): StudioThemeSpec? = when (id) {
        // Legacy stored IDs from older install-folder theme files.
        "win98" -> K98Theme
        "graphite" -> SharpTheme
        else -> presets.firstOrNull { it.id == id }
    }

    fun resolve(id: String?): StudioThemeSpec = byId(id) ?: default
}

internal val LocalStudioTheme = staticCompositionLocalOf { K98Theme }

/**
 * Non-composable defaults for drawing helpers and standalone preview tools.
 * Production UI reads [studioTheme] so it can follow a supplied theme.
 */
internal object StudioTheme {
    val Window = K98Theme.colors.Window
    val Panel = K98Theme.colors.Panel
    val PanelRaised = K98Theme.colors.PanelRaised
    val EditorBackground = K98Theme.colors.EditorBackground
    val InputBackground = K98Theme.colors.InputBackground
    val Border = K98Theme.colors.Border
    val BorderStrong = K98Theme.colors.BorderStrong
    val BevelLight = K98Theme.colors.BevelLight
    val BevelDark = K98Theme.colors.BevelDark
    val Hover = K98Theme.colors.Hover
    val Pressed = K98Theme.colors.Pressed
    val PressedStrong = K98Theme.colors.PressedStrong
    val PressedBorder = K98Theme.colors.PressedBorder
    val Text = K98Theme.colors.Text
    val TextMuted = K98Theme.colors.TextMuted
    val TextFaint = K98Theme.colors.TextFaint
    val TextBright = K98Theme.colors.TextBright
    val Accent = K98Theme.colors.Accent
    val AccentText = K98Theme.colors.AccentText
    val AccentSoft = K98Theme.colors.AccentSoft
    val Selection = K98Theme.colors.Selection
    val SelectionBorder = K98Theme.colors.SelectionBorder
    val Success = K98Theme.colors.Success
    val Warning = K98Theme.colors.Warning
    val Error = K98Theme.colors.Error
    val Info = K98Theme.colors.Info
    val StatusBuilding = K98Theme.colors.StatusBuilding
    val StatusRunning = K98Theme.colors.StatusRunning
    val StatusCrashed = K98Theme.colors.StatusCrashed
    val CodeKeyword = K98Theme.colors.CodeKeyword
    val CodeString = K98Theme.colors.CodeString
    val CodeNumber = K98Theme.colors.CodeNumber
    val CodeType = K98Theme.colors.CodeType
    val CodeComment = K98Theme.colors.CodeComment
    val SearchHighlight = K98Theme.colors.SearchHighlight
    val SearchHighlightActive = K98Theme.colors.SearchHighlightActive
    val FlagColors = K98Theme.colors.FlagColors
}

/** The active theme. Only valid while composing a UI subtree. */
internal val studioTheme: StudioThemeSpec
    @Composable
    @ReadOnlyComposable
    get() = LocalStudioTheme.current

@Composable
internal fun StudioAppTheme(
    theme: StudioThemeSpec = K98Theme,
    content: @Composable () -> Unit,
) {
    val colors = theme.colors
    val colorScheme = if (theme.isDark) {
        darkColorScheme(
            primary = colors.Accent,
            onPrimary = colors.AccentText,
            background = colors.Window,
            onBackground = colors.Text,
            surface = colors.Panel,
            onSurface = colors.Text,
            error = colors.Error,
            outline = colors.Border,
        )
    } else {
        lightColorScheme(
            primary = colors.Accent,
            onPrimary = colors.AccentText,
            background = colors.Window,
            onBackground = colors.Text,
            surface = colors.Panel,
            onSurface = colors.Text,
            error = colors.Error,
            outline = colors.Border,
        )
    }
    CompositionLocalProvider(
        LocalStudioTheme provides theme,
        LocalTextStyle provides theme.type.body,
        LocalContentColor provides colors.Text,
        LocalTextSelectionColors provides TextSelectionColors(
            handleColor = colors.Selection,
            // Keep editor text readable while preserving the selection hue.
            backgroundColor = colors.Selection.copy(alpha = if (theme.isDark) 0.85f else 0.55f),
        ),
    ) {
        MaterialTheme(colorScheme = colorScheme) {
            content()
        }
    }
}

/** Shared measurements so panels line up across the application. */
internal object StudioMetric {
    val TitleBar = 34.dp
    val Toolbar = 42.dp
    val TabStrip = 34.dp
    val StatusBar = 24.dp
    val SectionHeader = 26.dp
    val Row = 24.dp
    val Control = 30.dp
    val ControlSmall = 26.dp
}
