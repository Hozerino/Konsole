package ide.compose.ui.code.preview

import ide.compose.ui.code.intellisense.*
import kotlin.math.max
import kotlin.math.min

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

internal data class PreviewMethodSpec(
    val receiverTypes: Set<String>,
    val parameters: List<String>,
)

internal val previewMethods = mapOf(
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

internal const val SHEET_TILE_SIZE = 8
internal const val MAX_TILEMAP_PREVIEW_PIXELS = 256
private const val MAX_VALIDATED_MAP_CELLS = 65_536

internal data class CallSpan(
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
