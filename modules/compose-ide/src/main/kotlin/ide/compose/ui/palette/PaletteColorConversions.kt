package ide.compose.ui.palette

import ide.compose.ui.components.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import konsole.PaletteFormat
import java.awt.Color as AwtColor
import javax.swing.JColorChooser

/** Converts an RGBA8888 palette value into a Compose color. */
internal fun rgbaToComposeColor(value: Int): Color = Color(
    red = (value ushr 24 and 0xff) / 255f,
    green = (value ushr 16 and 0xff) / 255f,
    blue = (value ushr 8 and 0xff) / 255f,
    alpha = (value and 0xff) / 255f,
)

/** Converts a Compose color back into an RGBA8888 palette value. */
internal fun composeColorToRgba(color: Color): Int {
    val argb = color.toArgb()
    return ((argb ushr 16 and 0xff) shl 24) or
        ((argb ushr 8 and 0xff) shl 16) or
        ((argb and 0xff) shl 8) or
        (argb ushr 24 and 0xff)
}

/**
 * Validates a palette name while the user types. Returns `null` when the name
 * can be applied, or a short message explaining what to fix.
 */
internal fun paletteAliasIssue(
    alias: String,
    takenAliases: Set<String>,
    allowEmpty: Boolean,
): String? {
    val trimmed = alias.trim()
    if (trimmed.isEmpty()) {
        return if (allowEmpty) null else "Enter a name for this color."
    }
    PaletteFormat.aliasError(trimmed)?.let { return it }
    if (trimmed in takenAliases) {
        return "Another color already uses the name '$trimmed'."
    }
    return null
}

internal fun pickRgbaColor(initial: Int): Int? {
    val alpha = if (initial and 0xff == 0) 0xff else initial and 0xff
    val current = AwtColor(
        initial ushr 24 and 0xff,
        initial ushr 16 and 0xff,
        initial ushr 8 and 0xff,
        alpha,
    )
    val chosen = JColorChooser.showDialog(null, "Choose Palette Color", current) ?: return null
    return (chosen.red shl 24) or (chosen.green shl 16) or (chosen.blue shl 8) or alpha
}

internal const val OPAQUE_WHITE = 0xFFFFFFFF.toInt()
