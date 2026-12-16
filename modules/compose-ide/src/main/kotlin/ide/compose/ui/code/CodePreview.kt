package ide.compose.ui.code

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import java.awt.image.BufferedImage
import konsole.TileMap
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** A statically verifiable sprite or map region at the caret. */
internal data class CodePreview(
    val kind: Kind,
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
    val closeParenIndex: Int,
    val flipX: Boolean = false,
    val flipY: Boolean = false,
    val tiles: List<Int> = emptyList(),
    /** Per-cell flip bits for [tiles], row-major. Zero means unflipped. */
    val tileFlips: List<Int> = emptyList(),
    val columns: Int = 0,
    val tileWidth: Int = 8,
    val tileHeight: Int = 8,
    val screenWidth: Int = Int.MAX_VALUE,
    val screenHeight: Int = Int.MAX_VALUE,
    val errorMessage: String? = null,
    val emptyMessage: String? = null,
) {
    enum class Kind { SPRITE, TILEMAP, ERROR }

    val pixelWidth: Int
        get() = if (kind == Kind.TILEMAP) {
            min(screenWidth, max(width * tileWidth, (width - 1) * tileWidth + SHEET_TILE_SIZE))
        } else {
            width
        }

    val pixelHeight: Int
        get() = if (kind == Kind.TILEMAP) {
            min(screenHeight, max(height * tileHeight, (height - 1) * tileHeight + SHEET_TILE_SIZE))
        } else {
            height
        }
}

private data class PreviewMethodSpec(
    val receiverTypes: Set<String>,
    val parameters: List<String>,
)

private val previewMethods = mapOf(
    "spr" to PreviewMethodSpec(
        receiverTypes = setOf("Graphics"),
        parameters = listOf("x", "y", "tileX", "tileY", "widthTiles", "heightTiles", "flipX", "flipY"),
    ),
    "map" to PreviewMethodSpec(
        receiverTypes = setOf("Graphics"),
        parameters = listOf("x", "y", "tileX", "tileY", "widthTiles", "heightTiles"),
    ),
    "drawRegion" to PreviewMethodSpec(
        receiverTypes = setOf("SpriteSheet"),
        parameters = listOf("framebuffer", "sourceX", "sourceY", "x", "y", "width", "height", "flipX", "flipY"),
    ),
    "drawTile" to PreviewMethodSpec(
        receiverTypes = setOf("SpriteSheet"),
        parameters = listOf("framebuffer", "tileX", "tileY", "x", "y", "tileWidth", "tileHeight", "flipX", "flipY"),
    ),
)

private const val SHEET_TILE_SIZE = 8
private const val MAX_TILEMAP_PREVIEW_PIXELS = 256
private const val MAX_VALIDATED_MAP_CELLS = 65_536

private data class CallSpan(
    val name: String,
    val openParenIndex: Int,
    val closeParenIndex: Int,
    val receiver: String?,
)

/**
 * Returns a preview when the caret rests over a complete, statically valid
 * sprite (`spr`, `drawRegion`, `drawTile`) or `map` call that does
 * not fail runtime bounds/tile validation.
 */
