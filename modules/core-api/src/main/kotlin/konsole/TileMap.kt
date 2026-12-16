package konsole

/**
 * A mutable tile map. Coordinates are tile coordinates with `(0, 0)` at the
 * top-left, matching [SpriteSheet] tile addressing. Empty cells contain
 * [EMPTY] (`-1`); tile index `0` is a real tile.
 *
 * The map is intentionally independent from the spritesheet: it stores tile
 * indices plus an optional horizontal/vertical flip per cell, while the
 * spritesheet owns the pixels and the map editor owns the named flags attached
 * to those tiles. Flipped cells still refer to the same spritesheet tile, so
 * tile flags apply to both orientations.
 */
@ApiDoc(
    category = "TileMap",
    description = "A mutable tile map. Cells contain a sprite-sheet tile index, or -1 for an empty cell, plus optional flip bits.",
    example = "val map = TileMap(24, 24, IntArray(24 * 24) { -1 })",
)
class TileMap(
    val width: Int,
    val height: Int,
    tiles: IntArray,
    val tileWidth: Int = 8,
    val tileHeight: Int = 8,
    flips: ByteArray = ByteArray(tiles.size),
) {
    private val cells = tiles.copyOf()
    private val orientations = flips.copyOf()

    init {
        require(width > 0) { "width must be positive" }
        require(height > 0) { "height must be positive" }
        require(tileWidth > 0) { "tileWidth must be positive" }
        require(tileHeight > 0) { "tileHeight must be positive" }
        require(cells.size == width * height) { "tiles must contain width * height values" }
        require(cells.all { it >= EMPTY }) {
            "Map cells must be -1 (empty) or a non-negative tile index"
        }
        require(orientations.size == width * height) {
            "flips must contain width * height values"
        }
        require(orientations.all { it.toInt() in 0..FLIP_BOTH }) {
            "flip values must be between 0 and $FLIP_BOTH"
        }
        require(cells.indices.all { cells[it] != EMPTY || orientations[it].toInt() == 0 }) {
            "Empty map cells cannot be flipped"
        }
    }

    /** Returns the tile at `(x, y)`, or [EMPTY] when the cell is outside the map. */
    operator fun get(x: Int, y: Int): Int {
        if (x !in 0 until width || y !in 0 until height) return EMPTY
        return cells[y * width + x]
    }

    /** Sets one cell, clearing any flip on it. Coordinates outside the map are ignored. */
    operator fun set(x: Int, y: Int, tile: Int) {
        setFlipped(x, y, tile, flipX = false, flipY = false)
    }

    /**
     * Sets one cell and its orientation. Coordinates outside the map are
     * ignored. Empty cells never keep a flip.
     */
    fun setFlipped(x: Int, y: Int, tile: Int, flipX: Boolean, flipY: Boolean) {
        require(tile >= EMPTY) { "tile must be -1 (empty) or a non-negative tile index" }
        if (x !in 0 until width || y !in 0 until height) return
        val index = y * width + x
        cells[index] = tile
        orientations[index] = if (tile == EMPTY) {
            0
        } else {
            ((if (flipX) FLIP_X else 0) or (if (flipY) FLIP_Y else 0)).toByte()
        }
    }

    /** Returns whether the cell at `(x, y)` is mirrored horizontally. */
    fun flipXAt(x: Int, y: Int): Boolean =
        (flipBits(x, y) and FLIP_X) != 0

    /** Returns whether the cell at `(x, y)` is mirrored vertically. */
    fun flipYAt(x: Int, y: Int): Boolean =
        (flipBits(x, y) and FLIP_Y) != 0

    /** Returns the raw flip bits of `(x, y)`, or `0` outside the map. */
    fun flipBits(x: Int, y: Int): Int {
        if (x !in 0 until width || y !in 0 until height) return 0
        return orientations[y * width + x].toInt()
    }

    /** Returns a copy of the map cells in row-major order. */
    fun tiles(): IntArray = cells.copyOf()

    /** Returns a copy of the per-cell flip bits in row-major order. */
    fun flips(): ByteArray = orientations.copyOf()

    /** Fills every cell with [tile] and clears all flips. */
    fun fill(tile: Int) {
        require(tile >= EMPTY) { "tile must be -1 (empty) or a non-negative tile index" }
        cells.fill(tile)
        orientations.fill(0)
    }

    /**
     * Returns a resized copy that keeps the overlapping top-left cells,
     * including their flips. Added cells are [EMPTY]; removed cells are dropped.
     */
    fun resized(
        width: Int,
        height: Int,
        tileWidth: Int = this.tileWidth,
        tileHeight: Int = this.tileHeight,
    ): TileMap {
        require(width > 0) { "width must be positive" }
        require(height > 0) { "height must be positive" }
        val resizedTiles = IntArray(width * height) { EMPTY }
        val resizedFlips = ByteArray(width * height)
        for (y in 0 until minOf(this.height, height)) {
            for (x in 0 until minOf(this.width, width)) {
                val source = y * this.width + x
                val target = y * width + x
                resizedTiles[target] = cells[source]
                resizedFlips[target] = orientations[source]
            }
        }
        return TileMap(width, height, resizedTiles, tileWidth, tileHeight, resizedFlips)
    }

    companion object {
        /** The value used by empty map cells. */
        const val EMPTY: Int = -1

        /** Flip bit for a horizontal mirror. */
        const val FLIP_X: Int = 1

        /** Flip bit for a vertical mirror. */
        const val FLIP_Y: Int = 2

        /** Both flip bits set. */
        const val FLIP_BOTH: Int = FLIP_X or FLIP_Y
    }
}

