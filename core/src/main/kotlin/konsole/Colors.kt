package konsole

/**
 * Low-level RGBA8888 helpers. Game colors come from the project palette and are
 * passed to drawing methods as strings, for example `graphics.cls("BACKGROUND")`.
 */
@ApiDoc(
    category = "Colors",
    description = "Low-level RGBA8888 helpers. Drawing methods take project palette aliases as strings, such as \"BACKGROUND\".",
    example = "val pixel = graphics.framebuffer.getPixel(4, 8)\nif (pixel == Colors.TRANSPARENT) { ... }",
)
object Colors {
    @field:ApiDoc(description = "Fully transparent RGBA8888 color, useful when comparing framebuffer pixels.")
    val TRANSPARENT = 0x00000000

    @ApiDoc(description = "Creates an opaque RGBA8888 color from red, green, and blue channels.", example = "val purple = Colors.rgb(160, 80, 220)")
    fun rgb(red: Int, green: Int, blue: Int): Int = rgba(red, green, blue, 255)

    @ApiDoc(description = "Creates an RGBA8888 color. Each channel is clamped to 0..255.", example = "val translucent = Colors.rgba(255, 80, 20, 128)")
    fun rgba(red: Int, green: Int, blue: Int, alpha: Int = 255): Int =
        (red.coerceIn(0, 255) shl 24) or
            (green.coerceIn(0, 255) shl 16) or
            (blue.coerceIn(0, 255) shl 8) or
            alpha.coerceIn(0, 255)
}