internal fun analyzeCodePreview(
    source: String,
    cursor: Int,
    sheetWidth: Int,
    sheetHeight: Int,
    mapWidth: Int,
    mapHeight: Int,
    mapTileWidth: Int,
    mapTileHeight: Int,
    screenWidth: Int,
    screenHeight: Int,
    flipBitsAt: (Int, Int) -> Int = { _, _ -> 0 },
    tileAt: (Int, Int) -> Int,
): CodePreview? {
    if (cursor !in 0..source.length || sheetWidth <= 0 || sheetHeight <= 0) return null
    val sanitized = sanitizeKotlin(source)
    val call = findCallAtCaret(sanitized, cursor) ?: return null
    val spec = previewMethods[call.name] ?: return null

    if (call.receiver != null) {
        val receiverType = declaredReceiverType(sanitized, call.receiver)
        if (receiverType != null && receiverType !in spec.receiverTypes) return null
    }

    val rawArgs = splitCallArguments(
        source.substring(call.openParenIndex + 1, call.closeParenIndex),
        sanitized.substring(call.openParenIndex + 1, call.closeParenIndex),
    )?.toMutableList() ?: return null
    if (rawArgs.lastOrNull()?.isEmpty() == true) rawArgs.removeAt(rawArgs.lastIndex)
    if (rawArgs.any(String::isBlank)) return null

    val values = parseArguments(rawArgs, spec.parameters) ?: return null

    fun intLiteral(name: String, default: Int? = null): Int? =
        if (name in values) parseIntLiteral(values.getValue(name)) else default

    fun boolLiteral(name: String, default: Boolean = false): Boolean? =
        when (values[name]) {
            null -> default
            "true" -> true
            "false" -> false
            else -> null
        }

    fun hasValidDestinationArgs(vararg names: String): Boolean =
        names.all { name ->
            val value = values[name] ?: return@all false
            isPlausibleIntExpression(value)
        }

    return when (call.name) {
        "spr" -> {
            if (!hasRequired(values, "x", "y", "tileX", "tileY")) return null
            if (!hasValidDestinationArgs("x", "y")) return null
            val tileX = intLiteral("tileX") ?: return null
            val tileY = intLiteral("tileY") ?: return null
            val widthTiles = intLiteral("widthTiles", 1) ?: return null
            val heightTiles = intLiteral("heightTiles", 1) ?: return null
            val flipX = boolLiteral("flipX") ?: return null
            val flipY = boolLiteral("flipY") ?: return null
            val cols = sheetWidth / SHEET_TILE_SIZE
            val rows = sheetHeight / SHEET_TILE_SIZE
            if (tileX !in 0 until cols) return errorPreview(call, "tileX is outside the sheet")
            if (tileY !in 0 until rows) return errorPreview(call, "tileY is outside the sheet")
            if (widthTiles <= 0) return errorPreview(call, "tileWidth must be positive")
            if (heightTiles <= 0) return errorPreview(call, "tileHeight must be positive")
            if (widthTiles > cols - tileX || heightTiles > rows - tileY) {
                return errorPreview(call, "tile region extends beyond the sheet")
            }
            CodePreview(
                kind = CodePreview.Kind.SPRITE,
                left = tileX * SHEET_TILE_SIZE,
                top = tileY * SHEET_TILE_SIZE,
                width = widthTiles * SHEET_TILE_SIZE,
                height = heightTiles * SHEET_TILE_SIZE,
                closeParenIndex = call.closeParenIndex,
                flipX = flipX,
                flipY = flipY,
            )
        }
        "drawRegion" -> {
            if (!hasRequired(values, "framebuffer", "sourceX", "sourceY", "x", "y", "width", "height")) return null
            val framebuffer = values["framebuffer"] ?: return null
            if (!isPlausibleObjectExpression(framebuffer) || !hasValidDestinationArgs("x", "y")) return null
            val sourceX = intLiteral("sourceX") ?: return null
            val sourceY = intLiteral("sourceY") ?: return null
            val width = intLiteral("width") ?: return null
            val height = intLiteral("height") ?: return null
            val flipX = boolLiteral("flipX") ?: return null
            val flipY = boolLiteral("flipY") ?: return null
            if (!isValidRegion(sourceX, sourceY, width, height, sheetWidth, sheetHeight)) return null
            CodePreview(
                kind = CodePreview.Kind.SPRITE,
                left = sourceX,
                top = sourceY,
                width = width,
                height = height,
                closeParenIndex = call.closeParenIndex,
                flipX = flipX,
                flipY = flipY,
            )
        }
        "drawTile" -> {
            if (!hasRequired(values, "framebuffer", "tileX", "tileY", "x", "y")) return null
            val framebuffer = values["framebuffer"] ?: return null
            if (!isPlausibleObjectExpression(framebuffer) || !hasValidDestinationArgs("x", "y")) return null
            val tileX = intLiteral("tileX") ?: return null
            val tileY = intLiteral("tileY") ?: return null
            val tileWidth = intLiteral("tileWidth", 1) ?: return null
            val tileHeight = intLiteral("tileHeight", 1) ?: return null
            val flipX = boolLiteral("flipX") ?: return null
            val flipY = boolLiteral("flipY") ?: return null
            val cols = sheetWidth / SHEET_TILE_SIZE
            val rows = sheetHeight / SHEET_TILE_SIZE
            if (!isValidRegion(tileX, tileY, tileWidth, tileHeight, cols, rows)) return null
            CodePreview(
                kind = CodePreview.Kind.SPRITE,
                left = tileX * SHEET_TILE_SIZE,
                top = tileY * SHEET_TILE_SIZE,
                width = tileWidth * SHEET_TILE_SIZE,
                height = tileHeight * SHEET_TILE_SIZE,
                closeParenIndex = call.closeParenIndex,
                flipX = flipX,
                flipY = flipY,
            )
        }
        else -> {
            if (mapWidth <= 0 || mapHeight <= 0 || mapTileWidth <= 0 || mapTileHeight <= 0 ||
                screenWidth <= 0 || screenHeight <= 0
            ) return null
            if (!hasRequired(values, "x", "y")) return null
            if (!hasValidDestinationArgs("x", "y")) return null
            val tileX = intLiteral("tileX", 0) ?: return null
            val tileY = intLiteral("tileY", 0) ?: return null
            val widthTiles = intLiteral("widthTiles", mapWidth - tileX) ?: return null
            val heightTiles = intLiteral("heightTiles", mapHeight - tileY) ?: return null
            if (tileX < 0 || tileY < 0) {
                return errorPreview(call, "Map source coordinates must be non-negative.")
            }
            if (tileX >= mapWidth || tileY >= mapHeight) {
                return errorPreview(call, "Map source ($tileX, $tileY) is outside the ${mapWidth}x${mapHeight} tile map.")
            }
            if (widthTiles <= 0 || heightTiles <= 0) {
                return errorPreview(call, "Map width and height must be positive.")
            }
            if (tileX.toLong() + widthTiles > mapWidth || tileY.toLong() + heightTiles > mapHeight) {
                return errorPreview(
                    call,
                    "Map region ($tileX, $tileY) ${widthTiles}x${heightTiles} extends beyond the ${mapWidth}x${mapHeight} tile map.",
                )
            }
            val previewWidthTiles = min(widthTiles, ceilDiv(screenWidth, mapTileWidth))
            val previewHeightTiles = min(heightTiles, ceilDiv(screenHeight, mapTileHeight))
            val cellCount = previewWidthTiles.toLong() * previewHeightTiles.toLong()
            if (cellCount > MAX_VALIDATED_MAP_CELLS) return null
            val sheetTiles = (sheetWidth / SHEET_TILE_SIZE) * (sheetHeight / SHEET_TILE_SIZE)
            val tiles = ArrayList<Int>(cellCount.toInt())
            val tileFlips = ArrayList<Int>(cellCount.toInt())
            for (row in tileY until tileY + previewHeightTiles) {
                for (column in tileX until tileX + previewWidthTiles) {
                    val tile = tileAt(column, row)
                    if (tile < -1 || tile >= sheetTiles) {
                        return errorPreview(
                            call,
                            "Map cell ($column, $row) uses tile $tile, but the sprite sheet has $sheetTiles tiles.",
                        )
                    }
                    tiles += tile
                    tileFlips += if (tile == -1) 0 else flipBitsAt(column, row)
                }
            }
            CodePreview(
                kind = CodePreview.Kind.TILEMAP,
                left = tileX,
                top = tileY,
                width = previewWidthTiles,
                height = previewHeightTiles,
                closeParenIndex = call.closeParenIndex,
                tiles = tiles,
                tileFlips = tileFlips,
                columns = previewWidthTiles,
                tileWidth = mapTileWidth,
                tileHeight = mapTileHeight,
                screenWidth = screenWidth,
                screenHeight = screenHeight,
                emptyMessage = if (tiles.none { it >= 0 }) {
                    "No map tiles in the visible screen-sized region."
                } else {
                    null
                },
            )
        }
    }
}

