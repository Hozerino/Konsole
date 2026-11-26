package konsole

/**
 * Pixel data for a sprite sheet. Sprite indices count left-to-right, then
 * top-to-bottom, while pixel and screen coordinates use a bottom-left origin.
 */
class SpriteSheet(
    val width: Int,
    val height: Int,
    pixels: IntArray,
    val tileWidth: Int = 8,
    val tileHeight: Int = 8
) {
    private val pixels = pixels.copyOf()

    init {
        require(width > 0) { "width must be positive" }
        require(height > 0) { "height must be positive" }
        require(tileWidth > 0) { "tileWidth must be positive" }
        require(tileHeight > 0) { "tileHeight must be positive" }
        require(width % tileWidth == 0) { "width must be a multiple of tileWidth" }
        require(height % tileHeight == 0) { "height must be a multiple of tileHeight" }
        require(pixels.size == width * height) { "pixels must contain width * height values" }
    }

    val columns: Int
        get() = width / tileWidth

    val rows: Int
        get() = height / tileHeight

    /**
     * Draws a sprite, or a rectangular block of adjacent sprites, at `(x, y)`.
     * Transparent source pixels leave the destination unchanged.
     */
    fun draw(
        framebuffer: Framebuffer,
        index: Int,
        x: Int,
        y: Int,
        spriteWidth: Int = 1,
        spriteHeight: Int = 1,
        flipX: Boolean = false,
        flipY: Boolean = false
    ) {
        require(index in 0 until columns * rows) { "sprite index is outside the sheet" }
        require(spriteWidth > 0) { "spriteWidth must be positive" }
        require(spriteHeight > 0) { "spriteHeight must be positive" }

        val column = index % columns
        val row = index / columns
        require(column + spriteWidth <= columns && row + spriteHeight <= rows) {
            "sprite region extends beyond the sheet"
        }

        val pixelWidth = spriteWidth * tileWidth
        val pixelHeight = spriteHeight * tileHeight
        val sourceX = column * tileWidth
        val sourceY = height - (row + spriteHeight) * tileHeight

        for (dy in 0 until pixelHeight) {
            val sourceDy = if (flipY) pixelHeight - 1 - dy else dy
            for (dx in 0 until pixelWidth) {
                val sourceDx = if (flipX) pixelWidth - 1 - dx else dx
                val color = pixels[(sourceY + sourceDy) * width + sourceX + sourceDx]
                if (color and 0xff != 0) {
                    framebuffer.setPixel(x + dx, y + dy, color)
                }
            }
        }
    }
}
