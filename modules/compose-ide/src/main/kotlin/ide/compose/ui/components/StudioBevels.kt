package ide.compose.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/**
 * Classic two-pixel raised control frame: white/black outside, soft
 * highlight/shadow inside. Drawn inside the layout bounds so controls keep
 * their existing measurements.
 */
internal fun Modifier.studioRaisedBevel(
    background: Color,
    colors: StudioColors,
    enabled: Boolean = true,
    outline: Color? = null,
): Modifier = drawBehind {
    drawRect(background)
    val t = bevelUnit()
    val inset = if (outline != null) {
        drawOutlineRing(outline, t)
        t
    } else {
        0f
    }
    if (enabled) {
        drawBevelRing(inset, t, colors.BevelLight, colors.BevelDark)
        drawBevelRing(inset + t, t, colors.BevelSoftLight, colors.BevelShadow)
    } else {
        drawBevelRing(inset, t, colors.BevelLight, colors.BevelShadow)
    }
}

/**
 * Recessed field/canvas frame. Used for text fields, lists, checked boxes and
 * other sunken panels. [accent] replaces the outer edge for error/focus cues.
 */
internal fun Modifier.studioSunkenBevel(
    background: Color,
    colors: StudioColors,
    accent: Color? = null,
): Modifier = drawBehind {
    drawRect(background)
    val t = bevelUnit()
    if (accent != null) {
        drawBevelRing(0f, t, accent, accent)
    } else {
        drawBevelRing(0f, t, colors.BevelShadow, colors.BevelLight)
    }
    drawBevelRing(t, t, colors.BevelDark, colors.BevelSoftLight)
}

/** Thin etched frame used around grouped sections and tab well borders. */
internal fun Modifier.studioEtchedBorder(
    colors: StudioColors,
    background: Color? = null,
    raised: Boolean = false,
): Modifier = drawBehind {
    if (background != null) drawRect(background)
    val t = bevelUnit()
    if (raised) {
        drawBevelRing(0f, t, colors.BevelLight, colors.BevelShadow)
        drawBevelRing(t, t, colors.BevelShadow, colors.BevelLight)
    } else {
        drawBevelRing(0f, t, colors.BevelShadow, colors.BevelLight)
        drawBevelRing(t, t, colors.BevelLight, colors.BevelShadow)
    }
}

/** One-pixel sunken frame for status-bar wells and compact list frames. */
internal fun Modifier.studioThinSunken(
    colors: StudioColors,
    background: Color = colors.Panel,
): Modifier = drawBehind {
    drawRect(background)
    drawBevelRing(0f, bevelUnit(), colors.BevelShadow, colors.BevelLight)
}

/** One-pixel raised frame for separators, splitters, and small handles. */
internal fun Modifier.studioThinRaised(
    colors: StudioColors,
    background: Color = colors.Panel,
): Modifier = drawBehind {
    drawRect(background)
    drawBevelRing(0f, bevelUnit(), colors.BevelLight, colors.BevelShadow)
}

/** Horizontal etched groove: dark upper line, light lower line. */
internal fun Modifier.studioHorizontalGroove(
    colors: StudioColors,
    dark: Color = colors.BevelShadow,
    light: Color = colors.BevelLight,
): Modifier = drawBehind {
    val t = bevelUnit()
    drawRect(dark, Offset.Zero, Size(size.width, t))
    drawRect(light, Offset(0f, size.height - t), Size(size.width, t))
}

/** Vertical etched groove: dark left line, light right line. */
internal fun Modifier.studioVerticalGroove(
    colors: StudioColors,
    dark: Color = colors.BevelShadow,
    light: Color = colors.BevelLight,
): Modifier = drawBehind {
    val t = bevelUnit()
    drawRect(dark, Offset.Zero, Size(t, size.height))
    drawRect(light, Offset(size.width - t, 0f), Size(t, size.height))
}

/** Horizontal groove used by K98 toolbars and status bars. */
internal fun DrawScope.drawStudioGroove(colors: StudioColors, top: Boolean = true) {
    val t = bevelUnit()
    if (top) {
        drawRect(colors.BevelShadow, Offset(0f, 0f), Size(size.width, t))
        drawRect(colors.BevelLight, Offset(0f, t), Size(size.width, t))
    } else {
        drawRect(colors.BevelLight, Offset(0f, size.height - t * 2f), Size(size.width, t))
        drawRect(colors.BevelShadow, Offset(0f, size.height - t), Size(size.width, t))
    }
}

private fun DrawScope.bevelUnit(): Float = 1.dp.toPx().coerceAtLeast(1f)

private fun DrawScope.drawBevelRing(
    offset: Float,
    thickness: Float,
    topLeft: Color,
    bottomRight: Color,
) {
    val width = size.width - offset * 2f
    val height = size.height - offset * 2f
    if (width <= 0f || height <= 0f) return
    val t = thickness.coerceAtMost(minOf(width, height) / 2f)
    if (t <= 0f) return

    drawRect(topLeft, Offset(offset, offset), Size(width, t))
    drawRect(topLeft, Offset(offset, offset), Size(t, height))
    drawRect(bottomRight, Offset(offset, offset + height - t), Size(width, t))
    drawRect(bottomRight, Offset(offset + width - t, offset), Size(t, height))
}

private fun DrawScope.drawOutlineRing(color: Color, thickness: Float) {
    val half = thickness / 2f
    if (size.width <= thickness || size.height <= thickness) return
    drawRect(
        color = color,
        topLeft = Offset(half, half),
        size = Size(size.width - thickness, size.height - thickness),
        style = Stroke(width = thickness),
    )
}
