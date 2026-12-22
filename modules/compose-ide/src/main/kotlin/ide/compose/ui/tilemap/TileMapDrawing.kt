package ide.compose.ui.tilemap

import ide.compose.application.model.*
import ide.compose.ui.components.*
import androidx.compose.foundation.layout.width
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import ide.compose.application.model.TileMapPreviewCell
import konsole.TileMap
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Draws one 8x8 spritesheet tile into [dstLeft], [dstTop]. Mirroring reuses the
 * same source tile and flips the destination about its own center, matching
 * the game runtime's `drawTile` flip behavior.
 */
internal fun DrawScope.drawTileBitmap(
    bitmap: ImageBitmap,
    columns: Int,
    tile: Int,
    dstLeft: Int,
    dstTop: Int,
    cellPx: Int,
    flipX: Boolean,
    flipY: Boolean,
    alpha: Float = 1f,
) {
    val pivot = Offset(dstLeft + cellPx / 2f, dstTop + cellPx / 2f)
    withTransform({
        if (flipX || flipY) {
            scale(
                scaleX = if (flipX) -1f else 1f,
                scaleY = if (flipY) -1f else 1f,
                pivot = pivot,
            )
        }
    }) {
        drawImage(
            image = bitmap,
            srcOffset = IntOffset((tile % columns) * 8, (tile / columns) * 8),
            srcSize = IntSize(8, 8),
            dstOffset = IntOffset(dstLeft, dstTop),
            dstSize = IntSize(cellPx, cellPx),
            alpha = alpha,
            filterQuality = FilterQuality.None,
        )
    }
}

/** Translucent preview of the cells a pencil click or a paste would write. */
internal fun DrawScope.drawBrushGhost(
    bitmap: ImageBitmap?,
    columns: Int,
    sheetTiles: Int,
    cells: List<TileMapPreviewCell>,
    left: Float,
    top: Float,
    zoom: Float,
    colors: StudioColors,
) {
    if (cells.isEmpty()) return
    cells.forEach { cell ->
        val dstLeft = (left + cell.x * zoom).roundToInt()
        val dstTop = (top + cell.y * zoom).roundToInt()
        val cellPx = zoom.roundToInt().coerceAtLeast(1)
        if (cell.tile != TileMap.EMPTY &&
            bitmap != null &&
            columns > 0 &&
            cell.tile in 0 until sheetTiles
        ) {
            drawTileBitmap(
                bitmap = bitmap,
                columns = columns,
                tile = cell.tile,
                dstLeft = dstLeft,
                dstTop = dstTop,
                cellPx = cellPx,
                flipX = cell.flipX,
                flipY = cell.flipY,
                alpha = 0.62f,
            )
        } else {
            drawEmptyGhost(dstLeft, dstTop, cellPx, colors)
        }
    }
    val minX = cells.minOf { it.x }
    val minY = cells.minOf { it.y }
    val maxX = cells.maxOf { it.x }
    val maxY = cells.maxOf { it.y }
    drawRect(
        colors.WorkspaceGuide.copy(alpha = 0.9f),
        Offset(left + minX * zoom, top + minY * zoom),
        Size((maxX - minX + 1) * zoom, (maxY - minY + 1) * zoom),
        style = Stroke(width = max(1f, 1.5f * zoom / 8f)),
    )
}

internal fun DrawScope.drawEmptyGhost(
    dstLeft: Int,
    dstTop: Int,
    cellPx: Int,
    colors: StudioColors,
) {
    val side = cellPx.toFloat()
    drawRect(
        colors.Warning.copy(alpha = 0.14f),
        Offset(dstLeft.toFloat(), dstTop.toFloat()),
        Size(side, side),
    )
    val inset = side * 0.22f
    val line = colors.Warning.copy(alpha = 0.55f)
    val stroke = max(1f, side / 10f)
    drawLine(
        line,
        Offset(dstLeft + inset, dstTop + inset),
        Offset(dstLeft + side - inset, dstTop + side - inset),
        strokeWidth = stroke,
    )
    drawLine(
        line,
        Offset(dstLeft + side - inset, dstTop + inset),
        Offset(dstLeft + inset, dstTop + side - inset),
        strokeWidth = stroke,
    )
}
