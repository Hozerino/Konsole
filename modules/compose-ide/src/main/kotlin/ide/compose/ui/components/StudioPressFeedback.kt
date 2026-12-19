package ide.compose.ui.components

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared pressed-state level for interactive controls.
 *
 * K98 buttons answer immediately: pressing snaps to 1 while the pointer is
 * held, and releasing snaps back to 0 with no lingering animation.
 */
@Composable
internal fun rememberStudioPressLevel(
    interaction: InteractionSource,
    enabled: Boolean = true,
): Float {
    val pressed by interaction.collectIsPressedAsState()
    val level = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(pressed, enabled) {
        level.snapTo(if (pressed && enabled) 1f else 0f)
    }
    return if (enabled) level.value else 0f
}

/** Blends a resting color toward a pressed color without changing layout. */
internal fun pressColor(base: Color, pressed: Color, level: Float): Color =
    if (level <= 0.001f) base else lerp(base, pressed, level.coerceIn(0f, 1f))

/** Left-edge accent bar that appears while a row is held. */
@Composable
internal fun Modifier.studioPressLeftBar(
    level: Float,
    color: Color = studioTheme.colors.Accent,
    width: Dp = 3.dp,
): Modifier {
    if (level <= 0.001f) return this
    return drawWithContent {
        drawContent()
        val amount = level.coerceIn(0f, 1f)
        drawRect(
            color = color.copy(alpha = amount),
            size = Size(width.toPx(), size.height),
        )
    }
}

/**
 * Crisp pressed inset used by compact list rows that do not build a full
 * bevel: a one-pixel dark edge on the top/left and a light edge on the
 * bottom/right. Draws inside the existing bounds so nothing shifts.
 */
@Composable
internal fun Modifier.studioPressedInset(
    level: Float,
    shadowColor: Color = studioTheme.colors.BorderStrong,
    highlightColor: Color = studioTheme.colors.BevelLight,
): Modifier {
    if (level <= 0.001f) return this
    return drawWithContent {
        drawContent()
        val amount = level.coerceIn(0f, 1f)
        val t = 1.dp.toPx().coerceAtLeast(1f)
        val w = size.width
        val h = size.height
        if (w < t * 2f || h < t * 2f) return@drawWithContent
        drawRect(shadowColor.copy(alpha = 0.65f * amount), Offset.Zero, Size(w, t))
        drawRect(shadowColor.copy(alpha = 0.65f * amount), Offset.Zero, Size(t, h))
        drawRect(
            highlightColor.copy(alpha = 0.75f * amount),
            Offset(0f, h - t),
            Size(w, t),
        )
        drawRect(
            highlightColor.copy(alpha = 0.75f * amount),
            Offset(w - t, 0f),
            Size(t, h),
        )
    }
}
