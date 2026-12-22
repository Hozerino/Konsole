package ide.compose.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font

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