/**
 * Reads and writes project tile maps. The text format is a small header
 * followed by row-major cells:
 *
 * ```text
 * version=2
 * width=24
 * height=24
 * tile.width=8
 * tile.height=8
 * tiles:
 * -1,-1,0,1x,2y,3xy
 * ```
 *
 * Plain cells are spritesheet tile indices or `-1` for an empty cell.
 * Version 2 adds optional `x` and `y` suffixes to mirror a cell horizontally
 * and/or vertically; empty cells cannot be flipped. Version 1 files parse
 * unchanged, and [format] writes `version=1` while no cell is flipped so plain
 * maps stay compatible with older tools.
 *
 * Blank lines and lines starting with `//` or `;` are ignored.
 */
object TileMapFormat {
    fun parse(text: String): TileMap {
        var width: Int? = null
        var height: Int? = null
        var tileWidth = 8
        var tileHeight = 8
        var inTiles = false
        val cellText = StringBuilder()

        text.lineSequence().forEachIndexed { index, raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("//") || line.startsWith(";")) {
                return@forEachIndexed
            }
            if (inTiles) {
                cellText.append(' ').append(line)
                return@forEachIndexed
            }
            if (line.equals("tiles:", ignoreCase = true)) {
                inTiles = true
                return@forEachIndexed
            }
            if (line.startsWith("tiles=", ignoreCase = true)) {
                inTiles = true
                cellText.append(' ').append(line.substringAfter('='))
                return@forEachIndexed
            }

            val separator = line.indexOf('=')
            if (separator < 0) {
                throw IllegalArgumentException(
                    "Invalid tile map entry on line ${index + 1}: expected key=value or tiles:",
                )
            }
            val key = line.substring(0, separator).trim().lowercase()
            val value = line.substring(separator + 1).trim()
            when (key) {
                "version" -> {
                    val version = value.toIntOrNull()
                        ?: throw IllegalArgumentException("Invalid tile map version on line ${index + 1}: $value")
                    require(version in 1..2) {
                        "Unsupported tile map version $version on line ${index + 1}."
                    }
                }
                "width" -> width = value.toIntOrNull()
                    ?: throw IllegalArgumentException("Invalid tile map width on line ${index + 1}: $value")
                "height" -> height = value.toIntOrNull()
                    ?: throw IllegalArgumentException("Invalid tile map height on line ${index + 1}: $value")
                "tile.width" -> tileWidth = value.toIntOrNull()
                    ?: throw IllegalArgumentException("Invalid tile width on line ${index + 1}: $value")
                "tile.height" -> tileHeight = value.toIntOrNull()
                    ?: throw IllegalArgumentException("Invalid tile height on line ${index + 1}: $value")
                else -> throw IllegalArgumentException("Unknown tile map key on line ${index + 1}: $key")
            }
        }

        val mapWidth = width
            ?: throw IllegalArgumentException("Tile map is missing the width header.")
        val mapHeight = height
            ?: throw IllegalArgumentException("Tile map is missing the height header.")
        require(mapWidth > 0 && mapHeight > 0) { "Tile map dimensions must be positive." }

        val tokens = cellText.toString()
            .split(',', ' ', '\t', '\n', '\r')
            .filter { it.isNotBlank() }
        require(tokens.size == mapWidth * mapHeight) {
            "Tile map has ${tokens.size} cells, but width * height is ${mapWidth * mapHeight}."
        }
        val values = IntArray(tokens.size)
        val flips = ByteArray(tokens.size)
        tokens.forEachIndexed { index, token ->
            val parsed = parseCell(token, index)
            values[index] = parsed.first
            flips[index] = parsed.second
        }
        return TileMap(mapWidth, mapHeight, values, tileWidth, tileHeight, flips)
    }

    fun format(map: TileMap): String {
        val flips = map.flips()
        val hasFlips = flips.any { it.toInt() != 0 }
        return buildString {
            append("; FantasyKonsole tile map\n")
            append("version=").append(if (hasFlips) 2 else 1).append('\n')
            append("width=").append(map.width).append('\n')
            append("height=").append(map.height).append('\n')
            append("tile.width=").append(map.tileWidth).append('\n')
            append("tile.height=").append(map.tileHeight).append('\n')
            append("tiles:\n")
            for (y in 0 until map.height) {
                for (x in 0 until map.width) {
                    if (x > 0) append(',')
                    val tile = map[x, y]
                    append(tile)
                    val bits = flips[y * map.width + x].toInt()
                    if (bits and TileMap.FLIP_X != 0) append('x')
                    if (bits and TileMap.FLIP_Y != 0) append('y')
                }
                append('\n')
            }
        }
    }

    private fun parseCell(token: String, index: Int): Pair<Int, Byte> {
        var end = token.length
        var flipX = false
        var flipY = false
        while (end > 0) {
            when (token[end - 1]) {
                'x', 'X' -> {
                    require(!flipX) {
                        "Duplicate horizontal flip marker in tile map value '$token' at cell $index."
                    }
                    flipX = true
                    end--
                }
                'y', 'Y' -> {
                    require(!flipY) {
                        "Duplicate vertical flip marker in tile map value '$token' at cell $index."
                    }
                    flipY = true
                    end--
                }
                else -> break
            }
        }
        val number = token.substring(0, end)
        val tile = number.toIntOrNull()
            ?: throw IllegalArgumentException("Invalid tile map value '$token' at cell $index.")
        require(tile >= TileMap.EMPTY) {
            "Tile map cells must be -1 (empty) or a non-negative tile index."
        }
        require(tile != TileMap.EMPTY || (!flipX && !flipY)) {
            "Empty map cells cannot be flipped (cell $index)."
        }
        val bits = (if (flipX) TileMap.FLIP_X else 0) or (if (flipY) TileMap.FLIP_Y else 0)
        return tile to bits.toByte()
    }
}
