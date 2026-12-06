package konsole

/** Fixed colors and palette aliases for engine tests. Game code uses the project palette instead. */
internal object TestColors {
    val BLACK = 0x000000FF
    val WHITE = 0xFFFFFFFF.toInt()
    val RED = 0xFF0000FF.toInt()
    val GREEN = 0x00FF00FF
    val BLUE = 0x0000FFFF
    val YELLOW = 0xFFFF00FF.toInt()
    val CYAN = 0x00FFFFFF
    val MAGENTA = 0xFF00FFFF.toInt()
    val ORANGE = 0xFFA500FF.toInt()
    val GRAY = 0x808080FF.toInt()
    val DARK_GRAY = 0x404040FF
    val LIGHT_GRAY = 0xC0C0C0FF.toInt()

    fun installPalette() {
        Palette.load(
            listOf(
                PaletteEntry("BLACK", BLACK),
                PaletteEntry("WHITE", WHITE),
                PaletteEntry("RED", RED),
                PaletteEntry("GREEN", GREEN),
                PaletteEntry("BLUE", BLUE),
                PaletteEntry("YELLOW", YELLOW),
                PaletteEntry("CYAN", CYAN),
                PaletteEntry("MAGENTA", MAGENTA),
                PaletteEntry("ORANGE", ORANGE),
                PaletteEntry("GRAY", GRAY),
                PaletteEntry("DARK_GRAY", DARK_GRAY),
                PaletteEntry("LIGHT_GRAY", LIGHT_GRAY),
            ),
        )
    }
}
