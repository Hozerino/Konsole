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
 * Reads and writes project palettes. Each non-comment line is
 * `ALIAS=RRGGBBAA`; the alias may be empty for a color discovered on a
 * spritesheet. Blank lines and lines starting with `//` or `;` are ignored.
 */
object PaletteFormat {
    /** The six-color Super Mario Bros-inspired starter palette used by new projects. */
    val DEFAULT: List<PaletteEntry> = listOf(
        PaletteEntry("BACKGROUND", 0x5C94FCFF),
        PaletteEntry("PLAYER", 0xD82800FF.toInt()),
        PaletteEntry("SKIN", 0xFCA044FF.toInt()),
        PaletteEntry("BROWN", 0x883C00FF.toInt()),
        PaletteEntry("GREEN", 0x00A800FF),
        PaletteEntry("WHITE", 0xFCFCFCFF.toInt()),
    )

    fun parse(text: String): List<PaletteEntry> {
        val entries = mutableListOf<PaletteEntry>()
        text.lineSequence().forEachIndexed { index, raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("//") || line.startsWith(";")) {
                return@forEachIndexed
            }
            val separator = line.indexOf('=')
            if (separator < 0) {
                throw IllegalArgumentException(
                    "Invalid palette entry on line ${index + 1}: expected ALIAS=RRGGBBAA",
                )
            }
            val alias = line.substring(0, separator).trim()
            val colorText = line.substring(separator + 1).trim()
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
        val value = input.trim()
        if (value.length != 8 || value.any { it.digitToIntOrNull(16) == null }) {
            return null
        }
        return value.toLongOrNull(16)?.toInt()
    }

    fun hex(color: Int): String = String.format(Locale.ROOT, "%08X", color)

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