private fun errorPreview(call: CallSpan, message: String) = CodePreview(
    kind = CodePreview.Kind.ERROR,
    left = 0,
    top = 0,
    width = 0,
    height = 0,
    closeParenIndex = call.closeParenIndex,
    errorMessage = message,
)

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

private fun isValidRegion(
    startX: Int,
    startY: Int,
    width: Int,
    height: Int,
    maxWidth: Int,
    maxHeight: Int,
): Boolean =
    startX >= 0 && startY >= 0 && width > 0 && height > 0 &&
        startX.toLong() + width <= maxWidth && startY.toLong() + height <= maxHeight

private fun ceilDiv(value: Int, divisor: Int): Int =
    ((value.toLong() + divisor - 1) / divisor).toInt()

private fun findCallAtCaret(text: String, cursor: Int): CallSpan? {
    // 1. Caret immediately after ')'.
    if (cursor > 0 && text[cursor - 1] == ')') {
        val close = cursor - 1
        val open = matchingOpenParen(text, close)
        if (open != null) {
            parseCallSpan(text, open, close)?.let { return it }
        }
    }

    // 2. Caret inside '(...)' (walk outward past inner parenthesized sub-expressions).
    var scan = cursor - 1
    while (scan >= 0) {
        val open = findEnclosingOpenParen(text, scan) ?: break
        val close = matchingCloseParen(text, open) ?: break
        parseCallSpan(text, open, close)?.let { return it }
        scan = open - 1
    }

    // 3. Caret on the method name or whitespace immediately before '('.
    return findCallByMethodNameAtCaret(text, cursor)
}

