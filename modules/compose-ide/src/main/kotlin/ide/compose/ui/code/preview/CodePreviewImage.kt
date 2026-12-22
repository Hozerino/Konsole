package ide.compose.ui.code.preview

import ide.compose.ui.code.intellisense.*
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import java.awt.image.BufferedImage
import konsole.TileMap
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Renders a [CodePreview.Kind.TILEMAP] preview into an ARGB [ImageBitmap] using
 * nearest-neighbor sampling and capping large regions to [MAX_TILEMAP_PREVIEW_PIXELS].
 */
internal fun renderTileMapPreviewImage(
    preview: CodePreview,
    sheetWidth: Int,
    sheetHeight: Int,
    sheetPixels: IntArray,
): ImageBitmap? {
    if (preview.kind != CodePreview.Kind.TILEMAP) return null
    if (preview.width <= 0 || preview.height <= 0 || preview.columns <= 0) return null
    if (sheetWidth < SHEET_TILE_SIZE || sheetHeight < SHEET_TILE_SIZE) return null
    val sheetCols = sheetWidth / SHEET_TILE_SIZE
    val sheetRows = sheetHeight / SHEET_TILE_SIZE
    val sheetTileCount = sheetCols * sheetRows
    if (sheetTileCount <= 0 || sheetPixels.size < sheetWidth * sheetHeight) return null

    val fullWidth = preview.pixelWidth
    val fullHeight = preview.pixelHeight
    if (fullWidth <= 0 || fullHeight <= 0) return null

    val scale = max(fullWidth, fullHeight).let { longest ->
        if (longest <= MAX_TILEMAP_PREVIEW_PIXELS) 1f else MAX_TILEMAP_PREVIEW_PIXELS.toFloat() / longest
    }
    val outWidth = (fullWidth * scale).roundToInt().coerceAtLeast(1)
    val outHeight = (fullHeight * scale).roundToInt().coerceAtLeast(1)

    val image = BufferedImage(outWidth, outHeight, BufferedImage.TYPE_INT_ARGB)
    if (scale == 1f) {
        for (row in 0 until preview.height) {
            for (col in 0 until preview.width) {
                val cellIndex = row * preview.columns + col
                val tile = preview.tiles.getOrNull(cellIndex) ?: continue
                if (tile !in 0 until sheetTileCount) continue
                val flips = preview.tileFlips.getOrNull(cellIndex) ?: 0
                val flipX = flips and TileMap.FLIP_X != 0
                val flipY = flips and TileMap.FLIP_Y != 0
                val srcX = (tile % sheetCols) * SHEET_TILE_SIZE
                val srcY = (tile / sheetCols) * SHEET_TILE_SIZE
                val dstX = col * preview.tileWidth
                val dstY = row * preview.tileHeight
                for (py in 0 until preview.tileHeight) {
                    val targetY = dstY + py
                    if (targetY !in 0 until outHeight) continue
                    val flippedPy = if (flipY) preview.tileHeight - 1 - py else py
                    val sourcePy = flippedPy * SHEET_TILE_SIZE / preview.tileHeight
                    for (px in 0 until preview.tileWidth) {
                        val targetX = dstX + px
                        if (targetX !in 0 until outWidth) continue
                        val flippedPx = if (flipX) preview.tileWidth - 1 - px else px
                        val sourcePx = flippedPx * SHEET_TILE_SIZE / preview.tileWidth
                        val rgba = sheetPixels[(srcY + sourcePy) * sheetWidth + (srcX + sourcePx)]
                        if (rgba and 0xFF != 0) {
                            image.setRGB(targetX, targetY, rgbaToArgb(rgba))
                        }
                    }
                }
            }
        }
    } else {
        for (outY in 0 until outHeight) {
            val mapPy = ((outY / scale).toInt()).coerceIn(0, fullHeight - 1)
            val row = mapPy / preview.tileHeight
            val py = mapPy % preview.tileHeight
            if (row !in 0 until preview.height) continue
            for (outX in 0 until outWidth) {
                val mapPx = ((outX / scale).toInt()).coerceIn(0, fullWidth - 1)
                val col = mapPx / preview.tileWidth
                val px = mapPx % preview.tileWidth
                if (col !in 0 until preview.width) continue
                val cellIndex = row * preview.columns + col
                val tile = preview.tiles.getOrNull(cellIndex) ?: continue
                if (tile !in 0 until sheetTileCount) continue
                val flips = preview.tileFlips.getOrNull(cellIndex) ?: 0
                val flippedPx = if (flips and TileMap.FLIP_X != 0) {
                    preview.tileWidth - 1 - px
                } else {
                    px
                }
                val flippedPy = if (flips and TileMap.FLIP_Y != 0) {
                    preview.tileHeight - 1 - py
                } else {
                    py
                }
                val sourcePx = flippedPx * SHEET_TILE_SIZE / preview.tileWidth
                val sourcePy = flippedPy * SHEET_TILE_SIZE / preview.tileHeight
                val srcX = (tile % sheetCols) * SHEET_TILE_SIZE + sourcePx
                val srcY = (tile / sheetCols) * SHEET_TILE_SIZE + sourcePy
                val rgba = sheetPixels[srcY * sheetWidth + srcX]
                if (rgba and 0xFF != 0) {
                    image.setRGB(outX, outY, rgbaToArgb(rgba))
                }
            }
        }
    }
    return image.toComposeImageBitmap()
}

private fun rgbaToArgb(rgba: Int): Int =
    ((rgba ushr 8) and 0x00FFFFFF) or ((rgba and 0xFF) shl 24)

internal  fun isValidRegion(
    startX: Int,
    startY: Int,
    width: Int,
    height: Int,
    maxWidth: Int,
    maxHeight: Int,
): Boolean =
    startX >= 0 && startY >= 0 && width > 0 && height > 0 &&
        startX.toLong() + width <= maxWidth && startY.toLong() + height <= maxHeight

internal  fun ceilDiv(value: Int, divisor: Int): Int =
    ((value.toLong() + divisor - 1) / divisor).toInt()
