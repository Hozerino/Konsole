package konsole

/**
 * A mutable tile map. Coordinates are tile coordinates with `(0, 0)` at the
 * top-left, matching [SpriteSheet] tile addressing. Empty cells contain
 * [EMPTY] (`-1`); tile index `0` is a real tile.
 *
 * The map is intentionally independent from the spritesheet: it stores tile
 * indices, while the spritesheet owns the pixels and the map editor owns the
 * named flags attached to those tiles.
 */
@ApiDoc(
    category = "TileMap",
    description = "A mutable tile map. Cells contain a sprite-sheet tile index, or -1 for an empty cell.",
    example = "val map = TileMap(24, 24, IntArray(24 * 24) { -1 })",
)
class TileMap(
    val width: Int,
    val height: Int,
    tiles: IntArray,
    val tileWidth: Int = 8,
    val tileHeight: Int = 8,
) {
    private val cells = tiles.copyOf()

    init {
        require(width > 0) { "width must be positive" }
        require(height > 0) { "height must be positive" }
        require(tileWidth > 0) { "tileWidth must be positive" }
        require(tileHeight > 0) { "tileHeight must be positive" }
        require(cells.size == width * height) { "tiles must contain width * height values" }
        require(cells.all { it >= EMPTY }) {
            "Map cells must be -1 (empty) or a non-negative tile index"
        }
    }

    /** Returns the tile at `(x, y)`, or [EMPTY] when the cell is outside the map. */
    operator fun get(x: Int, y: Int): Int {
        if (x !in 0 until width || y !in 0 until height) return EMPTY
        return cells[y * width + x]
    }

    /** Sets one cell. Coordinates outside the map are ignored. */
    operator fun set(x: Int, y: Int, tile: Int) {
        require(tile >= EMPTY) { "tile must be -1 (empty) or a non-negative tile index" }
        if (x !in 0 until width || y !in 0 until height) return
        cells[y * width + x] = tile
    }

    /** Returns a copy of the map cells in row-major order. */
    fun tiles(): IntArray = cells.copyOf()

    /** Fills every cell with [tile]. */
    fun fill(tile: Int) {
        require(tile >= EMPTY) { "tile must be -1 (empty) or a non-negative tile index" }
        cells.fill(tile)
    }

    companion object {
        /** The value used by empty map cells. */
        const val EMPTY: Int = -1
    }
}

/**
 * Reads and writes project tile maps. The text format is a small header
 * followed by row-major cells:
 *
 * ```text
 * version=1
 * width=24
 * height=24
 * tile.width=8
 * tile.height=8
 * tiles:
 * -1,-1,0,1
 * ```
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
                "version" -> Unit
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

        val values = cellText.toString()
            .split(',', ' ', '\t', '\n', '\r')
            .filter { it.isNotBlank() }
            .mapIndexed { index, value ->
                value.toIntOrNull()
                    ?: throw IllegalArgumentException("Invalid tile map value '${value}' at cell $index.")
            }
        require(values.size == mapWidth * mapHeight) {
            "Tile map has ${values.size} cells, but width * height is ${mapWidth * mapHeight}."
        }
        require(values.all { it >= TileMap.EMPTY }) {
            "Tile map cells must be -1 (empty) or a non-negative tile index."
        }
        return TileMap(mapWidth, mapHeight, values.toIntArray(), tileWidth, tileHeight)
    }

    fun format(map: TileMap): String = buildString {
        append("; FantasyKonsole tile map\n")
        append("version=1\n")
        append("width=").append(map.width).append('\n')
        append("height=").append(map.height).append('\n')
        append("tile.width=").append(map.tileWidth).append('\n')
        append("tile.height=").append(map.tileHeight).append('\n')
        append("tiles:\n")
        for (y in 0 until map.height) {
            for (x in 0 until map.width) {
                if (x > 0) append(',')
                append(map[x, y])
            }
            append('\n')
        }
    }
}
