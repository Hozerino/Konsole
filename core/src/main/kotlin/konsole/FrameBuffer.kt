package konsole

class Framebuffer(
    val width: Int,
    val height: Int
) {
    private val pixels = IntArray(width * height)

    fun clear(color: Int) {
        pixels.fill(color)
    }

    fun setPixel(x: Int, y: Int, color: Int) {
        if (x !in 0 until width || y !in 0 until height)
            return

        pixels[y * width + x] = color
    }

    fun getPixel(x: Int, y: Int): Int {
        if (x !in 0 until width || y !in 0 until height)
            return 0

        return pixels[y * width + x]
    }

    fun getPixels(): IntArray = pixels
}
