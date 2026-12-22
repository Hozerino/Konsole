package ide.compose.infrastructure

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.LinkOption
import java.nio.file.StandardOpenOption
import java.nio.file.StandardCopyOption
import java.util.Properties
import konsole.PaletteFormat
import konsole.TileFlagData
import konsole.TileFlagsFormat
import konsole.TileMap
import konsole.TileMapFormat

internal const val ENGINE_LIBRARY = "konsole_runner.jar"
internal const val PROJECT_METADATA_FILE = ".kproject"
internal const val LEGACY_PROJECT_METADATA_FILE = ".konsole-project"
internal const val PROJECT_FORMAT_VERSION_KEY = "project.format.version"
internal const val PROJECT_RELEASE_VERSION_KEY = "project.release.version"
internal const val CURRENT_PROJECT_FORMAT_VERSION = 3

fun requiresProjectMigration(
    projectPath: Path,
    currentReleaseVersion: String = ProjectRepository.DEFAULT_RELEASE_VERSION,
): Boolean {
    val currentVersion = parseReleaseVersion(currentReleaseVersion)
        ?: throw IllegalArgumentException("Invalid IDE release version: $currentReleaseVersion.")
    val root = projectPath.toAbsolutePath().normalize()
    val validationError = validateProjectRootFiles(root)
    if (validationError != null) throw IllegalArgumentException(validationError)
    val metadataPath = root.resolve(PROJECT_METADATA_FILE)
    if (!Files.exists(metadataPath, LinkOption.NOFOLLOW_LINKS)) return true
    require(Files.isRegularFile(metadataPath, LinkOption.NOFOLLOW_LINKS)) {
        "Project metadata must be a regular file: $PROJECT_METADATA_FILE"
    }
    val metadata = Properties()
    Files.newInputStream(metadataPath).use(metadata::load)
    val projectFormatVersion = metadata.getProperty(PROJECT_FORMAT_VERSION_KEY)?.toIntOrNull()
    require(projectFormatVersion == null || projectFormatVersion <= CURRENT_PROJECT_FORMAT_VERSION) {
        "This project uses format version $projectFormatVersion, newer than this IDE supports " +
            "($CURRENT_PROJECT_FORMAT_VERSION). Update the IDE before opening it."
    }
    val storedReleaseVersion = metadata.getProperty(PROJECT_RELEASE_VERSION_KEY)
    val projectVersion = when {
        storedReleaseVersion == null -> listOf(0, 0, 0)
        else -> parseReleaseVersion(storedReleaseVersion)
            ?: throw IllegalArgumentException(
                "Project metadata contains an invalid $PROJECT_RELEASE_VERSION_KEY.",
            )
    }
    require(compareReleaseVersions(projectVersion, currentVersion) <= 0) {
        "This project was updated by release ${formatReleaseVersion(projectVersion)}, newer than " +
            "this IDE release $currentReleaseVersion. Update the IDE before opening it."
    }
    val formatOutdated = (projectFormatVersion ?: 0) < CURRENT_PROJECT_FORMAT_VERSION
    return formatOutdated || compareReleaseVersions(projectVersion, currentVersion) < 0
}

