package konsole

import java.nio.file.Files
import java.nio.file.Path

/**
 * The data stored in a project tile-flags file.
 *
 * [names] is the project-wide flag registry, in display order. [tiles] maps
 * sprite-sheet tile indices to the flags enabled on that tile. A tile with no
 * entry has no flags.
 */
data class TileFlagData(
    val names: List<String>,
    val tiles: Map<Int, Set<String>> = emptyMap(),
)

/**
 * Reads and writes project tile flags. Each non-comment line is either the
 * registry (`flags=SOLID,HAZARD`) or a sparse tile assignment
 * (`12=SOLID,HAZARD`). Blank lines and lines starting with `//` or `;` are
 * ignored.
 */
object TileFlagsFormat {
    fun parse(text: String): TileFlagData {
        val names = mutableListOf<String>()
        val tiles = LinkedHashMap<Int, Set<String>>()
        var inTiles = false

        text.lineSequence().forEachIndexed { index, raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("//") || line.startsWith(";")) {
                return@forEachIndexed
            }
            if (line.equals("tiles:", ignoreCase = true)) {
                inTiles = true
                return@forEachIndexed
            }
            val separator = line.indexOf('=')
            if (separator < 0) {
                throw IllegalArgumentException(
                    "Invalid tile flag entry on line ${index + 1}: expected key=value",
                )
            }
            val key = line.substring(0, separator).trim()
            val value = line.substring(separator + 1).trim()

            if (key.equals("version", ignoreCase = true)) {
                return@forEachIndexed
            }
            if (key.equals("flags", ignoreCase = true)) {
                names.clear()
                names += parseNames(value, index + 1)
                inTiles = names.isNotEmpty()
                return@forEachIndexed
            }
            if (key.equals("tiles", ignoreCase = true)) {
                inTiles = true
                if (value.isNotEmpty()) {
                    throw IllegalArgumentException(
                        "Tile flag assignments must start on the line after 'tiles:' (line ${index + 1}).",
                    )
                }
                return@forEachIndexed
            }

            val tileIndex = key.toIntOrNull()
                ?: throw IllegalArgumentException(
                    "Invalid tile index '$key' on line ${index + 1}: expected a non-negative tile index.",
                )
            require(tileIndex >= 0) { "Tile index must be non-negative on line ${index + 1}." }
            val declared = names.toSet()
            val namesForTile = parseNames(value, index + 1)
            val unknown = namesForTile.firstOrNull { it !in declared }
            if (unknown != null) {
                throw IllegalArgumentException(
                    "Tile $tileIndex on line ${index + 1} uses unknown flag '$unknown'. " +
                        "Declare it in the flags= line first.",
                )
            }
            if (namesForTile.isEmpty()) {
                tiles.remove(tileIndex)
            } else {
                tiles[tileIndex] = namesForTile.toSet()
            }
        }

        return TileFlagData(names.toList(), tiles)
    }

    fun format(data: TileFlagData): String = buildString {
        append("; FantasyKonsole tile flags\n")
        append("version=1\n")
        append("flags=").append(data.names.joinToString(",")).append('\n')
        if (data.tiles.isNotEmpty()) {
            append("tiles:\n")
            data.tiles.entries
                .filter { it.value.isNotEmpty() }
                .sortedBy { it.key }
                .forEach { (tile, flags) ->
                    append(tile).append('=').append(flags.joinToString(",")).append('\n')
                }
        }
    }

    fun isValidName(name: String): Boolean = PaletteFormat.isValidAlias(name)

    fun nameError(name: String): String? = when {
        name.isEmpty() -> "Flag name cannot be empty."
        !name.matches(Regex("[A-Za-z_][A-Za-z0-9_]*")) ->
            "Use letters, numbers, and underscores, starting with a letter or underscore."
        !isValidName(name) -> "'$name' is a Kotlin keyword."
        else -> null
    }

    private fun parseNames(value: String, line: Int): List<String> {
        if (value.isBlank()) return emptyList()
        val names = value.split(',').map { it.trim() }
        names.forEach { name ->
            nameError(name)?.let { error ->
                throw IllegalArgumentException("Invalid flag name '$name' on line $line: $error")
            }
        }
        require(names.distinct().size == names.size) {
            "Flag names must be unique on line $line."
        }
        return names
    }
}

