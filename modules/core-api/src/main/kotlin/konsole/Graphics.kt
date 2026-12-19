package konsole

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Drawing primitives that write pixels into a [Framebuffer] using top-left screen coordinates. */
@ApiDoc(
    category = "Graphics",
    description = "Pixel-art drawing operations available to a game.",
    example = "override fun draw() { graphics.cls(\"BACKGROUND\") }",
)
class Graphics(
    @field:ApiDoc(
        description = "The framebuffer being drawn to.",
        example = "graphics.framebuffer.getPixel(10, 12)",
    )
    val framebuffer: Framebuffer,
    private val spriteSheet: SpriteSheet? = null,
    private val tileMap: TileMap? = null
) {
    @property:ApiDoc(
        description = "The width of the game screen in pixels.",
        example = "graphics.screenWidth",
    )
    val screenWidth: Int
        get() = framebuffer.width

    @property:ApiDoc(
        description = "The height of the game screen in pixels.",
        example = "graphics.screenHeight",
    )
    val screenHeight: Int
        get() = framebuffer.height

    /** Clears the whole screen. */
    @ApiDoc(description = "Clears the whole screen to a project palette color.", example = "graphics.cls(\"BACKGROUND\")")
    fun cls(color: String) {
        framebuffer.clear(color)
    }

    /** Sets a single pixel. */
    @ApiDoc(description = "Sets one pixel to a project palette color.", example = "graphics.dot(10, 12, \"WHITE\")")
    fun dot(x: Int, y: Int, color: String) {
        framebuffer.setPixel(x, y, color)
    }

    /**
     * Draws [text] with its top-left at `(x, y)` using the built-in pixel font
     * and a project palette color.
     *
     * [color] defaults to the `"WHITE"` palette alias. [size] defaults to
     * [TextSize.AUTO], which picks a readable scale for the screen size, while
     * [TextSize.SMALL], [TextSize.MEDIUM], and [TextSize.LARGE] scale relative
     * to the shorter screen edge. Text supports `\n` line breaks, tab stops,
     * and clipping at the screen edges; unsupported characters draw as `?`.
     */
    @ApiDoc(
        description = "Draws text with its top-left at (x, y) in a project palette color, WHITE by default. The optional size defaults to AUTO, which picks a readable scale for the screen resolution; SMALL, MEDIUM, and LARGE scale relative to the shorter screen edge. Supports line breaks and screen-edge clipping; unsupported characters draw as ?.",
        example = "graphics.print(4, 4, \"HELLO\", \"BACKGROUND\", TextSize.SMALL)",
    )
    fun print(
        x: Int,
        y: Int,
        text: String,
        color: String = "WHITE",
        size: TextSize = TextSize.AUTO,
    ) {
        val rgba = Palette.resolve(color)
        val scale = BitmapFont.scaleFor(size, framebuffer.width, framebuffer.height)
        BitmapFont.draw(framebuffer, text, x, y, scale, rgba)
    }

    /** Draws tiles addressed from the sheet's top-left; dimensions are tile counts. */
    @ApiDoc(
        description = "Draws one or more sprite-sheet tiles at pixel position (x, y). Tile coordinates start at the sheet's top-left; optional dimensions are tile counts.",
        example = "graphics.spr(16, 16, 0, 0)",
    )
    fun spr(
        x: Int,
        y: Int,
        tileX: Int,
        tileY: Int,
        widthTiles: Int = 1,
        heightTiles: Int = 1,
        flipX: Boolean = false,
        flipY: Boolean = false
    ) {
        requireNotNull(spriteSheet) { "No sprite sheet was provided to Graphics" }
            .drawTile(framebuffer, tileX, tileY, x, y, widthTiles, heightTiles, flipX, flipY)
    }

    /**
     * Draws the project tile map.
     *
     * `(x, y)` is the top-left pixel of the first map cell, matching [spr].
     * Map row `0` is drawn at `y`, and later rows extend downward.
     * To place the map at the top-left of the screen, use `map(0, 0)`.
     *
     * [tileX] and [tileY] select the first map cell to draw. By default the
     * region runs from that cell to the map's right and bottom edges, so
     * `map(0, 0)` draws the whole map. Pass [widthTiles] and [heightTiles] to
     * draw a smaller region. Cells containing [TileMap.EMPTY] or outside the
     * framebuffer are skipped.
     */
    @ApiDoc(
        description = "Draws the tile map, skipping cells outside the framebuffer. The destination is the top-left of the first map cell, like spr. Row 0 is drawn at y and later rows extend downward. By default the region runs from the source cell to the map edges.",
        example = "graphics.map(0, 0, 4, 1)",
    )
    fun map(
        x: Int,
        y: Int,
        tileX: Int = 0,
        tileY: Int = 0,
        widthTiles: Int = requireTileMap().width - tileX,
        heightTiles: Int = requireTileMap().height - tileY,
    ) {
        val sheet = requireNotNull(spriteSheet) { "No sprite sheet was provided to Graphics" }
        val map = requireTileMap()
        require(tileX >= 0 && tileY >= 0) { "Map source coordinates must be non-negative." }
        require(tileX < map.width && tileY < map.height) {
            "Map source ($tileX, $tileY) is outside the ${map.width}x${map.height} tile map."
        }
        require(widthTiles > 0 && heightTiles > 0) {
            "Map width and height must be positive."
        }
        require(tileX + widthTiles <= map.width && tileY + heightTiles <= map.height) {
            "Map region ($tileX, $tileY) ${widthTiles}x${heightTiles} extends beyond the " +
                "${map.width}x${map.height} tile map."
        }

        val startMapX = ceilDiv(1L - sheet.tileWidth - x, map.tileWidth.toLong())
            .coerceIn(0L, widthTiles.toLong()).toInt()
        val endMapX = ceilDiv(framebuffer.width.toLong() - x, map.tileWidth.toLong())
            .coerceIn(0L, widthTiles.toLong()).toInt()
        val startMapY = ceilDiv(1L - sheet.tileHeight - y, map.tileHeight.toLong())
            .coerceIn(0L, heightTiles.toLong()).toInt()
        val endMapY = ceilDiv(framebuffer.height.toLong() - y, map.tileHeight.toLong())
            .coerceIn(0L, heightTiles.toLong()).toInt()

        for (mapY in startMapY until endMapY) {
            for (mapX in startMapX until endMapX) {
                val tile = map[tileX + mapX, tileY + mapY]
                if (tile == TileMap.EMPTY) continue
                require(tile < sheet.tileCount) {
                    "Map cell (${tileX + mapX}, ${tileY + mapY}) uses tile $tile, " +
                        "but the sprite sheet has ${sheet.tileCount} tiles."
                }
                val mapCellX = tileX + mapX
                val mapCellY = tileY + mapY
                sheet.drawTile(
                    framebuffer,
                    tile % sheet.columns,
                    tile / sheet.columns,
                    x + mapX * map.tileWidth,
                    y + mapY * map.tileHeight,
                    1,
                    1,
                    map.flipXAt(mapCellX, mapCellY),
                    map.flipYAt(mapCellX, mapCellY),
                )
            }
        }
    }

    private fun ceilDiv(value: Long, divisor: Long): Long =
        -Math.floorDiv(-value, divisor)

    /** Returns the tile at map coordinates `(x, y)`, or -1 for an empty or outside cell. */
    @ApiDoc(
        description = "Returns the tile index at a map cell. Empty and outside cells return -1.",
        example = "val tile = graphics.mget(4, 6)",
    )
    fun mget(x: Int, y: Int): Int = requireTileMap()[x, y]

    /** Sets the tile at map coordinates `(x, y)`. Use -1 to clear the cell. */
    @ApiDoc(
        description = "Sets the tile index at a map cell, optionally flipping it horizontally or vertically. Use -1 to clear the cell.",
        example = "graphics.mset(4, 6, 12, flipX = true)",
    )
    fun mset(
        x: Int,
        y: Int,
        tile: Int,
        flipX: Boolean = false,
        flipY: Boolean = false,
    ) {
        requireTileMap().setFlipped(x, y, tile, flipX, flipY)
    }

    /** Returns whether the map cell at `(x, y)` is mirrored horizontally. */
    @ApiDoc(
        description = "Returns whether a map cell is mirrored horizontally. Empty and outside cells return false.",
        example = "if (graphics.mflipX(4, 6)) { ... }",
    )
    fun mflipX(x: Int, y: Int): Boolean = requireTileMap().flipXAt(x, y)

    /** Returns whether the map cell at `(x, y)` is mirrored vertically. */
    @ApiDoc(
        description = "Returns whether a map cell is mirrored vertically. Empty and outside cells return false.",
        example = "if (graphics.mflipY(4, 6)) { ... }",
    )
    fun mflipY(x: Int, y: Int): Boolean = requireTileMap().flipYAt(x, y)

    /**
     * Returns whether sprite-sheet tile [tileIndex] has [flag].
     *
     * Empty map cells (`-1`) have no flags. Unknown flag names fail with the
     * list of flags defined by the project.
     */
    @ApiDoc(
        description = "Returns whether a sprite-sheet tile has a named flag. Empty cells (-1) have no flags.",
        example = "if (graphics.fget(tile, \"SOLID\")) { ... }",
    )
    fun fget(tileIndex: Int, flag: String): Boolean = TileFlags.get(tileIndex, flag)

    /** Enables or disables a named flag on sprite-sheet tile [tileIndex]. */
    @ApiDoc(
        description = "Enables or disables a named flag on a sprite-sheet tile.",
        example = "graphics.fset(12, \"SOLID\", true)",
    )
    fun fset(tileIndex: Int, flag: String, value: Boolean) {
        val sheet = requireNotNull(spriteSheet) { "No sprite sheet was provided to Graphics" }
        require(tileIndex in 0 until sheet.tileCount) {
            "Tile index $tileIndex is outside the sprite sheet (${sheet.tileCount} tiles)."
        }
        TileFlags.set(tileIndex, flag, value)
    }

    /**
     * Returns whether sprite-sheet tile [tileIndex] has [flag].
     *
     * This is a named alias of [fget] for game code that reads the flag from a
     * tile index instead of working in map pixels.
     */
    @ApiDoc(
        description = "Returns whether a sprite-sheet tile has a named flag. Alias of fget for tile-based checks.",
        example = "if (graphics.getFlagTile(tile, \"SOLID\")) { ... }",
    )
    fun getFlagTile(tileIndex: Int, flag: String): Boolean = fget(tileIndex, flag)

    /**
     * Returns whether the map tile containing map pixel `(x, y)` has [flag].
     *
     * `(x, y)` uses map pixel coordinates: `(0, 0)` is the top-left pixel of
     * map cell `(0, 0)`, and later rows extend downward. The cell is found with
     * the map's tile size, then its sprite-sheet tile is checked. Empty cells
     * and out-of-map pixels return `false`; unknown flag names fail with the
     * list of flags defined by the project.
     */
    @ApiDoc(
        description = "Returns whether the map tile at a map pixel has a named flag. Use pixel coordinates with (0,0) at the top-left of the map.",
        example = "if (graphics.getFlagPixel(playerX, playerY, \"SOLID\")) { ... }",
    )
    fun getFlagPixel(x: Int, y: Int, flag: String): Boolean {
        val map = requireTileMap()
        val cellX = Math.floorDiv(x, map.tileWidth)
        val cellY = Math.floorDiv(y, map.tileHeight)
        return TileFlags.get(map[cellX, cellY], flag)
    }

    private fun requireTileMap(): TileMap =
        requireNotNull(tileMap) { "No tile map was provided to Graphics" }

    /** Draws a one-pixel-wide line from `(x0, y0)` to `(x1, y1)`. */
    @ApiDoc(description = "Draws a one-pixel-wide line between two points.", example = "graphics.line(2, 2, 20, 12, \"WHITE\")")
    fun line(x0: Int, y0: Int, x1: Int, y1: Int, color: String) {
        val rgba = Palette.resolve(color)
        var x = x0
        var y = y0
        val dx = abs(x1 - x0)
        val dy = -abs(y1 - y0)
        val stepX = if (x0 < x1) 1 else -1
        val stepY = if (y0 < y1) 1 else -1
        var error = dx + dy

        while (true) {
            framebuffer.setPixelRgba(x, y, rgba)
            if (x == x1 && y == y1) break
            val doubledError = 2 * error
            if (doubledError >= dy) {
                error += dy
                x += stepX
            }
            if (doubledError <= dx) {
                error += dx
                y += stepY
            }
        }
    }

    /** Draws a filled circle with an integer radius. */
    @ApiDoc(description = "Draws a filled circle with an integer radius.", example = "graphics.circle(32, 32, 8, \"PLAYER\")")
    fun circle(x: Int, y: Int, radius: Int, color: String) {
        if (radius < 0) return
        val rgba = Palette.resolve(color)

        var px = radius
        var py = 0
        var error = 1 - radius

        while (px >= py) {
            for (dx in -px..px) {
                framebuffer.setPixelRgba(x + dx, y + py, rgba)
                framebuffer.setPixelRgba(x + dx, y - py, rgba)
            }

            for (dx in -py..py) {
                framebuffer.setPixelRgba(x + dx, y + px, rgba)
                framebuffer.setPixelRgba(x + dx, y - px, rgba)
            }

            py++

            if (error < 0) {
                error += 2 * py + 1
            } else {
                px--
                error += 2 * (py - px) + 1
            }
        }
    }

    /** Draws a filled circle with a fractional radius. */
    @ApiDoc(description = "Draws a filled circle with a fractional radius.", example = "graphics.circle(32, 32, 8.5f, \"PLAYER\")")
    fun circle(cx: Int, cy: Int, radius: Float, color: String) {
        if (radius < 0f) return
        val rgba = Palette.resolve(color)

        val radiusSquared = radius * radius
        val xStart = max(0, floor(cx - radius).toInt())
        val xEnd = min(framebuffer.width - 1, ceil(cx + radius).toInt())
        val yStart = max(0, floor(cy - radius).toInt())
        val yEnd = min(framebuffer.height - 1, ceil(cy + radius).toInt())
        if (xStart > xEnd || yStart > yEnd) return

        for (y in yStart..yEnd) {
            val dy = y - cy
            for (x in xStart..xEnd) {
                val dx = x - cx
                if (dx * dx + dy * dy <= radiusSquared) {
                    framebuffer.setPixelRgba(x, y, rgba)
                }
            }
        }
    }

    /** Draws a filled rectangle. Both corners are inclusive. */
    @ApiDoc(description = "Draws a filled rectangle. Both corners are inclusive.", example = "graphics.rect(4, 4, 20, 12, \"GREEN\")")
    fun rect(x1: Int, y1: Int, x2: Int, y2: Int, color: String) {
        fillRect(x1, y1, x2, y2, color)
    }

    /**
     * Draws a rectangle with an optional fill.
     *
     * Both corners are inclusive. Coordinates may be supplied in any order;
     * the rectangle is normalised internally and clipped to the screen.
     */
    @ApiDoc(description = "Draws a rectangle with an outline and optional fill. Both corners are inclusive.", example = "graphics.rect(4, 4, 20, 12, \"WHITE\", \"GREEN\")")
    fun rect(
        x1: Int,
        y1: Int,
        x2: Int,
        y2: Int,
        outline: String,
        fill: String?
    ) {
        val outlineColor = Palette.resolve(outline)
        val fillColor = fill?.let(Palette::resolve)
        val left = min(x1, x2)
        val right = max(x1, x2)
        val bottom = min(y1, y2)
        val top = max(y1, y2)

        val xStart = max(0, left)
        val xEnd = min(framebuffer.width - 1, right)
        val yStart = max(0, bottom)
        val yEnd = min(framebuffer.height - 1, top)
        if (xStart > xEnd || yStart > yEnd) return

        if (fillColor != null) {
            for (y in yStart..yEnd) {
                for (x in xStart..xEnd) {
                    framebuffer.setPixelRgba(x, y, fillColor)
                }
            }
        }

        for (x in xStart..xEnd) {
            framebuffer.setPixelRgba(x, bottom, outlineColor)
            framebuffer.setPixelRgba(x, top, outlineColor)
        }
        for (y in yStart..yEnd) {
            framebuffer.setPixelRgba(left, y, outlineColor)
            framebuffer.setPixelRgba(right, y, outlineColor)
        }
    }

    /** Draws a filled rectangle. Both corners are inclusive. */
    @ApiDoc(description = "Draws a filled rectangle. Both corners are inclusive.", example = "graphics.fillRect(4, 4, 20, 12, \"GREEN\")")
    fun fillRect(x1: Int, y1: Int, x2: Int, y2: Int, color: String) {
        val rgba = Palette.resolve(color)
        val left = min(x1, x2)
        val right = max(x1, x2)
        val bottom = min(y1, y2)
        val top = max(y1, y2)

        val xStart = max(0, left)
        val xEnd = min(framebuffer.width - 1, right)
        val yStart = max(0, bottom)
        val yEnd = min(framebuffer.height - 1, top)
        if (xStart > xEnd || yStart > yEnd) return

        for (y in yStart..yEnd) {
            for (x in xStart..xEnd) {
                framebuffer.setPixelRgba(x, y, rgba)
            }
        }
    }
}