internal fun migrateProject(
    root: Path,
    bundledEngineLibrary: Path?,
    currentReleaseVersion: String,
) {
    val metadataPath = root.resolve(PROJECT_METADATA_FILE)
    val legacyMetadataPath = root.resolve(LEGACY_PROJECT_METADATA_FILE)
    val existingMetadataPath = when {
        Files.isRegularFile(metadataPath, LinkOption.NOFOLLOW_LINKS) -> metadataPath
        Files.isRegularFile(legacyMetadataPath, LinkOption.NOFOLLOW_LINKS) -> legacyMetadataPath
        else -> null
    }
    val version = if (existingMetadataPath == null) {
        0
    } else {
        val metadata = Properties()
        Files.newInputStream(existingMetadataPath).use(metadata::load)
        metadata.getProperty(PROJECT_FORMAT_VERSION_KEY)?.toIntOrNull() ?: 0
    }
    require(
        bundledEngineLibrary != null &&
            Files.isRegularFile(bundledEngineLibrary, LinkOption.NOFOLLOW_LINKS) &&
            !Files.isSymbolicLink(bundledEngineLibrary),
    ) {
        "The current Konsole engine library is unavailable; cannot update this project."
    }

    val assets = root.resolve("assets")
    val gameAssets = assets.resolve("game")
    require(!Files.isSymbolicLink(assets) && !Files.isSymbolicLink(gameAssets)) {
        "Cannot migrate project assets through a symbolic link."
    }
    Files.createDirectories(gameAssets)

    val propertiesPath = gameAssets.resolve("konsole.properties")
    val gameProperties = Properties()
    if (Files.isRegularFile(propertiesPath, LinkOption.NOFOLLOW_LINKS)) {
        Files.newInputStream(propertiesPath).use(gameProperties::load)
    }
    val screenWidth = gameProperties.getProperty("screen.width")?.toIntOrNull()
        ?.takeIf { it in 16..2048 } ?: 64
    val screenHeight = gameProperties.getProperty("screen.height")?.toIntOrNull()
        ?.takeIf { it in 16..2048 } ?: 64
    val mapPath = gameAssets.resolve("tilemap.txt")
    require(!Files.isSymbolicLink(mapPath)) {
        "Cannot migrate project assets through a symbolic link."
    }
    val existingMap = if (Files.isRegularFile(mapPath, LinkOption.NOFOLLOW_LINKS)) {
        TileMapFormat.parse(Files.readString(mapPath))
    } else {
        null
    }
    fun configuredDimension(key: String, legacyKey: String? = null, range: IntRange, fallback: Int): Int =
        (gameProperties.getProperty(key) ?: legacyKey?.let { gameProperties.getProperty(it) })
            ?.toIntOrNull()
            ?.takeIf { it in range }
            ?: fallback
    val settings = ide.compose.domain.ProjectSettings(
        screenWidth = screenWidth,
        screenHeight = screenHeight,
        mapWidth = existingMap?.width ?: configuredDimension(
            "tilemap.width",
            "map.width",
            1..4096,
            ide.compose.domain.ProjectSettings.defaultMapTiles(screenWidth),
        ),
        mapHeight = existingMap?.height ?: configuredDimension(
            "tilemap.height",
            "map.height",
            1..4096,
            ide.compose.domain.ProjectSettings.defaultMapTiles(screenHeight),
        ),
        tilemapTileWidth = configuredDimension(
            "tilemap.tile.width",
            range = 1..ide.compose.domain.ProjectSettings.MAX_TILEMAP_TILE_SIZE,
            fallback = existingMap?.tileWidth ?: ide.compose.domain.ProjectSettings.DEFAULT_TILEMAP_TILE_SIZE,
        ),
        tilemapTileHeight = configuredDimension(
            "tilemap.tile.height",
            range = 1..ide.compose.domain.ProjectSettings.MAX_TILEMAP_TILE_SIZE,
            fallback = existingMap?.tileHeight ?: ide.compose.domain.ProjectSettings.DEFAULT_TILEMAP_TILE_SIZE,
        ),
    )
    gameProperties.setProperty("screen.width", settings.screenWidth.toString())
    gameProperties.setProperty("screen.height", settings.screenHeight.toString())
    gameProperties.setProperty("tilemap.width", settings.mapWidth.toString())
    gameProperties.setProperty("tilemap.height", settings.mapHeight.toString())
    gameProperties.setProperty("tilemap.tile.width", settings.tilemapTileWidth.toString())
    gameProperties.setProperty("tilemap.tile.height", settings.tilemapTileHeight.toString())
    gameProperties.remove("map.width")
    gameProperties.remove("map.height")
    if (!gameProperties.containsKey("version")) gameProperties.setProperty("version", "1.0.0")
    writeIfMissing(gameAssets.resolve("palette.txt"), PaletteFormat.format(PaletteFormat.DEFAULT))
    val migratedMap = existingMap?.resized(
        settings.mapWidth,
        settings.mapHeight,
        settings.tilemapTileWidth,
        settings.tilemapTileHeight,
    ) ?: TileMap(
        settings.mapWidth,
        settings.mapHeight,
        IntArray(settings.mapWidth * settings.mapHeight) { TileMap.EMPTY },
        settings.tilemapTileWidth,
        settings.tilemapTileHeight,
    )
    Files.writeString(mapPath, TileMapFormat.format(migratedMap))
    writeIfMissing(
        gameAssets.resolve("tileflags.txt"),
        TileFlagsFormat.format(TileFlagData(emptyList())),
    )
    writeProperties(propertiesPath, gameProperties)
    replaceEngineLibrary(
        requireNotNull(bundledEngineLibrary),
        root.resolve("libs").resolve(ENGINE_LIBRARY),
    )
    upgradeBuildScript(root.resolve("build.gradle"))
    writeProjectVersion(metadataPath, version, currentReleaseVersion)
}

