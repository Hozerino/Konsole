package ide.compose.ui.tilemap

import ide.compose.application.model.*
import ide.compose.ui.components.*
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color

internal fun flagUsageLabel(usage: Int): String = if (usage == 1) "1 tile" else "$usage tiles"

/** Stable color used to mark a flag in the tile corners and inspector. */
internal fun flagColor(name: String, palette: List<Color> = StudioTheme.FlagColors): Color {
    require(palette.isNotEmpty()) { "Flag palette cannot be empty" }
    return palette[(name.hashCode() and Int.MAX_VALUE) % palette.size]
}