/**
 * Runtime registry for project tile flags.
 *
 * The runner loads `game/tileflags.txt` before the game starts. Game code reads
 * and writes flags through [Graphics.fget], [Graphics.getFlagTile],
 * [Graphics.getFlagPixel], and [Graphics.fset], for example
 * `graphics.fget(12, "SOLID")`. Unknown flag names fail with the list of
 * available flags so typos are easy to spot.
 */
@ApiDoc(
    category = "TileFlags",
    description = "Named flags attached to sprite-sheet tiles. Flags are shared by every map cell using that tile.",
    example = "if (graphics.fget(tile, \"SOLID\")) { ... }",
)
object TileFlags {
    private var flagNames: List<String> = emptyList()
    private var assignments: MutableMap<Int, MutableSet<String>> = mutableMapOf()

    /** Replaces the loaded flags. */
    fun load(data: TileFlagData) {
        val loadedNames = data.names.toList()
        require(loadedNames.distinct().size == loadedNames.size) {
            "Tile flag names must be unique."
        }
        loadedNames.forEach { name ->
            require(TileFlagsFormat.isValidName(name)) {
                "Invalid tile flag name '$name': ${TileFlagsFormat.nameError(name)}"
            }
        }
        val loadedAssignments = mutableMapOf<Int, MutableSet<String>>()
        data.tiles.forEach { (tile, flags) ->
            require(tile >= 0) { "Tile flag assignments must use non-negative tile indices." }
            val unknown = flags.firstOrNull { it !in loadedNames }
            require(unknown == null) {
                "Tile $tile uses unknown flag '$unknown'. Available flags: ${loadedNames.joinToString()}."
            }
            if (flags.isNotEmpty()) {
                loadedAssignments[tile] = flags.toMutableSet()
            }
        }
        flagNames = loadedNames
        assignments = loadedAssignments
    }

    /** Replaces the loaded flags from tile-flags text. */
    fun load(text: String) = load(TileFlagsFormat.parse(text))

    /** Replaces the loaded flags from a tile-flags file. */
    fun load(path: Path) = load(Files.readString(path))

    /** Loads the tile flags bundled with the game JAR. */
    fun loadFromClasspath(resource: String = "/game/tileflags.txt") {
        val stream = TileFlags::class.java.getResourceAsStream(resource)
            ?: throw IllegalStateException("Tile flag file '$resource' was not found on the classpath.")
        stream.bufferedReader().use { load(it.readText()) }
    }

    /** Flag names available in the loaded project, in display order. */
    val names: List<String>
        get() = flagNames.toList()

    /** Returns the flags enabled on [tileIndex]. */
    @ApiDoc(
        description = "Returns the flags enabled on a sprite-sheet tile.",
        example = "val flags = TileFlags.flags(12)",
    )
    fun flags(tileIndex: Int): Set<String> =
        if (tileIndex < 0) emptySet() else assignments[tileIndex]?.toSet().orEmpty()

    /**
     * Returns whether [tileIndex] has [flag]. Empty cells (`-1`) have no flags.
     * Unknown flag names fail with the available flag list.
     */
    fun get(tileIndex: Int, flag: String): Boolean {
        requireKnown(flag)
        return tileIndex >= 0 && assignments[tileIndex]?.contains(flag) == true
    }

    /** Enables or disables [flag] on [tileIndex]. */
    fun set(tileIndex: Int, flag: String, enabled: Boolean) {
        requireKnown(flag)
        require(tileIndex >= 0) { "tileIndex must be a non-negative sprite-sheet tile index." }
        val flags = assignments.getOrPut(tileIndex) { mutableSetOf() }
        if (enabled) {
            flags += flag
        } else {
            flags -= flag
            if (flags.isEmpty()) assignments.remove(tileIndex)
        }
    }

    internal fun reset() {
        flagNames = emptyList()
        assignments = mutableMapOf()
    }

    private fun requireKnown(flag: String) {
        if (flag in flagNames) return
        throw IllegalArgumentException(
            if (flagNames.isEmpty()) {
                "Unknown tile flag '$flag'. No tile flags are defined in this project. " +
                    "Add flags to assets/game/tileflags.txt or create them in the Map screen's tile flags panel."
            } else {
                "Unknown tile flag '$flag'. Add '$flag' to the project tile flags. " +
                    "Available flags: ${flagNames.joinToString()}."
            },
        )
    }
}
