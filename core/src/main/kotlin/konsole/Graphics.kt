package konsole

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Drawing primitives that write pixels into a [Framebuffer]. */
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
    private val spriteSheet: SpriteSheet? = null
) {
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
     * Draws a pixel region from the sheet. Source coordinates use a top-left
     * origin; the destination `(x, y)` uses framebuffer pixel coordinates.
     */
    @ApiDoc(
        description = "Draws a pixel region from the sprite sheet. Source coordinates start at the sheet's top-left.",
        example = "graphics.spr(0, 0, 16, 16)",
    )
    fun spr(
        sourceX: Int,
        sourceY: Int,
        x: Int,
        y: Int,
        width: Int = 8,
        height: Int = 8,
        flipX: Boolean = false,
        flipY: Boolean = false
    ) {
        requireNotNull(spriteSheet) { "No sprite sheet was provided to Graphics" }
            .drawRegion(framebuffer, sourceX, sourceY, x, y, width, height, flipX, flipY)
    }

    /** Draws tiles addressed from the sheet's top-left; dimensions are tile counts. */
    @ApiDoc(
        description = "Draws one or more tiles from the sprite sheet using tile coordinates.",
        example = "graphics.sprTile(0, 0, 16, 16)",
    )
    fun sprTile(
        tileX: Int,
        tileY: Int,
        x: Int,
        y: Int,
        widthTiles: Int = 1,
        heightTiles: Int = 1,
        flipX: Boolean = false,
        flipY: Boolean = false
    ) {
        requireNotNull(spriteSheet) { "No sprite sheet was provided to Graphics" }
            .drawTile(framebuffer, tileX, tileY, x, y, widthTiles, heightTiles, flipX, flipY)
    }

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
