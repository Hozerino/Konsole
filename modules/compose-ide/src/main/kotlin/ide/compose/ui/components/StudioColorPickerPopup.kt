package ide.compose.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlin.math.max
import kotlin.math.min

@Composable
internal fun StudioColorPickerPopup(
    title: String,
    initial: Color,
    anchorBounds: IntRect,
    onColorChange: (Color) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = studioTheme.colors
    val original = remember { initial }
    val initialHsv = remember { original.toStudioHsv() }
    var hue by remember { mutableStateOf(initialHsv.hue) }
    var saturation by remember { mutableStateOf(initialHsv.saturation) }
    var value by remember { mutableStateOf(initialHsv.value) }
    var alpha by remember { mutableStateOf(original.alpha) }
    var hexText by remember { mutableStateOf(original.toStudioHex()) }
    val currentColor = studioHsvColor(hue, saturation, value, alpha)
    val latestOnColorChange by rememberUpdatedState(onColorChange)

    LaunchedEffect(initial) {
        if (initial.toArgb() != currentColor.toArgb()) {
            val hsv = initial.toStudioHsv()
            hue = hsv.hue
            saturation = hsv.saturation
            value = hsv.value
            alpha = initial.alpha
            hexText = initial.toStudioHex()
        }
    }
    LaunchedEffect(currentColor) {
        if (parseStudioHex(hexText)?.toArgb() != currentColor.toArgb()) {
            hexText = currentColor.toStudioHex()
        }
    }

    val updateSaturationValue: (Float, Float) -> Unit = { nextSaturation, nextValue ->
        saturation = nextSaturation
        value = nextValue
        latestOnColorChange(studioHsvColor(hue, nextSaturation, nextValue, alpha))
    }
    val updateHue: (Float) -> Unit = { nextHue ->
        hue = nextHue
        latestOnColorChange(studioHsvColor(nextHue, saturation, value, alpha))
    }
    val updateAlpha: (Float) -> Unit = { nextAlpha ->
        alpha = nextAlpha
        latestOnColorChange(studioHsvColor(hue, saturation, value, nextAlpha))
    }
    val revert: () -> Unit = {
        val hsv = original.toStudioHsv()
        hue = hsv.hue
        saturation = hsv.saturation
        value = hsv.value
        alpha = original.alpha
        hexText = original.toStudioHex()
        latestOnColorChange(original)
    }

    val positionProvider = remember(anchorBounds) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                val gap = 6
                val x = anchorBounds.left.coerceIn(
                    0,
                    max(0, windowSize.width - popupContentSize.width),
                )
                val spaceBelow = windowSize.height - anchorBounds.bottom - gap
                val y = if (spaceBelow >= popupContentSize.height) {
                    anchorBounds.bottom + gap
                } else {
                    max(0, anchorBounds.top - popupContentSize.height - gap)
                }
                return IntOffset(x, y)
            }
        }
    }

    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Column(
            Modifier.width(260.dp)
                .studioRaisedBevel(colors.Panel, colors, outline = colors.BorderStrong)
                .padding(3.dp),
        ) {
            Row(
                Modifier.fillMaxWidth()
                    .height(22.dp)
                    .background(colors.TitleBar)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title,
                    Modifier.weight(1f),
                    color = colors.TitleBarText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(
                Modifier.fillMaxWidth().padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    "Saturation / value",
                    color = colors.TextMuted,
                    fontSize = 9.sp,
                )
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                        .border(1.dp, colors.BorderStrong)
                        .colorPickerDrag { nx, ny ->
                            updateSaturationValue(nx, 1f - ny)
                        },
                ) {
                    val fullHue = studioHsvColor(hue, 1f, 1f, 1f)
                    drawRect(brush = Brush.horizontalGradient(listOf(Color.White, fullHue)))
                    drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                    val markerX = saturation * size.width
                    val markerY = (1f - value) * size.height
                    val radius = 6.dp.toPx()
                    drawCircle(
                        color = Color.Black,
                        radius = radius,
                        center = Offset(markerX, markerY),
                        style = Stroke(width = 3.dp.toPx()),
                    )
                    drawCircle(
                        color = Color.White,
                        radius = radius,
                        center = Offset(markerX, markerY),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        "Hue",
                        Modifier.width(32.dp),
                        color = colors.TextMuted,
                        fontSize = 9.sp,
                    )
                    Canvas(
                        Modifier
                            .weight(1f)
                            .height(14.dp)
                            .border(1.dp, colors.BorderStrong)
                            .colorPickerDrag { nx, _ ->
                                updateHue(nx * 360f)
                            },
                    ) {
                        drawRect(
                            brush = Brush.horizontalGradient(
                                listOf(
                                    Color(0xFFFF0000),
                                    Color(0xFFFFFF00),
                                    Color(0xFF00FF00),
                                    Color(0xFF00FFFF),
                                    Color(0xFF0000FF),
                                    Color(0xFFFF00FF),
                                    Color(0xFFFF0000),
                                ),
                            ),
                        )
                        val markerX = (hue / 360f).coerceIn(0f, 1f) * size.width
                        drawLine(
                            Color.Black,
                            Offset(markerX, 0f),
                            Offset(markerX, size.height),
                            strokeWidth = 3.dp.toPx(),
                        )
                        drawLine(
                            Color.White,
                            Offset(markerX, 0f),
                            Offset(markerX, size.height),
                            strokeWidth = 1.5.dp.toPx(),
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        "Alpha",
                        Modifier.width(32.dp),
                        color = colors.TextMuted,
                        fontSize = 9.sp,
                    )
                    Canvas(
                        Modifier
                            .weight(1f)
                            .height(14.dp)
                            .border(1.dp, colors.BorderStrong)
                            .colorPickerDrag { nx, _ ->
                                updateAlpha(nx)
                            },
                    ) {
                        val cell = 5.dp.toPx()
                        var top = 0f
                        var row = 0
                        while (top < size.height) {
                            var left = 0f
                            var column = 0
                            while (left < size.width) {
                                drawRect(
                                    color = if ((row + column) % 2 == 0) {
                                        Color(0xFFC0C0C0)
                                    } else {
                                        Color(0xFF808080)
                                    },
                                    topLeft = Offset(left, top),
                                    size = Size(
                                        min(cell, size.width - left),
                                        min(cell, size.height - top),
                                    ),
                                )
                                left += cell
                                column++
                            }
                            top += cell
                            row++
                        }
                        val opaque = studioHsvColor(hue, saturation, value, 1f)
                        drawRect(
                            brush = Brush.horizontalGradient(
                                listOf(opaque.copy(alpha = 0f), opaque),
                            ),
                        )
                        val markerX = alpha.coerceIn(0f, 1f) * size.width
                        drawLine(
                            Color.Black,
                            Offset(markerX, 0f),
                            Offset(markerX, size.height),
                            strokeWidth = 3.dp.toPx(),
                        )
                        drawLine(
                            Color.White,
                            Offset(markerX, 0f),
                            Offset(markerX, size.height),
                            strokeWidth = 1.5.dp.toPx(),
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier.size(26.dp)
                            .background(currentColor)
                            .border(1.dp, colors.BorderStrong),
                    )
                    StudioTextField(
                        value = hexText,
                        onValueChange = { input ->
                            hexText = input
                            parseStudioHex(input)?.let { parsed ->
                                val hsv = parsed.toStudioHsv()
                                if (hsv.saturation > 0f) hue = hsv.hue
                                saturation = hsv.saturation
                                value = hsv.value
                                alpha = parsed.alpha
                                latestOnColorChange(parsed)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        monospace = true,
                        minHeight = 24.dp,
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        "HEX: RGB or ARGB",
                        Modifier.weight(1f),
                        color = colors.TextFaint,
                        fontSize = 8.sp,
                    )
                    StudioButton(
                        "Revert",
                        onClick = revert,
                        compact = true,
                        variant = StudioButtonVariant.Ghost,
                    )
                    StudioButton(
                        "Done",
                        onClick = onDismiss,
                        compact = true,
                        variant = StudioButtonVariant.Primary,
                    )
                }
            }
        }
    }
}

internal fun Modifier.colorPickerDrag(onPosition: (Float, Float) -> Unit): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            var event = awaitPointerEvent()
            if (event.type != PointerEventType.Press) return@awaitEachGesture
            var change = event.changes.firstOrNull() ?: return@awaitEachGesture
            val width = size.width.toFloat().coerceAtLeast(1f)
            val height = size.height.toFloat().coerceAtLeast(1f)
            onPosition(
                (change.position.x / width).coerceIn(0f, 1f),
                (change.position.y / height).coerceIn(0f, 1f),
            )
            while (true) {
                change.consume()
                if (!change.pressed) break
                event = awaitPointerEvent()
                change = event.changes.firstOrNull() ?: break
                onPosition(
                    (change.position.x / width).coerceIn(0f, 1f),
                    (change.position.y / height).coerceIn(0f, 1f),
                )
            }
        }
    }
