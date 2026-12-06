package konsole

import java.nio.IntBuffer

/**
 * A low-resolution RGBA8888 pixel matrix.
 *
 * `(0, 0)` is the bottom-left pixel and `y` grows upwards, matching libGDX's
 * coordinate system. This class has no libGDX dependency.
 */
@ApiDoc(
    category = "Framebuffer",
    description = "A low-resolution RGBA8888 pixel matrix. Coordinates start at the bottom-left.",
    example = "val framebuffer = Framebuffer(128, 128)",
)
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

    @ApiDoc(description = "Fills the framebuffer with a project palette color.", example = "graphics.framebuffer.clear(\"BLACK\")")
    fun clear(color: String) {
        clearRgba(Palette.resolve(color))
    }

    @ApiDoc(
        description = "Sets one pixel to a project palette color. Coordinates outside the framebuffer are ignored.",
        example = "graphics.framebuffer.setPixel(4, 8, \"WHITE\")",
    )
    fun setPixel(x: Int, y: Int, color: String) {
        setPixelRgba(x, y, Palette.resolve(color))
    }

    internal fun clearRgba(color: Int) {
        pixels.fill(color)
        revision++
    }

    internal fun setPixelRgba(x: Int, y: Int, color: Int) {
        if (x !in 0 until width || y !in 0 until height)
            return

        val index = y * width + x
        if (pixels[index] != color) {
            pixels[index] = color
            revision++
        }
    }

    @ApiDoc(description = "Returns a pixel color, or transparent for coordinates outside the framebuffer.", example = "val color = graphics.framebuffer.getPixel(4, 8)")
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
