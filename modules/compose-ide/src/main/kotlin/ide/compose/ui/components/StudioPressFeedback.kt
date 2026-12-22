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


internal fun pressColor(base: Color, pressed: Color, level: Float): Color =
    if (level <= 0.001f) base else lerp(base, pressed, level.coerceIn(0f, 1f))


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
