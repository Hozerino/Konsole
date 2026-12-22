package ide.compose.infrastructure

import ide.compose.domain.ProjectSettings
import konsole.TileMap
import konsole.TileMapFormat
import java.io.StringReader
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.util.Properties

/** Reads and updates konsole.properties and the tile-map dimensions it owns. */
internal class ProjectConfigurationStore(
    private val propertiesPath: Path,
    private val tileMapPath: Path,
    private val pathPolicy: ProjectPathPolicy,
) {
    fun readSettings(): ide.compose.domain.ProjectSettings {
        val defaults = ide.compose.domain.ProjectSettings()
        if (!Files.isRegularFile(propertiesPath, LinkOption.NOFOLLOW_LINKS) ||
            hasSymlinkFromRoot(propertiesPath)
        ) {
            return defaults
        }
        val properties = Properties()
        Files.newInputStream(propertiesPath).use(properties::load)
        val width = properties.getProperty("screen.width")
            ?.toIntOrNull()
            ?.takeIf { it in 16..2048 }
            ?: defaults.screenWidth
        val height = properties.getProperty("screen.height")
            ?.toIntOrNull()
            ?.takeIf { it in 16..2048 }
            ?: defaults.screenHeight
        val currentMap = readExistingTileMap()
        val tilemapTileWidth = readConfiguredDimension(
            properties,
            "tilemap.tile.width",
            1..ide.compose.domain.ProjectSettings.MAX_TILEMAP_TILE_SIZE,
            currentMap?.tileWidth ?: defaults.tilemapTileWidth,
        )
        val tilemapTileHeight = readConfiguredDimension(
            properties,
            "tilemap.tile.height",
            1..ide.compose.domain.ProjectSettings.MAX_TILEMAP_TILE_SIZE,
            currentMap?.tileHeight ?: defaults.tilemapTileHeight,
        )
        return ide.compose.domain.ProjectSettings(
            screenWidth = width,
            screenHeight = height,
            mapWidth = readConfiguredMapDimension(
                properties,
                "tilemap.width",
                "map.width",
                currentMap?.width ?: ide.compose.domain.ProjectSettings.defaultMapTiles(width, tilemapTileWidth),
            ),
            mapHeight = readConfiguredMapDimension(
                properties,
                "tilemap.height",
                "map.height",
                currentMap?.height ?: ide.compose.domain.ProjectSettings.defaultMapTiles(height, tilemapTileHeight),
            ),
            tilemapTileWidth = tilemapTileWidth,
            tilemapTileHeight = tilemapTileHeight,
        )
    }

    fun saveSettings(settings: ide.compose.domain.ProjectSettings) {
        require(settings.screenWidth in 16..2048 && settings.screenHeight in 16..2048) {
            "Game resolution dimensions must be between 16 and 2048 pixels."
        }
        require(settings.mapWidth in 1..4096 && settings.mapHeight in 1..4096) {
            "Map dimensions must be between 1 and 4096 tiles."
        }
        require(
            settings.tilemapTileWidth in 1..ide.compose.domain.ProjectSettings.MAX_TILEMAP_TILE_SIZE &&
                settings.tilemapTileHeight in 1..ide.compose.domain.ProjectSettings.MAX_TILEMAP_TILE_SIZE,
        ) {
            "Tile map cell dimensions must be between 1 and ${ide.compose.domain.ProjectSettings.MAX_TILEMAP_TILE_SIZE} pixels."
        }
        require(!hasSymlinkFromRoot(propertiesPath)) {
            "The project configuration cannot be a symbolic link."
        }
        val properties = Properties()
        if (Files.isRegularFile(propertiesPath, LinkOption.NOFOLLOW_LINKS)) {
            Files.newInputStream(propertiesPath).use(properties::load)
        }
        properties.setProperty("screen.width", settings.screenWidth.toString())
        properties.setProperty("screen.height", settings.screenHeight.toString())
        properties.setProperty("tilemap.width", settings.mapWidth.toString())
        properties.setProperty("tilemap.height", settings.mapHeight.toString())
        properties.setProperty("tilemap.tile.width", settings.tilemapTileWidth.toString())
        properties.setProperty("tilemap.tile.height", settings.tilemapTileHeight.toString())
        properties.remove("map.width")
        properties.remove("map.height")
        Files.createDirectories(propertiesPath.parent)
        Files.newOutputStream(propertiesPath).use {
            properties.store(it, "Konsole game configuration")
        }
    }

    fun saveProjectProperties(content: String): ide.compose.domain.ProjectSettings {
        val properties = Properties()
        properties.load(StringReader(content))
        val defaults = ide.compose.domain.ProjectSettings()
        val screenWidth = readConfiguredDimension(properties, "screen.width", 16..2048, defaults.screenWidth)
        val screenHeight = readConfiguredDimension(properties, "screen.height", 16..2048, defaults.screenHeight)
        val currentMap = readExistingTileMap()
        val tilemapTileWidth = readConfiguredDimension(
            properties,
            "tilemap.tile.width",
            1..ide.compose.domain.ProjectSettings.MAX_TILEMAP_TILE_SIZE,
            currentMap?.tileWidth ?: defaults.tilemapTileWidth,
        )
        val tilemapTileHeight = readConfiguredDimension(
            properties,
            "tilemap.tile.height",
            1..ide.compose.domain.ProjectSettings.MAX_TILEMAP_TILE_SIZE,
            currentMap?.tileHeight ?: defaults.tilemapTileHeight,
        )
        val settings = ide.compose.domain.ProjectSettings(
            screenWidth = screenWidth,
            screenHeight = screenHeight,
            mapWidth = readConfiguredMapDimension(
                properties,
                "tilemap.width",
                "map.width",
                currentMap?.width ?: ide.compose.domain.ProjectSettings.defaultMapTiles(screenWidth, tilemapTileWidth),
            ),
            mapHeight = readConfiguredMapDimension(
                properties,
                "tilemap.height",
                "map.height",
                currentMap?.height ?: ide.compose.domain.ProjectSettings.defaultMapTiles(screenHeight, tilemapTileHeight),
            ),
            tilemapTileWidth = tilemapTileWidth,
            tilemapTileHeight = tilemapTileHeight,
        )
        require(!hasSymlinkFromRoot(propertiesPath)) {
            "The project configuration cannot be a symbolic link."
        }
        if (currentMap == null || settings.mapWidth != currentMap.width || settings.mapHeight != currentMap.height ||
            settings.tilemapTileWidth != currentMap.tileWidth || settings.tilemapTileHeight != currentMap.tileHeight
        ) {
            writeResizedMap(settings, currentMap)
        }
        Files.createDirectories(propertiesPath.parent)
        Files.writeString(propertiesPath, content)
        return settings
    }

    fun readMapSize(): Pair<Int, Int> {
        val map = readExistingTileMap()
        if (map == null) {
            val settings = readSettings()
            return settings.mapWidth to settings.mapHeight
        }
        return map.width to map.height
    }

    fun resizeMap(settings: ide.compose.domain.ProjectSettings) {
        require(settings.screenWidth in 16..2048 && settings.screenHeight in 16..2048) {
            "Game resolution dimensions must be between 16 and 2048 pixels."
        }
        require(settings.mapWidth in 1..4096 && settings.mapHeight in 1..4096) {
            "Map dimensions must be between 1 and 4096 tiles."
        }
        require(
            settings.tilemapTileWidth in 1..ide.compose.domain.ProjectSettings.MAX_TILEMAP_TILE_SIZE &&
                settings.tilemapTileHeight in 1..ide.compose.domain.ProjectSettings.MAX_TILEMAP_TILE_SIZE,
        ) {
            "Tile map cell dimensions must be between 1 and ${ide.compose.domain.ProjectSettings.MAX_TILEMAP_TILE_SIZE} pixels."
        }
        require(!hasSymlinkFromRoot(tileMapPath)) {
            "The tile map cannot be a symbolic link."
        }
        require(!hasSymlinkFromRoot(propertiesPath)) {
            "The project configuration cannot be a symbolic link."
        }
        writeResizedMap(settings)
        saveSettings(settings)
    }

    private fun writeResizedMap(
        settings: ide.compose.domain.ProjectSettings,
        existing: TileMap? = readExistingTileMap(),
    ) {
        val current = existing ?: run {
            TileMap(
                settings.mapWidth,
                settings.mapHeight,
                IntArray(settings.mapWidth * settings.mapHeight) { TileMap.EMPTY },
                settings.tilemapTileWidth,
                settings.tilemapTileHeight,
            )
        }
        val resized = current.resized(
            settings.mapWidth,
            settings.mapHeight,
            settings.tilemapTileWidth,
            settings.tilemapTileHeight,
        )
        Files.createDirectories(tileMapPath.parent)
        Files.writeString(tileMapPath, TileMapFormat.format(resized))
    }

    private fun readConfiguredDimension(
        properties: Properties,
        key: String,
        range: IntRange,
        default: Int,
    ): Int {
        val value = properties.getProperty(key) ?: return default
        val dimension = value.toIntOrNull()
        require(dimension != null && dimension in range) {
            "$key must be a whole number between ${range.first} and ${range.last}."
        }
        return dimension
    }

    private fun readConfiguredMapDimension(
        properties: Properties,
        key: String,
        legacyKey: String,
        default: Int,
    ): Int {
        val selectedKey = when {
            properties.containsKey(key) -> key
            properties.containsKey(legacyKey) -> legacyKey
            else -> return default
        }
        return readConfiguredDimension(properties, selectedKey, 1..4096, default)
    }

    private fun readExistingTileMap(): TileMap? {
        require(!hasSymlinkFromRoot(tileMapPath)) {
            "The tile map cannot be a symbolic link."
        }
        if (!Files.isRegularFile(tileMapPath, LinkOption.NOFOLLOW_LINKS)) return null
        return TileMapFormat.parse(Files.readString(tileMapPath))
    }

    private fun hasSymlinkFromRoot(path: Path): Boolean = pathPolicy.hasSymlinkFromRoot(path)
}
