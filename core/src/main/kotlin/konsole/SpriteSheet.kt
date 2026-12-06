package konsole

/**
 * Pixel data for a sprite sheet. Sprite indices count left-to-right, then
 * top-to-bottom, while pixel and screen coordinates use a bottom-left origin.
 */
@ApiDoc(
    category = "SpriteSheet",
    description = "Immutable pixel data for a sprite sheet, divided into tiles.",
    example = "val sheet = SpriteSheet(128, 128, pixelData)",
)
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
     * Draws a rectangular pixel region. Source coordinates use a top-left
     * origin; destination coordinates use the framebuffer's bottom-left origin.
     * Transparent source pixels leave the destination unchanged.
     */
    @ApiDoc(
        description = "Draws a pixel region from the sheet. Source coordinates start at the top-left.",
        example = "sheet.drawRegion(framebuffer, 0, 0, 16, 16, 8, 8)",
    )
    fun drawRegion(
        framebuffer: Framebuffer,
        sourceX: Int,
        sourceY: Int,
        x: Int,
        y: Int,
        width: Int,
        height: Int,
        flipX: Boolean = false,
        flipY: Boolean = false
    ) {
        require(width > 0) { "width must be positive" }
        require(height > 0) { "height must be positive" }
        require(sourceX >= 0 && sourceX <= this.width - width) {
            "source region extends beyond the sheet horizontally"
        }
        require(sourceY >= 0 && sourceY <= this.height - height) {
            "source region extends beyond the sheet vertically"
        }

        val sourceBottom = this.height - sourceY - height
        for (dy in 0 until height) {
            val sourceDy = if (flipY) height - 1 - dy else dy
            for (dx in 0 until width) {
                val sourceDx = if (flipX) width - 1 - dx else dx
                val color = pixels[(sourceBottom + sourceDy) * this.width + sourceX + sourceDx]
                if (color and 0xff != 0) {
                    framebuffer.setPixelRgba(x + dx, y + dy, color)
                }
            }
        }
    }

    /**
     * Draws a rectangular group of tiles addressed from the sheet's top-left.
     * Width and height are tile counts; use [drawRegion] for pixel dimensions.
     */
    @ApiDoc(
        description = "Draws a rectangular group of tiles from the sheet.",
        example = "sheet.drawTile(framebuffer, 0, 0, 16, 16)",
    )
    fun drawTile(
        framebuffer: Framebuffer,
        tileX: Int,
        tileY: Int,
        x: Int,
        y: Int,
        tileWidth: Int = 1,
        tileHeight: Int = 1,
        flipX: Boolean = false,
        flipY: Boolean = false
    ) {
        require(tileX >= 0 && tileX < columns) { "tileX is outside the sheet" }
        require(tileY >= 0 && tileY < rows) { "tileY is outside the sheet" }
        require(tileWidth > 0) { "tileWidth must be positive" }
        require(tileHeight > 0) { "tileHeight must be positive" }
        require(tileWidth <= columns - tileX && tileHeight <= rows - tileY) {
            "tile region extends beyond the sheet"
        }
        drawRegion(
            framebuffer,
            tileX * this.tileWidth,
            tileY * this.tileHeight,
            x,
            y,
            tileWidth * this.tileWidth,
            tileHeight * this.tileHeight,
            flipX,
            flipY
        )
    }

    /** Compatibility helper for code that addresses sprites by row-major index. */
    @Deprecated("Use drawRegion with pixel coordinates or drawTile with tile coordinates")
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
        val tileX = index % columns
        val tileY = index / columns
        drawTile(framebuffer, tileX, tileY, x, y, spriteWidth, spriteHeight, flipX, flipY)
    }
}
