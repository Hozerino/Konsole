package ide.compose.ui.code

import ide.compose.ui.code.preview.*
import ide.compose.application.model.*
import ide.compose.ui.code.intellisense.*
import ide.compose.ui.components.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.application.model.SpriteSheetEditorModel
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
internal fun ParameterInfoPopup(
    info: ParameterInfo,
    cursorRect: Rect,
    gutterWidth: Int,
    onSizeChanged: (IntSize) -> Unit = {},
) {
    val colors = studioTheme.colors
    val selectedColor = colors.OnSelection
    val selectionColor = colors.Selection
    val signature = remember(info, selectedColor, selectionColor) {
        buildAnnotatedString {
            append(info.callableName)
            append("(")
            info.parameters.forEachIndexed { index, parameter ->
                if (index > 0) append(", ")
                if (index == info.activeIndex) {
                    withStyle(
                        SpanStyle(
                            color = selectedColor,
                            fontWeight = FontWeight.Bold,
                            background = selectionColor,
                        ),
                    ) {
                        append(parameter.label)
                    }
                } else {
                    append(parameter.label)
                }
            }
            append(")")
        }
    }
    val activeParameter = info.parameters.getOrNull(info.activeIndex)
    Column(
        Modifier
            .offset {
                IntOffset(
                    x = gutterWidth + (1.dp + 12.dp).roundToPx() + cursorRect.left.roundToInt(),
                    y = 7.dp.roundToPx() + cursorRect.bottom.roundToInt() + 2.dp.roundToPx(),
                )
            }
            .onSizeChanged(onSizeChanged)
            .widthIn(max = 560.dp)
            .studioRaisedBevel(
                background = colors.Panel,
                colors = colors,
                outline = colors.BorderStrong,
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            signature,
            color = colors.Text,
            fontFamily = studioTheme.type.mono,
            fontSize = 13.sp,
            lineHeight = 17.sp,
        )
        if (info.description.isNotBlank()) {
            Text(
                info.description,
                color = colors.TextMuted,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        } else if (activeParameter?.defaultValue != null && activeParameter.defaultValue != "...") {
            Text(
                "${activeParameter.name} defaults to ${activeParameter.defaultValue}",
                color = colors.TextMuted,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun CodePreviewPopup(
    preview: CodePreview,
    endRect: Rect,
    gutterWidth: Int,
    minTopOffsetPx: Int,
    spriteEditor: SpriteSheetEditorModel,
    sheetBitmap: ImageBitmap?,
    sheetRevision: Int,
) {
    val previewColors = studioTheme.colors
    preview.errorMessage?.let { message ->
        Column(
            Modifier
                .offset {
                    IntOffset(
                        x = gutterWidth + (1.dp + 12.dp).roundToPx() + endRect.left.roundToInt(),
                        y = 7.dp.roundToPx() + max(
                            endRect.bottom.roundToInt() + 2.dp.roundToPx(),
                            minTopOffsetPx,
                        ),
                    )
                }
                .widthIn(max = 390.dp)
                .studioRaisedBevel(
                    background = previewColors.Panel,
                    colors = previewColors,
                    outline = previewColors.BorderStrong,
                )
                .padding(horizontal = 9.dp, vertical = 7.dp),
        ) {
            Text(
                message,
                color = previewColors.Error,
                fontFamily = studioTheme.type.mono,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
        return
    }
    preview.emptyMessage?.let { message ->
        Column(
            Modifier
                .offset {
                    IntOffset(
                        x = gutterWidth + (1.dp + 12.dp).roundToPx() + endRect.left.roundToInt(),
                        y = 7.dp.roundToPx() + max(
                            endRect.bottom.roundToInt() + 2.dp.roundToPx(),
                            minTopOffsetPx,
                        ),
                    )
                }
                .widthIn(max = 390.dp)
                .studioRaisedBevel(
                    background = previewColors.Panel,
                    colors = previewColors,
                    outline = previewColors.BorderStrong,
                )
                .padding(horizontal = 9.dp, vertical = 7.dp),
        ) {
            Text(
                message,
                color = previewColors.TextMuted,
                fontFamily = studioTheme.type.mono,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
        return
    }
    val tileMapBitmap = remember(preview, sheetRevision) {
        if (preview.kind == CodePreview.Kind.TILEMAP) {
            renderTileMapPreviewImage(
                preview = preview,
                sheetWidth = spriteEditor.width,
                sheetHeight = spriteEditor.height,
                sheetPixels = spriteEditor.pixelsSnapshot(),
            )
        } else {
            null
        }
    }
    if (preview.kind == CodePreview.Kind.SPRITE && sheetBitmap == null) return
    if (preview.kind == CodePreview.Kind.TILEMAP && tileMapBitmap == null) return

    val sourcePixelWidth = preview.pixelWidth
    val sourcePixelHeight = preview.pixelHeight
    val longestSide = max(sourcePixelWidth, sourcePixelHeight).coerceAtLeast(1)
    val targetLongestDp = when {
        longestSide <= 8 -> 48f
        longestSide <= 16 -> 64f
        longestSide <= 32 -> 80f
        else -> 112f
    }
    val displayScale = targetLongestDp / longestSide.toFloat()
    val boxWidthDp = (sourcePixelWidth * displayScale).coerceAtLeast(16f).dp
    val boxHeightDp = (sourcePixelHeight * displayScale).coerceAtLeast(16f).dp
    val caption = when (preview.kind) {
        CodePreview.Kind.SPRITE -> buildString {
            append("${preview.width}×${preview.height} px")
            if (preview.flipX || preview.flipY) {
                append(" · flip")
                if (preview.flipX) append('X')
                if (preview.flipY) append('Y')
            }
        }
        CodePreview.Kind.TILEMAP -> "${preview.width}×${preview.height} tiles (${preview.left}, ${preview.top})"
        CodePreview.Kind.ERROR -> ""
    }

    Column(
        Modifier
            .offset {
                IntOffset(
                    x = gutterWidth + (1.dp + 12.dp).roundToPx() + endRect.left.roundToInt(),
                    y = 7.dp.roundToPx() + max(
                        endRect.bottom.roundToInt() + 2.dp.roundToPx(),
                        minTopOffsetPx,
                    ),
                )
            }
            .studioRaisedBevel(
                background = previewColors.Panel,
                colors = previewColors,
                outline = previewColors.BorderStrong,
            )
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        val checkerLight = previewColors.WorkspaceCheckerLight
        val checkerDark = previewColors.WorkspaceCheckerDark
        Canvas(
            Modifier.size(boxWidthDp, boxHeightDp)
                .border(1.dp, previewColors.BorderStrong),
        ) {
            val checker = 6.dp.toPx().coerceAtLeast(4f)
            val cols = kotlin.math.ceil(size.width / checker).toInt()
            val rows = kotlin.math.ceil(size.height / checker).toInt()
            for (row in 0 until rows) {
                for (col in 0 until cols) {
                    val left = col * checker
                    val top = row * checker
                    val cellW = (size.width - left).coerceAtMost(checker)
                    val cellH = (size.height - top).coerceAtMost(checker)
                    drawRect(
                        color = if ((row + col) % 2 == 0) checkerLight else checkerDark,
                        topLeft = Offset(left, top),
                        size = Size(cellW, cellH),
                    )
                }
            }
            val dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1))
            when (preview.kind) {
                CodePreview.Kind.SPRITE -> if (sheetBitmap != null) {
                    scale(
                        scaleX = if (preview.flipX) -1f else 1f,
                        scaleY = if (preview.flipY) -1f else 1f,
                        pivot = Offset(size.width / 2f, size.height / 2f),
                    ) {
                        drawImage(
                            image = sheetBitmap,
                            srcOffset = IntOffset(preview.left, preview.top),
                            srcSize = IntSize(preview.width, preview.height),
                            dstOffset = IntOffset.Zero,
                            dstSize = dstSize,
                            filterQuality = FilterQuality.None,
                        )
                    }
                }
                CodePreview.Kind.TILEMAP -> if (tileMapBitmap != null) {
                    drawImage(
                        image = tileMapBitmap,
                        dstOffset = IntOffset.Zero,
                        dstSize = dstSize,
                        filterQuality = FilterQuality.None,
                    )
                }
                CodePreview.Kind.ERROR -> Unit
            }
        }
        Text(
            caption,
            color = previewColors.TextMuted,
            fontFamily = studioTheme.type.mono,
            fontSize = 11.sp,
            maxLines = 1,
        )
    }
}
