package ide.compose.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

internal enum class StudioGlyphKind {
    Play,
    Stop,
    Release,
    Save,
    Folder,
    Plus,
    Search,
    Close,
    ChevronRight,
    ChevronDown,
    Check,
    Copy,
    Trash,
    Pencil,
    Help,
    Screen,
    FlipHorizontal,
    FlipVertical,
    Gear,
}

@Composable
internal fun StudioGlyph(
    kind: StudioGlyphKind,
    color: Color,
    modifier: Modifier = Modifier.size(12.dp),
    strokeWidth: Dp = 1.4.dp,
) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = strokeWidth.toPx()
        val line = Stroke(width = stroke, cap = StrokeCap.Round)
        when (kind) {
            StudioGlyphKind.Play -> {
                val path = Path().apply {
                    moveTo(w * 0.26f, h * 0.16f)
                    lineTo(w * 0.84f, h * 0.5f)
                    lineTo(w * 0.26f, h * 0.84f)
                    close()
                }
                drawPath(path, color)
            }
            StudioGlyphKind.Stop -> drawRect(
                color,
                topLeft = Offset(w * 0.27f, h * 0.27f),
                size = Size(w * 0.46f, h * 0.46f),
            )
            StudioGlyphKind.Release -> {
                drawRect(
                    color,
                    topLeft = Offset(w * 0.2f, h * 0.44f),
                    size = Size(w * 0.6f, h * 0.4f),
                    style = line,
                )
                drawLine(
                    color,
                    Offset(w * 0.5f, h * 0.66f),
                    Offset(w * 0.5f, h * 0.16f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color,
                    Offset(w * 0.32f, h * 0.33f),
                    Offset(w * 0.5f, h * 0.16f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color,
                    Offset(w * 0.68f, h * 0.33f),
                    Offset(w * 0.5f, h * 0.16f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
            StudioGlyphKind.Save -> {
                drawLine(
                    color,
                    Offset(w * 0.5f, h * 0.16f),
                    Offset(w * 0.5f, h * 0.62f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color,
                    Offset(w * 0.3f, h * 0.44f),
                    Offset(w * 0.5f, h * 0.64f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color,
                    Offset(w * 0.7f, h * 0.44f),
                    Offset(w * 0.5f, h * 0.64f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color,
                    Offset(w * 0.22f, h * 0.84f),
                    Offset(w * 0.78f, h * 0.84f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
            StudioGlyphKind.Folder -> {
                val path = Path().apply {
                    moveTo(w * 0.1f, h * 0.3f)
                    lineTo(w * 0.4f, h * 0.3f)
                    lineTo(w * 0.48f, h * 0.4f)
                    lineTo(w * 0.9f, h * 0.4f)
                    lineTo(w * 0.9f, h * 0.8f)
                    lineTo(w * 0.1f, h * 0.8f)
                    close()
                }
                drawPath(path, color, style = line)
            }
            StudioGlyphKind.Plus -> {
                drawLine(
                    color,
                    Offset(w * 0.5f, h * 0.2f),
                    Offset(w * 0.5f, h * 0.8f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color,
                    Offset(w * 0.2f, h * 0.5f),
                    Offset(w * 0.8f, h * 0.5f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
            StudioGlyphKind.Search -> {
                drawCircle(
                    color,
                    radius = w * 0.28f,
                    center = Offset(w * 0.44f, h * 0.44f),
                    style = line,
                )
                drawLine(
                    color,
                    Offset(w * 0.64f, h * 0.64f),
                    Offset(w * 0.84f, h * 0.84f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
            StudioGlyphKind.Close -> {
                drawLine(
                    color,
                    Offset(w * 0.25f, h * 0.25f),
                    Offset(w * 0.75f, h * 0.75f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color,
                    Offset(w * 0.75f, h * 0.25f),
                    Offset(w * 0.25f, h * 0.75f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
            StudioGlyphKind.ChevronRight -> {
                drawLine(
                    color,
                    Offset(w * 0.36f, h * 0.24f),
                    Offset(w * 0.64f, h * 0.5f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color,
                    Offset(w * 0.64f, h * 0.5f),
                    Offset(w * 0.36f, h * 0.76f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
            StudioGlyphKind.ChevronDown -> {
                drawLine(
                    color,
                    Offset(w * 0.24f, h * 0.36f),
                    Offset(w * 0.5f, h * 0.64f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color,
                    Offset(w * 0.76f, h * 0.36f),
                    Offset(w * 0.5f, h * 0.64f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
            StudioGlyphKind.Check -> {
                drawLine(
                    color,
                    Offset(w * 0.18f, h * 0.54f),
                    Offset(w * 0.42f, h * 0.78f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color,
                    Offset(w * 0.42f, h * 0.78f),
                    Offset(w * 0.84f, h * 0.24f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
            StudioGlyphKind.Copy -> {
                drawRect(
                    color,
                    topLeft = Offset(w * 0.16f, h * 0.16f),
                    size = Size(w * 0.52f, h * 0.52f),
                    style = line,
                )
                drawRect(
                    color,
                    topLeft = Offset(w * 0.32f, h * 0.32f),
                    size = Size(w * 0.52f, h * 0.52f),
                    style = line,
                )
            }
            StudioGlyphKind.Trash -> {
                drawLine(
                    color,
                    Offset(w * 0.18f, h * 0.26f),
                    Offset(w * 0.82f, h * 0.26f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color,
                    Offset(w * 0.4f, h * 0.26f),
                    Offset(w * 0.4f, h * 0.16f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color,
                    Offset(w * 0.6f, h * 0.26f),
                    Offset(w * 0.6f, h * 0.16f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawRect(
                    color,
                    topLeft = Offset(w * 0.28f, h * 0.34f),
                    size = Size(w * 0.44f, h * 0.5f),
                    style = line,
                )
            }
            StudioGlyphKind.Pencil -> {
                drawLine(
                    color,
                    Offset(w * 0.24f, h * 0.76f),
                    Offset(w * 0.76f, h * 0.24f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color,
                    Offset(w * 0.2f, h * 0.82f),
                    Offset(w * 0.32f, h * 0.72f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
            StudioGlyphKind.Help -> {
                drawCircle(
                    color,
                    radius = w * 0.31f,
                    center = Offset(w * 0.5f, h * 0.5f),
                    style = line,
                )
                drawLine(
                    color,
                    Offset(w * 0.5f, h * 0.38f),
                    Offset(w * 0.5f, h * 0.52f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawCircle(color, radius = stroke * 0.7f, center = Offset(w * 0.5f, h * 0.68f))
            }
            StudioGlyphKind.Screen -> {
                drawRect(
                    color,
                    topLeft = Offset(w * 0.14f, h * 0.2f),
                    size = Size(w * 0.72f, h * 0.48f),
                    style = line,
                )
                drawLine(
                    color,
                    Offset(w * 0.5f, h * 0.68f),
                    Offset(w * 0.5f, h * 0.82f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color,
                    Offset(w * 0.32f, h * 0.84f),
                    Offset(w * 0.68f, h * 0.84f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
            StudioGlyphKind.FlipHorizontal -> {
                val axis = color.copy(alpha = 0.7f)
                val axisStroke = stroke * 0.8f
                for (segment in 0 until 3) {
                    val top = h * (0.14f + segment * 0.29f)
                    drawLine(
                        axis,
                        Offset(w * 0.5f, top),
                        Offset(w * 0.5f, top + h * 0.14f),
                        strokeWidth = axisStroke,
                        cap = StrokeCap.Round,
                    )
                }
                fillTriangle(
                    color,
                    Offset(w * 0.12f, h * 0.22f),
                    Offset(w * 0.12f, h * 0.78f),
                    Offset(w * 0.38f, h * 0.5f),
                )
                fillTriangle(
                    color,
                    Offset(w * 0.88f, h * 0.22f),
                    Offset(w * 0.88f, h * 0.78f),
                    Offset(w * 0.62f, h * 0.5f),
                )
            }
            StudioGlyphKind.FlipVertical -> {
                val axis = color.copy(alpha = 0.7f)
                val axisStroke = stroke * 0.8f
                for (segment in 0 until 3) {
                    val left = w * (0.14f + segment * 0.29f)
                    drawLine(
                        axis,
                        Offset(left, h * 0.5f),
                        Offset(left + w * 0.14f, h * 0.5f),
                        strokeWidth = axisStroke,
                        cap = StrokeCap.Round,
                    )
                }
                fillTriangle(
                    color,
                    Offset(w * 0.22f, h * 0.12f),
                    Offset(w * 0.78f, h * 0.12f),
                    Offset(w * 0.5f, h * 0.38f),
                )
                fillTriangle(
                    color,
                    Offset(w * 0.22f, h * 0.88f),
                    Offset(w * 0.78f, h * 0.88f),
                    Offset(w * 0.5f, h * 0.62f),
                )
            }
            StudioGlyphKind.Gear -> {
                val center = Offset(w * 0.5f, h * 0.5f)
                val outer = min(w, h) * 0.46f
                val root = outer * 0.68f
                val hole = outer * 0.28f
                val teeth = 8
                val step = (2.0 * PI / teeth).toFloat()
                val toothHalf = step * 0.17f
                val gear = Path().apply {
                    fillType = PathFillType.EvenOdd
                    for (i in 0 until teeth) {
                        val angle = i * step - (PI / 2.0).toFloat()
                        val points = listOf(
                            angle - step * 0.5f to root,
                            angle - toothHalf to outer,
                            angle + toothHalf to outer,
                            angle + step * 0.5f to root,
                        )
                        points.forEachIndexed { index, (a, radius) ->
                            val point = Offset(
                                center.x + cos(a) * radius,
                                center.y + sin(a) * radius,
                            )
                            if (i == 0 && index == 0) moveTo(point.x, point.y)
                            else lineTo(point.x, point.y)
                        }
                    }
                    close()
                    addOval(Rect(center.x - hole, center.y - hole, center.x + hole, center.y + hole))
                }
                drawPath(gear, color)
            }
        }
    }
}

private fun DrawScope.fillTriangle(
    color: Color,
    first: Offset,
    second: Offset,
    third: Offset,
) {
    val path = Path().apply {
        moveTo(first.x, first.y)
        lineTo(second.x, second.y)
        lineTo(third.x, third.y)
        close()
    }
    drawPath(path, color)
}