private fun findCallByMethodNameAtCaret(text: String, cursor: Int): CallSpan? {
    val anchor = when {
        cursor < text.length && isPreviewNameChar(text[cursor]) -> cursor
        cursor > 0 && isPreviewNameChar(text[cursor - 1]) -> cursor - 1
        else -> {
            var left = cursor - 1
            while (left >= 0 && text[left].isWhitespace()) left--
            if (left >= 0 && isPreviewNameChar(text[left])) left else return null
        }
    }
    var nameStart = anchor
    while (nameStart > 0 && isPreviewNameChar(text[nameStart - 1])) nameStart--
    var nameEnd = anchor + 1
    while (nameEnd < text.length && isPreviewNameChar(text[nameEnd])) nameEnd++
    if (cursor < nameStart) return null

    var open = nameEnd
    while (open < text.length && text[open].isWhitespace()) open++
    if (open >= text.length || text[open] != '(') return null
    if (cursor > open) return null
    val close = matchingCloseParen(text, open) ?: return null
    return parseCallSpan(text, open, close)
}

private fun parseCallSpan(text: String, openParenIndex: Int, closeParenIndex: Int): CallSpan? {
    var nameEnd = openParenIndex
    while (nameEnd > 0 && text[nameEnd - 1].isWhitespace()) nameEnd--
    var nameStart = nameEnd
    while (nameStart > 0 && isPreviewNameChar(text[nameStart - 1])) nameStart--
    if (nameStart == nameEnd) return null
    val name = text.substring(nameStart, nameEnd)
    if (name !in previewMethods) return null

    var beforeName = nameStart
    while (beforeName > 0 && text[beforeName - 1].isWhitespace()) beforeName--
    if (beforeName <= 0 || text[beforeName - 1] != '.') return null

    var dotSide = beforeName - 1
    if (dotSide > 0 && text[dotSide - 1] == '?') dotSide--
    while (dotSide > 0 && text[dotSide - 1].isWhitespace()) dotSide--
    val receiverEnd = dotSide
    var receiverStart = receiverEnd
    while (receiverStart > 0 && isPreviewNameChar(text[receiverStart - 1])) receiverStart--
    val receiver = text.substring(receiverStart, receiverEnd).takeIf { it.isNotEmpty() } ?: return null

    // Ignore declarations such as `fun graphics.spr(...)`.
    var beforeReceiver = receiverStart
    while (beforeReceiver > 0 && text[beforeReceiver - 1].isWhitespace()) beforeReceiver--
    val prefix = text.substring((beforeReceiver - 24).coerceAtLeast(0), beforeReceiver)
    if (DeclarationPrefix.containsMatchIn(prefix)) return null

    return CallSpan(
        name = name,
        openParenIndex = openParenIndex,
        closeParenIndex = closeParenIndex,
        receiver = receiver,
    )
}

