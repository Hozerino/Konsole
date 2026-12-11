package konsole.runner.adapters.out.libgdx

import konsole.TileMap
import konsole.TileMapFormat
import java.nio.file.Files
import java.nio.file.Path

/**
 * Loads the project tile map for the running game.
 *
 * The IDE stages the live map to a temp file and exposes it through the
 * `konsole.tilemap` system property, mirroring the staged spritesheet. Packaged
 * games and project folders read `game/tilemap.txt` from their assets instead.
 * Projects created before tile maps existed simply return `null`.
 */
object TileMapLoader {
    fun load(assetsDirectory: Path? = null): TileMap? {
        val stagedPath = System.getProperty("konsole.tilemap")
        val systemAssetsDirectory = System.getProperty("konsole.assetsDir")
        val text = when {
            stagedPath != null -> Files.readString(Path.of(stagedPath))
            assetsDirectory != null ->
                readFile(assetsDirectory.resolve("game/tilemap.txt"))
            systemAssetsDirectory != null ->
                readFile(Path.of(systemAssetsDirectory, "game/tilemap.txt"))
            else -> readClasspath("/game/tilemap.txt")
        } ?: return null
        return TileMapFormat.parse(text)
    }

    private fun readFile(path: Path): String? =
        if (Files.isRegularFile(path)) Files.readString(path) else null

    private fun readClasspath(resource: String): String? =
        TileMapLoader::class.java.getResourceAsStream(resource)
            ?.bufferedReader()
            ?.use { it.readText() }
}
