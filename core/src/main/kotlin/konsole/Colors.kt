package konsole

/** Common RGBA8888 colours and helpers. */
@ApiDoc(
    category = "Colors",
    description = "Common RGBA8888 colors and helpers. Colors are stored as 0xRRGGBBAA.",
    example = "graphics.cls(Colors.BLACK)",
)
object Colors {
    @field:ApiDoc(description = "Fully transparent RGBA8888 color.")
    val TRANSPARENT = 0x00000000
    @field:ApiDoc(description = "Opaque black RGBA8888 color.")
    val BLACK = 0xFF000000.toInt()
    @field:ApiDoc(description = "Opaque white RGBA8888 color.")
    val WHITE = 0xFFFFFFFF.toInt()
    @field:ApiDoc(description = "Opaque red RGBA8888 color.")
    val RED = 0xFF0000FF.toInt()
    @field:ApiDoc(description = "Opaque green RGBA8888 color.")
    val GREEN = 0x00FF00FF.toInt()
    @field:ApiDoc(description = "Opaque blue RGBA8888 color.")
    val BLUE = 0x0000FFFF.toInt()
    @field:ApiDoc(description = "Opaque yellow RGBA8888 color.")
    val YELLOW = 0xFFFF00FF.toInt()
    @field:ApiDoc(description = "Opaque cyan RGBA8888 color.")
    val CYAN = 0x00FFFFFF.toInt()
    @field:ApiDoc(description = "Opaque magenta RGBA8888 color.")
    val MAGENTA = 0xFF00FFFF.toInt()
    @field:ApiDoc(description = "Opaque orange RGBA8888 color.")
    val ORANGE = 0xFFA500FF.toInt()
    @field:ApiDoc(description = "Opaque gray RGBA8888 color.")
    val GRAY = 0x808080FF.toInt()
    @field:ApiDoc(description = "Opaque dark gray RGBA8888 color.")
    val DARK_GRAY = 0x404040FF.toInt()
    @field:ApiDoc(description = "Opaque light gray RGBA8888 color.")
    val LIGHT_GRAY = 0xC0C0C0FF.toInt()

    @field:ApiDoc(description = "The 16-color PICO-8 palette in RGBA8888 format.")
    val PICO8_PALETTE = listOf(
        0x000000FF,
        0x1D2B53FF,
        0x7E2553FF,
        0x008751FF,
        0xAB5236FF.toInt(),
        0x5F574FFF,
        0xC2C3C7FF.toInt(),
        0xFFF1E8FF.toInt(),
        0xFF004DFF.toInt(),
        0xFFA300FF.toInt(),
        0xFFEC27FF.toInt(),
        0x00E436FF,
        0x29ADFFFF.toInt(),
        0x83769CFF.toInt(),
        0xFF77A8FF.toInt(),
        0xFFCCAAFF.toInt()
    )

    @ApiDoc(description = "Creates an opaque RGBA8888 color from red, green, and blue channels.", example = "val purple = Colors.rgb(160, 80, 220)")
    fun rgb(red: Int, green: Int, blue: Int): Int = rgba(red, green, blue, 255)

    @ApiDoc(description = "Creates an RGBA8888 color. Each channel is clamped to 0..255.", example = "val translucent = Colors.rgba(255, 80, 20, 128)")
    fun rgba(red: Int, green: Int, blue: Int, alpha: Int = 255): Int =
        (red.coerceIn(0, 255) shl 24) or
            (green.coerceIn(0, 255) shl 16) or
            (blue.coerceIn(0, 255) shl 8) or
            alpha.coerceIn(0, 255)
}
