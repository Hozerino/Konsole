package konsole.runner.adapters.out.libgdx

import konsole.TileFlagData
import konsole.TileFlags
import java.nio.file.Files
import java.nio.file.Path

/**
 * Loads the project tile-flag registry for the running game.
 *
 * Flags are always written to `game/tileflags.txt` before Compile & Run, so
 * this follows the same lookup order as sprites and maps. A missing file means
 * the project defines no flags.
 */
object TileFlagsLoader {
    fun load(assetsDirectory: Path? = null) {
        val stagedPath = System.getProperty("konsole.tileflags")
        val systemAssetsDirectory = System.getProperty("konsole.assetsDir")
        val text = when {
            stagedPath != null -> Files.readString(Path.of(stagedPath))
            assetsDirectory != null ->
                readFile(assetsDirectory.resolve("game/tileflags.txt"))
            systemAssetsDirectory != null ->
                readFile(Path.of(systemAssetsDirectory, "game/tileflags.txt"))
            else -> readClasspath("/game/tileflags.txt")
        }
        if (text == null) {
            TileFlags.load(TileFlagData(emptyList()))
        } else {
            TileFlags.load(text)
        }
    }

    private fun readFile(path: Path): String? =
        if (Files.isRegularFile(path)) Files.readString(path) else null

    private fun readClasspath(resource: String): String? =
        TileFlagsLoader::class.java.getResourceAsStream(resource)
            ?.bufferedReader()
            ?.use { it.readText() }
}
