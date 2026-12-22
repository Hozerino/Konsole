package konsole

import java.nio.file.Files
import java.nio.file.Path


@ApiDoc(
    category = "Palette",
    description = "The project color palette. Drawing methods accept color aliases as strings, such as \"BACKGROUND\".",
    example = "graphics.cls(\"BACKGROUND\")",
)
object Palette {
    private var colors: Map<String, Int> = emptyMap()


    fun load(entries: List<PaletteEntry>) {
        val loaded = LinkedHashMap<String, Int>()
        entries.forEach { entry ->
            val alias = entry.alias.trim()
            if (alias.isEmpty()) return@forEach
            require(PaletteFormat.isValidAlias(alias)) {
                "Invalid palette alias '$alias': ${PaletteFormat.aliasError(alias)}"
            }
            require(loaded.put(alias, entry.color) == null) {
                "Palette alias '$alias' is used more than once."
            }
        }
        colors = loaded
    }


    fun load(text: String) = load(PaletteFormat.parse(text))


    fun load(path: Path) = load(Files.readString(path))


    fun loadFromClasspath(resource: String = "/game/palette.txt") {
        val stream = Palette::class.java.getResourceAsStream(resource)
            ?: throw IllegalStateException("Palette file '$resource' was not found on the classpath.")
        stream.bufferedReader().use { load(it.readText()) }
    }


    @ApiDoc(
        description = "Resolves a palette alias to its RGBA8888 color.",
        example = "val background = Palette.resolve(\"BACKGROUND\")",
    )
    fun resolve(alias: String): Int {
        val color = colors[alias]
        if (color != null) return color
        throw IllegalArgumentException(
            if (colors.isEmpty()) {
                "The project palette is empty or not loaded. Add colors to the palette before starting the game."
            } else {
                "Unknown palette color '$alias'. Add '$alias=RRGGBBAA' to the project palette. " +
                    "Available colors: ${colors.keys.joinToString()}."
            },
        )
    }

    @ApiDoc(
        description = "Returns whether the loaded palette contains an alias.",
        example = "if (\"PLAYER\" in Palette) { ... }",
    )
    operator fun contains(alias: String): Boolean = colors.containsKey(alias)


    val aliases: Set<String>
        get() = colors.keys

    internal fun reset() {
        colors = emptyMap()
    }
}
