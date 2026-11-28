package konsole

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Drawing primitives that write pixels into a [Framebuffer]. */
class Graphics(
    val framebuffer: Framebuffer,
    private val spriteSheet: SpriteSheet? = null
) {
    /** Clears the whole screen. */
    fun cls(color: Int) {
        framebuffer.clear(color)
    }

    /** Sets a single pixel. */
    fun dot(x: Int, y: Int, color: Int) {
        framebuffer.setPixel(x, y, color)
    }

    /**
     * Draws a pixel region from the sheet. Source coordinates use a top-left
     * origin; the destination `(x, y)` uses framebuffer pixel coordinates.
     */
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
    fun sprTile(
        tileX: Int,
        tileY: Int,
        x: Int,
        y: Int,
        width: Int = 1,
        height: Int = 1,
        flipX: Boolean = false,
        flipY: Boolean = false
    ) {
        requireNotNull(spriteSheet) { "No sprite sheet was provided to Graphics" }
            .drawTile(framebuffer, tileX, tileY, x, y, width, height, flipX, flipY)
    }

    /** Draws a one-pixel-wide line from `(x0, y0)` to `(x1, y1)`. */
    fun line(x0: Int, y0: Int, x1: Int, y1: Int, color: Int) {
        var x = x0
        var y = y0
        val dx = abs(x1 - x0)
        val dy = -abs(y1 - y0)
        val stepX = if (x0 < x1) 1 else -1
        val stepY = if (y0 < y1) 1 else -1
        var error = dx + dy

        while (true) {
            dot(x, y, color)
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
    fun circle(x: Int, y: Int, radius: Int, color: Int) {
        if (radius < 0) return

        var px = radius
        var py = 0
        var error = 1 - radius

        while (px >= py) {
            for (dx in -px..px) {
                framebuffer.setPixel(x + dx, y + py, color)
                framebuffer.setPixel(x + dx, y - py, color)
            }

            for (dx in -py..py) {
                framebuffer.setPixel(x + dx, y + px, color)
                framebuffer.setPixel(x + dx, y - px, color)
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
    fun circle(cx: Int, cy: Int, radius: Float, color: Int) {
        if (radius < 0f) return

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
                    framebuffer.setPixel(x, y, color)
                }
            }
        }
    }

    /** Draws a filled rectangle. Both corners are inclusive. */
    fun rect(x1: Int, y1: Int, x2: Int, y2: Int, color: Int) {
        fillRect(x1, y1, x2, y2, color)
    }

    /**
     * Draws a rectangle with an optional fill.
     *
     * Both corners are inclusive. Coordinates may be supplied in any order;
     * the rectangle is normalised internally and clipped to the screen.
     */
    fun rect(
        x1: Int,
        y1: Int,
        x2: Int,
        y2: Int,
        outline: Int,
        fill: Int?
    ) {
        val left = min(x1, x2)
        val right = max(x1, x2)
        val bottom = min(y1, y2)
        val top = max(y1, y2)

        val xStart = max(0, left)
        val xEnd = min(framebuffer.width - 1, right)
        val yStart = max(0, bottom)
        val yEnd = min(framebuffer.height - 1, top)
        if (xStart > xEnd || yStart > yEnd) return

        if (fill != null) {
            for (y in yStart..yEnd) {
                for (x in xStart..xEnd) {
                    framebuffer.setPixel(x, y, fill)
                }
            }
        }

        for (x in xStart..xEnd) {
            dot(x, bottom, outline)
            dot(x, top, outline)
        }
        for (y in yStart..yEnd) {
            dot(left, y, outline)
            dot(right, y, outline)
        }
    }

    /** Draws a filled rectangle. Both corners are inclusive. */
    fun fillRect(x1: Int, y1: Int, x2: Int, y2: Int, color: Int) {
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
                framebuffer.setPixel(x, y, color)
            }
        }
    }
}
