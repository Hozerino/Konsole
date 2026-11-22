package konsole

/** Common RGBA8888 colours and helpers. */
object Colors {
    val TRANSPARENT = 0x00000000
    val BLACK = 0xFF000000.toInt()
    val WHITE = 0xFFFFFFFF.toInt()
    val RED = 0xFF0000FF.toInt()
    val GREEN = 0x00FF00FF.toInt()
    val BLUE = 0x0000FFFF.toInt()
    val YELLOW = 0xFFFF00FF.toInt()
    val CYAN = 0x00FFFFFF.toInt()
    val MAGENTA = 0xFF00FFFF.toInt()
    val ORANGE = 0xFFA500FF.toInt()
    val GRAY = 0x808080FF.toInt()
    val DARK_GRAY = 0x404040FF.toInt()
    val LIGHT_GRAY = 0xC0C0C0FF.toInt()

    fun rgb(red: Int, green: Int, blue: Int): Int = rgba(red, green, blue, 255)

    fun rgba(red: Int, green: Int, blue: Int, alpha: Int = 255): Int =
        (red.coerceIn(0, 255) shl 24) or
            (green.coerceIn(0, 255) shl 16) or
            (blue.coerceIn(0, 255) shl 8) or
            alpha.coerceIn(0, 255)
}