/**
 * Older starter projects forwarded the live spritesheet to the runner but
 * not the live tile map. Add the missing forwarding so Compile & Run sees
 * unsaved map edits, just like the spritesheet.
 */
internal fun upgradeBuildScript(path: Path) {
    if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) return
    require(!Files.isSymbolicLink(path)) {
        "Cannot migrate project: build.gradle is a symbolic link."
    }
    val text = Files.readString(path)
    if ("KONSOLE_TILEMAP" in text) return
    val line = Regex(
        """(?m)^([ \t]*)if \(stagedSpritesheet\) systemProperty 'konsole\.spritesheet', """ +
            """stagedSpritesheet[ \t]*\r?""",
    )
    if (!line.containsMatchIn(text)) return
    val newline = if ("\r\n" in text) "\r\n" else "\n"
    val updated = line.replace(text) { match ->
        val indent = match.groupValues[1]
        listOf(
            "${indent}if (stagedSpritesheet) " +
                "systemProperty 'konsole.spritesheet', stagedSpritesheet",
            "${indent}def stagedTileMap = System.getenv('KONSOLE_TILEMAP')",
            "${indent}if (stagedTileMap) systemProperty 'konsole.tilemap', stagedTileMap",
        ).joinToString(newline)
    }
    Files.writeString(path, updated)
}

internal fun writeProjectVersion(path: Path, formatVersion: Int, releaseVersion: String) {
    val temporary = Files.createTempFile(path.parent, ".konsole-project-", ".tmp")
    try {
        Files.writeString(
            temporary,
            "$PROJECT_FORMAT_VERSION_KEY=${maxOf(formatVersion, CURRENT_PROJECT_FORMAT_VERSION)}\n" +
                "$PROJECT_RELEASE_VERSION_KEY=$releaseVersion\n",
        )
        try {
            Files.move(
                temporary,
                path,
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
            Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING)
        }
    } finally {
        Files.deleteIfExists(temporary)
    }
}

internal fun parseReleaseVersion(value: String): List<Int>? {
    val normalized = value.removePrefix("v")
    if (!normalized.matches(Regex("[0-9]+(\\.[0-9]+)*"))) return null
    return normalized.split('.').map { it.toIntOrNull() ?: return null }
}

internal fun compareReleaseVersions(left: List<Int>, right: List<Int>): Int {
    val length = maxOf(left.size, right.size)
    for (index in 0 until length) {
        val comparison = (left.getOrElse(index) { 0 }).compareTo(right.getOrElse(index) { 0 })
        if (comparison != 0) return comparison
    }
    return 0
}

internal fun formatReleaseVersion(version: List<Int>): String = version.joinToString(".")

internal fun writeIfMissing(path: Path, content: String) {
    if (Files.exists(path, LinkOption.NOFOLLOW_LINKS)) {
        require(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
            "Cannot migrate project: ${path.fileName} is not a regular file."
        }
        return
    }
    Files.writeString(path, content, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)
}

internal fun replaceEngineLibrary(source: Path, target: Path) {
    require(!Files.isSymbolicLink(target)) {
        "The project engine library cannot be a symbolic link."
    }
    val parent = target.parent
    Files.createDirectories(parent)
    val temporary = Files.createTempFile(parent, ".konsole-runner-", ".tmp")
    try {
        Files.copy(source, temporary, StandardCopyOption.REPLACE_EXISTING)
        try {
            Files.move(
                temporary,
                target,
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: java.nio.file.AtomicMoveNotSupportedException) {
            Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING)
        }
    } finally {
        Files.deleteIfExists(temporary)
    }
}

internal fun writeProperties(path: Path, properties: Properties) {
    if (Files.exists(path, LinkOption.NOFOLLOW_LINKS)) {
        require(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
            "Cannot migrate project: ${path.fileName} is not a regular file."
        }
    }
    Files.newOutputStream(
        path,
        StandardOpenOption.CREATE,
        StandardOpenOption.TRUNCATE_EXISTING,
        StandardOpenOption.WRITE,
    ).use { properties.store(it, "Konsole game configuration") }
}
