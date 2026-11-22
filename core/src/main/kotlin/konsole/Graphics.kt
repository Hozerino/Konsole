package konsole

class Graphics(
    val framebuffer: Framebuffer
) {
    fun cls(color: Int) {
        framebuffer.clear(color)
    }

    fun dot(x: Int, y: Int, color: Int) {
        framebuffer.setPixel(x, y, color)
    }

    fun circle(x: Int, y: Int, radius: Int, color: Int) {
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

    fun rect(
        x1: Int,
        y1: Int,
        x2: Int,
        y2: Int,
        color: Int
    ) {
        val left = minOf(x1, x2)
        val right = maxOf(x1, x2)
        val bottom = minOf(y1, y2)
        val top = maxOf(y1, y2)

        for (y in bottom..top) {
            for (x in left..right) {
                framebuffer.setPixel(x, y, color)
            }
        }
    }
}