private fun findEnclosingOpenParen(text: String, startIndex: Int): Int? {
    var depth = 0
    var index = startIndex
    while (index >= 0) {
        when (text[index]) {
            ')', ']', '}' -> depth++
            '(', '[', '{' -> {
                if (depth == 0) return if (text[index] == '(') index else null
                depth--
            }
        }
        index--
    }
    return null
}

private fun matchingOpenParen(text: String, closeIndex: Int): Int? {
    var depth = 0
    for (index in closeIndex downTo 0) {
        when (text[index]) {
            ')' -> depth++
            '(' -> {
                depth--
                if (depth == 0) return index
            }
        }
    }
    return null
}

private fun matchingCloseParen(text: String, openIndex: Int): Int? {
    var depth = 0
    for (index in openIndex until text.length) {
        when (text[index]) {
            '(' -> depth++
            ')' -> {
                depth--
                if (depth == 0) return index
            }
        }
    }
    return null
}

private fun splitCallArguments(rawText: String, sanitizedText: String): List<String>? {
    if (rawText.isBlank()) return emptyList()
    val result = mutableListOf<String>()
    var paren = 0
    var bracket = 0
    var brace = 0
    var start = 0
    for (index in sanitizedText.indices) {
        when (sanitizedText[index]) {
            '(' -> paren++
            ')' -> { paren--; if (paren < 0) return null }
            '[' -> bracket++
            ']' -> { bracket--; if (bracket < 0) return null }
            '{' -> brace++
            '}' -> { brace--; if (brace < 0) return null }
            ',' -> if (paren == 0 && bracket == 0 && brace == 0) {
                result += rawText.substring(start, index).trim()
                start = index + 1
            }
        }
    }
    if (paren != 0 || bracket != 0 || brace != 0) return null
    result += rawText.substring(start).trim()
    return result
}

private fun parseArguments(args: List<String>, parameterNames: List<String>): Map<String, String>? {
    val result = linkedMapOf<String, String>()
    var outOfOrderNamed = false
    args.forEachIndexed { index, raw ->
        val parts = raw.splitTopLevelEquals()
        if (parts.size == 2) {
            val key = parts[0].trim().takeIf { it.matches(IdentifierRegex) } ?: return null
            val value = parts[1].trim()
            if (key !in parameterNames || value.isEmpty() || result.containsKey(key)) return null
            if (parameterNames.indexOf(key) != index) outOfOrderNamed = true
            result[key] = value
        } else {
            if (outOfOrderNamed || index >= parameterNames.size) return null
            val boundName = parameterNames[index]
            if (result.containsKey(boundName)) return null
            val value = raw.trim()
            if (value.isEmpty()) return null
            result[boundName] = value
        }
    }
    return result
}

private fun String.splitTopLevelEquals(): List<String> {
    val sanitized = sanitizeKotlin(this)
    var paren = 0
    var bracket = 0
    var brace = 0
    for (index in sanitized.indices) {
        when (sanitized[index]) {
            '(' -> paren++
            ')' -> paren--
            '[' -> bracket++
            ']' -> bracket--
            '{' -> brace++
            '}' -> brace--
            '=' -> if (paren == 0 && bracket == 0 && brace == 0 &&
                sanitized.getOrNull(index - 1) !in setOf('=', '!', '<', '>') &&
                sanitized.getOrNull(index + 1) != '='
            ) {
                return listOf(substring(0, index), substring(index + 1))
            }
        }
    }
    return listOf(this)
}

