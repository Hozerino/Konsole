package ide.compose.ui.code

import ide.compose.application.model.*
import ide.compose.ui.code.intellisense.*
import ide.compose.ui.components.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

internal fun KotlinCompletion.compactDetail(): String {
    if (signature.isBlank() || signature == label) return ""
    return when (kind) {
        CompletionKind.FUNCTION -> {
            val parameters = signature.substringAfter('(', "")
                .substringBeforeLast(')', "")
            if (parameters.isBlank()) "()" else "($parameters)"
        }
        CompletionKind.PROPERTY, CompletionKind.VARIABLE,
        CompletionKind.PARAMETER, CompletionKind.CONSTANT ->
            signature.substringAfterLast(": ", "").ifBlank { signature }
        CompletionKind.TYPE -> signature
        else -> ""
    }
}

@Composable
internal fun CompletionOriginIcon(origin: CompletionOrigin, onSelection: Boolean = false) {
    val colors = studioTheme.colors
    val apiColor = if (onSelection) colors.OnSelection else colors.Accent
    val fileColor = if (onSelection) colors.OnSelection else colors.CodeNumber
    Canvas(Modifier.size(12.dp)) {
        val stroke = 1.dp.toPx()
        when (origin) {
            CompletionOrigin.API -> {
                drawCircle(
                    color = apiColor,
                    radius = size.minDimension / 2f - stroke / 2f,
                    style = Stroke(width = stroke),
                )
                drawCircle(
                    color = apiColor,
                    radius = size.minDimension / 6f,
                )
            }
            CompletionOrigin.FILE -> {
                val left = size.width * 0.22f
                val top = size.height * 0.08f
                val right = size.width * 0.78f
                val bottom = size.height * 0.92f
                drawRoundRect(
                    color = fileColor,
                    topLeft = Offset(left, top),
                    size = Size(right - left, bottom - top),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                    style = Stroke(width = stroke),
                )
                val lineStart = left + 2.dp.toPx()
                val lineEnd = right - 2.dp.toPx()
                val firstLine = top + 4.dp.toPx()
                val secondLine = top + 7.dp.toPx()
                drawLine(
                    color = fileColor,
                    start = Offset(lineStart, firstLine),
                    end = Offset(lineEnd, firstLine),
                    strokeWidth = stroke,
                )
                drawLine(
                    color = fileColor,
                    start = Offset(lineStart, secondLine),
                    end = Offset(lineEnd, secondLine),
                    strokeWidth = stroke,
                )
            }
        }
    }
}
