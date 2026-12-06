package konsole

import java.util.Locale

/**
 * One project palette entry. [alias] is the string name game code passes to
 * drawing methods, and [color] is the RGBA8888 value. Palette colors added from
 * the spritesheet may start without an alias.
 */
data class PaletteEntry(
    val alias: String = "",
    val color: Int = 0,
)

/**
 * Reads and writes project palettes. Each line is either `ALIAS=RRGGBBAA` or a
 * bare `RRGGBBAA` color for backwards compatibility. Blank lines and lines
 * starting with `//` or `;` are ignored.
 */
object PaletteFormat {
    /** The default PICO-8-inspired palette used by new projects. */
    val DEFAULT: List<PaletteEntry> = listOf(
        PaletteEntry("BACKGROUND", 0x000000FF),
        PaletteEntry("BLACK", 0x000000FF),
        PaletteEntry("DARK_BLUE", 0x1D2B53FF),
        PaletteEntry("DARK_PURPLE", 0x7E2553FF),
        PaletteEntry("DARK_GREEN", 0x008751FF),
        PaletteEntry("BROWN", 0xAB5236FF.toInt()),
        PaletteEntry("DARK_GRAY", 0x5F574FFF),
        PaletteEntry("LIGHT_GRAY", 0xC2C3C7FF.toInt()),
        PaletteEntry("WHITE", 0xFFF1E8FF.toInt()),
        PaletteEntry("RED", 0xFF004DFF.toInt()),
        PaletteEntry("ORANGE", 0xFFA300FF.toInt()),
        PaletteEntry("YELLOW", 0xFFEC27FF.toInt()),
        PaletteEntry("GREEN", 0x00E436FF),
        PaletteEntry("BLUE", 0x29ADFFFF.toInt()),
        PaletteEntry("LAVENDER", 0x83769CFF.toInt()),
        PaletteEntry("PINK", 0xFF77A8FF.toInt()),
        PaletteEntry("PEACH", 0xFFCCAAFF.toInt()),
    )

    fun parse(text: String): List<PaletteEntry> {
        val entries = mutableListOf<PaletteEntry>()
        text.lineSequence().forEachIndexed { index, raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("//") || line.startsWith(";")) {
                return@forEachIndexed
            }
            val separator = line.indexOf('=')
            val alias = if (separator >= 0) line.substring(0, separator).trim() else ""
            val colorText = if (separator >= 0) line.substring(separator + 1).trim() else line
            if (alias.isEmpty() && colorText.startsWith("#") && parseColor(colorText) == null) {
                // A plain # line without a valid color is treated as a comment.
                return@forEachIndexed
            }
            val color = parseColor(colorText)
                ?: throw IllegalArgumentException("Invalid palette color on line ${index + 1}: $colorText")
            entries += PaletteEntry(alias = alias, color = color)
        }
        return entries
    }

    fun format(entries: List<PaletteEntry>): String = buildString {
        entries.forEach { entry ->
            append(entry.alias.trim()).append('=').append(hex(entry.color)).append('\n')
        }
    }

    fun parseColor(input: String): Int? {
        val value = input.trim().removePrefix("#").removePrefix("0x").removePrefix("0X")
        if ((value.length != 6 && value.length != 8) ||
            value.any { it.digitToIntOrNull(16) == null }
        ) {
            return null
        }
        return (if (value.length == 6) "${value}FF" else value).toLongOrNull(16)?.toInt()
    }

    fun hex(color: Int): String = String.format(Locale.ROOT, "%08X", color)

    /**
     * Legacy palette files stored bare colors without names. When no entry is
     * named, assign the default alias for each known color and generated names
     * for the rest so existing projects remain usable in code.
     */
    fun restoreLegacyAliases(entries: List<PaletteEntry>): List<PaletteEntry> {
        if (entries.isEmpty() || entries.any { it.alias.isNotBlank() }) return entries
        val used = mutableSetOf<String>()
        val defaultsByColor = DEFAULT.groupBy { it.color }
        var next = 1
        return entries.map { entry ->
            val alias = defaultsByColor[entry.color]
                ?.asSequence()
                ?.map { it.alias }
                ?.firstOrNull { it !in used }
                ?: run {
                    var candidate: String
                    do {
                        candidate = "COLOR_$next"
                        next++
                    } while (candidate in used)
                    candidate
                }
            used += alias
            entry.copy(alias = alias)
        }
    }

    fun isValidAlias(alias: String): Boolean =
        alias.matches(identifier) && alias !in kotlinKeywords

    fun aliasError(alias: String): String? = when {
        alias.isEmpty() -> "Alias cannot be empty."
        !alias.matches(identifier) -> "Use letters, numbers, and underscores, starting with a letter or underscore."
        alias in kotlinKeywords -> "'$alias' is a Kotlin keyword."
        else -> null
    }

    private val identifier = Regex("[A-Za-z_][A-Za-z0-9_]*")

    private val kotlinKeywords = setOf(
        "as", "break", "class", "continue", "do", "else", "false", "for", "fun",
        "if", "in", "interface", "is", "null", "object", "package", "return",
        "super", "this", "throw", "true", "try", "typealias", "typeof", "val",
        "var", "when", "while", "by", "catch", "constructor", "delegate",
        "dynamic", "field", "file", "finally", "get", "import", "init", "param",
        "property", "receiver", "set", "setparam", "where", "actual", "abstract",
        "annotation", "companion", "const", "crossinline", "data", "enum",
        "expect", "external", "final", "infix", "inline", "inner", "internal",
        "lateinit", "noinline", "open", "operator", "out", "override", "private",
        "protected", "public", "reified", "sealed", "suspend", "tailrec", "vararg",
    )
}
