package konsole

import java.nio.file.Files
import java.nio.file.Path

/**
 * Runtime color registry for the project palette.
 *
 * The runner loads the project's palette file before the game starts. Drawing
 * methods accept palette aliases as strings, for example `graphics.cls("BACKGROUND")`,
 * and resolve them through this map so unknown colors fail with a clear error.
 */
@ApiDoc(
    category = "Palette",
    description = "The project color palette. Drawing methods accept color aliases as strings, such as \"BACKGROUND\".",
    example = "graphics.cls(\"BACKGROUND\")",
)
object Palette {
    private var colors: Map<String, Int> = emptyMap()

    /**
     * Replaces the loaded palette. Unnamed entries are ignored, while aliases
     * must be valid and unique.
     */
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

    /** Replaces the loaded palette from `ALIAS=RRGGBBAA` text. */
    fun load(text: String) = load(PaletteFormat.parse(text))

    /** Replaces the loaded palette from a palette file. */
    fun load(path: Path) = load(Files.readString(path))

    /** Loads the palette bundled with the game JAR. */
    fun loadFromClasspath(resource: String = "/game/palette.txt") {
        val stream = Palette::class.java.getResourceAsStream(resource)
            ?: throw IllegalStateException("Palette file '$resource' was not found on the classpath.")
        stream.bufferedReader().use { load(it.readText()) }
    }

    /**
     * Resolves an alias to its RGBA8888 color. Fails when the alias is not in
     * the project palette.
     */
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

    /** Aliases available in the loaded palette, for example `println(Palette.aliases)`. */
    val aliases: Set<String>
        get() = colors.keys

    internal fun reset() {
        colors = emptyMap()
    }
}
