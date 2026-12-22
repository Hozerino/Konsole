package konsole.runner.adapters.out.libgdx

import konsole.TileMap
import konsole.TileMapFormat
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties


object TileMapLoader {
    fun load(assetsDirectory: Path? = null, properties: Properties = Properties()): TileMap? {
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
        val loaded = TileMapFormat.parse(text)
        val width = configuredDimension(properties, "tilemap.width", "map.width", loaded.width, 1..4096)
        val height = configuredDimension(properties, "tilemap.height", "map.height", loaded.height, 1..4096)
        val tileWidth = configuredDimension(
            properties,
            "tilemap.tile.width",
            fallback = loaded.tileWidth,
            range = 1..256,
        )
        val tileHeight = configuredDimension(
            properties,
            "tilemap.tile.height",
            fallback = loaded.tileHeight,
            range = 1..256,
        )
        if (width == loaded.width && height == loaded.height &&
            tileWidth == loaded.tileWidth && tileHeight == loaded.tileHeight
        ) return loaded

        return loaded.resized(width, height, tileWidth, tileHeight)
    }

    private fun configuredDimension(
        properties: Properties,
        key: String,
        legacyKey: String? = null,
        fallback: Int,
        range: IntRange,
    ): Int {
        val value = properties.getProperty(key)
            ?: legacyKey?.let { properties.getProperty(it) }
            ?: return fallback
        val dimension = value.toIntOrNull()
        require(dimension != null && dimension in range) {
            "$key must be a whole number between ${range.first} and ${range.last}."
        }
        return dimension
    }

    private fun readFile(path: Path): String? =
        if (Files.isRegularFile(path)) Files.readString(path) else null

    private fun readClasspath(resource: String): String? =
        TileMapLoader::class.java.getResourceAsStream(resource)
            ?.bufferedReader()
            ?.use { it.readText() }
}