private fun hasRequired(values: Map<String, String>, vararg names: String): Boolean =
    names.all { it in values }

private fun parseIntLiteral(source: String): Int? {
    val trimmed = source.trim()
    if (trimmed.isEmpty()) return null
    val negative = trimmed.startsWith('-')
    val positive = trimmed.startsWith('+')
    val unsigned = if (negative || positive) trimmed.drop(1).trimStart() else trimmed
    if (unsigned.isEmpty() || unsigned.startsWith('_') || unsigned.endsWith('_')) return null
    val cleaned = unsigned.replace("_", "")
    val radix = when {
        cleaned.startsWith("0x", ignoreCase = true) -> 16
        cleaned.startsWith("0b", ignoreCase = true) -> 2
        else -> 10
    }
    val body = if (radix == 10) cleaned else cleaned.drop(2)
    if (body.isEmpty()) return null
    val parsed = body.toLongOrNull(radix) ?: return null
    val signed = if (negative) -parsed else parsed
    return signed.takeIf { it in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong() }?.toInt()
}

private fun isPlausibleIntExpression(raw: String): Boolean {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return false
    if (trimmed.startsWith('"') || trimmed.startsWith('\'') ||
        trimmed.endsWith('"') || trimmed.endsWith('\'')
    ) return false
    if (trimmed in setOf("true", "false", "null")) return false
    if (FloatOrLongLiteral.matches(trimmed)) return false
    return hasBalancedExpressionStructure(trimmed)
}

private fun isPlausibleObjectExpression(raw: String): Boolean {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return false
    if (trimmed.startsWith('"') || trimmed.startsWith('\'') ||
        trimmed in setOf("true", "false", "null")
    ) return false
    if (parseIntLiteral(trimmed) != null || FloatOrLongLiteral.matches(trimmed)) return false
    return hasBalancedExpressionStructure(trimmed)
}

private fun hasBalancedExpressionStructure(raw: String): Boolean {
    val sanitized = sanitizeKotlin(raw).trim()
    if (sanitized.isEmpty()) return false
    if (sanitized.first() in LeadingInvalidChars || sanitized.last() in TrailingInvalidChars) return false
    var paren = 0
    var bracket = 0
    var brace = 0
    for (char in sanitized) {
        when (char) {
            '(' -> paren++
            ')' -> if (--paren < 0) return false
            '[' -> bracket++
            ']' -> if (--bracket < 0) return false
            '{' -> brace++
            '}' -> if (--brace < 0) return false
        }
    }
    if (paren != 0 || bracket != 0 || brace != 0) return false
    return !AdjacentTokensWithoutOperator.containsMatchIn(sanitized)
}

private fun isPreviewNameChar(char: Char): Boolean = char.isLetterOrDigit() || char == '_'

private val IdentifierRegex = Regex("""[A-Za-z_][A-Za-z0-9_]*""")
private val DeclarationPrefix = Regex("""\b(?:fun|class|interface|object|typealias)\s*$""")
private val FloatOrLongLiteral = Regex("""^[+-]?(?:\d[\d_]*\.\d[\d_]*|\.\d[\d_]*|\d[\d_]*[fFdDlL])(?:[eE][+-]?\d+)?[fFdDlL]?$""")
private val AdjacentTokensWithoutOperator = Regex(
    """[A-Za-z0-9_)\]]\s+(?!(?:in|as|is|shl|shr|ushr|and|or|xor|to|until|step|downTo)\b)[A-Za-z0-9_(]""",
)
private val LeadingInvalidChars = setOf('*', '/', '%', '=', ',', '.', '&', '|', '^', '<', '>', '?', ':')
private val TrailingInvalidChars = setOf('+', '-', '*', '/', '%', '=', ',', '.', '&', '|', '^', '<', '>', '!', '?', ':')
