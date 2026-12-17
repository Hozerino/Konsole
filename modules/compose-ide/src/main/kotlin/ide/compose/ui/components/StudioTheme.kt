package ide.compose.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The IDE's visual language: flat graphite surfaces, one-pixel rules, and a
 * single warm accent. Geometry stays square and typography stays small, so the
 * interface reads like a tool rather than a marketing page.
 */
internal object StudioTheme {
    // Chrome and surfaces.
    val Window = Color(0xFF101216)
    val Panel = Color(0xFF17191E)
    val PanelRaised = Color(0xFF1F2329)
    val EditorBackground = Color(0xFF14161A)
    val InputBackground = Color(0xFF0E1013)
    val Border = Color(0xFF292D34)
    val BorderStrong = Color(0xFF3A4049)
    val Hover = Color(0x0DFFFFFF)
    val Pressed = Color(0xFF303845)
    val PressedStrong = Color(0xFF394455)
    val PressedBorder = Color(0xFF5C687B)

    // Text.
    val Text = Color(0xFFC4CAD2)
    val TextMuted = Color(0xFF7B828C)
    val TextFaint = Color(0xFF545A63)
    val TextBright = Color(0xFFF0F2F5)

    // One accent, used with intent.
    val Accent = Color(0xFFF2C14E)
    val AccentText = Color(0xFF17130A)
    val AccentSoft = Color(0x26F2C14E)
    val Selection = Color(0xFF242B34)
    val SelectionBorder = Color(0xFF3D4653)

    val Success = Color(0xFF6FBF73)
    val Warning = Color(0xFFE0B44C)
    val Error = Color(0xFFE06C6C)
    val Info = Color(0xFF6FAFD4)

    // Toolbar status lights: a deep solid blue while building, a vivid green
    // while the game runs, and an unmistakable red when it ends in a crash.
    val StatusBuilding = Color(0xFF205FAF)
    val StatusRunning = Color(0xFF2ECC40)
    val StatusCrashed = Color(0xFFFF3B30)

    // Syntax colors, deliberately low-chroma.
    val CodeKeyword = Color(0xFFE0A458)
    val CodeString = Color(0xFF8FBF7A)
    val CodeNumber = Color(0xFF6FB3D9)
    val CodeType = Color(0xFFD6C68A)
    val CodeComment = Color(0xFF5D646E)

    val SearchHighlight = Color(0x553D3720)
    val SearchHighlightActive = Color(0xAA6B5A1C)
}

/** Shared measurements so panels line up across the application. */
internal object StudioMetric {
    val TitleBar = 34.dp
    val Toolbar = 40.dp
    val TabStrip = 32.dp
    val StatusBar = 22.dp
    val SectionHeader = 28.dp
    val Row = 22.dp
    val Control = 28.dp
    val ControlSmall = 24.dp
}
