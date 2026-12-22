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
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp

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
