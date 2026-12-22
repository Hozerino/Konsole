package ide.compose.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.unit.dp
import java.awt.Cursor
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

internal data class StudioHsvColor(
    val hue: Float,
    val saturation: Float,
    val value: Float,
)

internal fun Color.toStudioHsv(): StudioHsvColor {
    val argb = toArgb()
    val r = ((argb ushr 16) and 0xFF) / 255f
    val g = ((argb ushr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val maximum = max(r, max(g, b))
    val minimum = min(r, min(g, b))
    val delta = maximum - minimum
    val hue = when {
        delta == 0f -> 0f
        maximum == r -> 60f * (((g - b) / delta) % 6f)
        maximum == g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }.let { if (it < 0f) it + 360f else it }
    val saturation = if (maximum == 0f) 0f else delta / maximum
    return StudioHsvColor(
        hue = hue.coerceIn(0f, 360f),
        saturation = saturation.coerceIn(0f, 1f),
        value = maximum.coerceIn(0f, 1f),
    )
}

internal fun studioHsvColor(
    hue: Float,
    saturation: Float,
    value: Float,
    alpha: Float = 1f,
): Color {
    val normalizedHue = ((hue % 360f) + 360f) % 360f
    val s = saturation.coerceIn(0f, 1f)
    val v = value.coerceIn(0f, 1f)
    val a = alpha.coerceIn(0f, 1f)
    val chroma = v * s
    val x = chroma * (1f - abs((normalizedHue / 60f) % 2f - 1f))
    val m = v - chroma
    val (r, g, b) = when {
        normalizedHue < 60f -> Triple(chroma, x, 0f)
        normalizedHue < 120f -> Triple(x, chroma, 0f)
        normalizedHue < 180f -> Triple(0f, chroma, x)
        normalizedHue < 240f -> Triple(0f, x, chroma)
        normalizedHue < 300f -> Triple(x, 0f, chroma)
        else -> Triple(chroma, 0f, x)
    }
    fun channel(component: Float): Int = ((component + m) * 255f).roundToInt().coerceIn(0, 255)
    val alphaByte = (a * 255f).roundToInt().coerceIn(0, 255)
    val argb = (alphaByte shl 24) or (channel(r) shl 16) or (channel(g) shl 8) or channel(b)
    return Color(argb)
}

/**
 * The color preview square itself acts as the picker button. Hovering or
 * opening the picker adds an accent ring and a small pencil cue.
 */
@Composable
internal fun StudioColorSwatchButton(
    color: Color,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = studioTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val highlighted = hovered || active
    Box(
        modifier
            .size(24.dp)
            .pointerHoverIcon(PointerIcon(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)))
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .background(if (highlighted) colors.Accent else colors.BorderStrong)
            .padding(if (highlighted) 2.dp else 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.fillMaxSize().background(color),
            contentAlignment = Alignment.Center,
        ) {
            if (highlighted) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)))
                StudioGlyph(StudioGlyphKind.Pencil, Color.White, Modifier.size(11.dp))
            }
        }
    }
}
