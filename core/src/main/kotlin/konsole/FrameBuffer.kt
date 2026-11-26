package konsole

import java.nio.IntBuffer

/**
 * A low-resolution RGBA8888 pixel matrix.
 *
 * `(0, 0)` is the bottom-left pixel and `y` grows upwards, matching libGDX's
 * coordinate system. This class has no libGDX dependency.
 */
class Framebuffer(
    val width: Int,
    val height: Int
) {
    init {
        require(width > 0) { "width must be positive" }
        require(height > 0) { "height must be positive" }
    }

    private val pixels = IntArray(width * height) { Colors.TRANSPARENT }

    /**
     * Incremented whenever a pixel changes. Renderers can compare this against
     * the revision they last uploaded and skip unnecessary texture uploads.
     */
    var revision: Long = 0L
        private set

    fun clear(color: Int) {
        pixels.fill(color)
        revision++
    }

    fun setPixel(x: Int, y: Int, color: Int) {
        if (x !in 0 until width || y !in 0 until height)
            return

        val index = y * width + x
        if (pixels[index] != color) {
            pixels[index] = color
            revision++
        }
    }

    fun getPixel(x: Int, y: Int): Int {
        if (x !in 0 until width || y !in 0 until height)
            return Colors.TRANSPARENT

        return pixels[y * width + x]
    }

    fun getPixels(): IntArray = pixels

    /**
     * Copies the matrix into [target] as RGBA8888 ints.
     *
     * When [flipVertically] is true (the default), the top row of the screen is
     * written first. This is the layout expected by libGDX's Pixmap/Texture
     * pipeline, which treats the first row as the top of the image.
     */
    fun writeTo(target: IntBuffer, flipVertically: Boolean = true) {
        // escreve a top row of the screen primeiro, q eh o q o libgdx prefere
        if (!flipVertically) {
            target.put(pixels)
            return
        }

        for (y in 0 until height) {
            target.put(pixels, (height - 1 - y) * width, width)
        }
    }
}
