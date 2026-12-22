package ide.compose.infrastructure

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.LinkOption
import java.nio.file.StandardCopyOption
import java.awt.image.BufferedImage
import java.io.IOException
import java.util.Properties
import javax.imageio.ImageIO
import konsole.PaletteEntry
import konsole.PaletteFormat
import konsole.TileFlagData
import konsole.TileFlagsFormat
import konsole.TileMap
import konsole.TileMapFormat

fun createProjectFiles(
    projectsDirectory: Path,
    projectName: String,
    templateDirectory: Path,
    screenWidth: Int,
    screenHeight: Int,
    sheetWidth: Int,
    sheetHeight: Int,
    palette: List<PaletteEntry>,
    mapWidth: Int = ide.compose.domain.ProjectSettings.defaultMapTiles(screenWidth),
    mapHeight: Int = ide.compose.domain.ProjectSettings.defaultMapTiles(screenHeight),
    tilemapTileWidth: Int = ide.compose.domain.ProjectSettings.DEFAULT_TILEMAP_TILE_SIZE,
    tilemapTileHeight: Int = ide.compose.domain.ProjectSettings.DEFAULT_TILEMAP_TILE_SIZE,
    currentReleaseVersion: String = ProjectRepository.DEFAULT_RELEASE_VERSION,
): ProjectRepository {
    require(parseReleaseVersion(currentReleaseVersion) != null) {
        "The IDE release version is invalid: $currentReleaseVersion."
    }
    require(projectName.matches(Regex("[A-Za-z0-9][A-Za-z0-9 _-]{0,63}")) &&
        !projectName.endsWith('.') && !projectName.endsWith(' ')
    ) {
        "Use a project name of 1–64 letters, numbers, spaces, underscores, or hyphens."
    }
    require(screenWidth in 16..2048 && screenHeight in 16..2048) {
        "Game resolution dimensions must be between 16 and 2048 pixels."
    }
    require(sheetWidth in 8..1024 && sheetHeight in 8..1024 &&
        sheetWidth % 8 == 0 && sheetHeight % 8 == 0
    ) {
        "Spritesheet dimensions must be multiples of 8 between 8 and 1024 pixels."
    }
    require(mapWidth in 1..4096 && mapHeight in 1..4096) {
        "Map dimensions must be between 1 and 4096 tiles."
    }
    require(
        tilemapTileWidth in 1..ide.compose.domain.ProjectSettings.MAX_TILEMAP_TILE_SIZE &&
            tilemapTileHeight in 1..ide.compose.domain.ProjectSettings.MAX_TILEMAP_TILE_SIZE,
    ) {
        "Tile map cell dimensions must be between 1 and ${ide.compose.domain.ProjectSettings.MAX_TILEMAP_TILE_SIZE} pixels."
    }
    require(palette.isNotEmpty() && palette.size <= 256 && palette.all { it.color and 0xff != 0 }) {
        "The initial palette must contain 1–256 opaque colors."
    }
    val aliases = palette.map { it.alias.trim() }.filter { it.isNotEmpty() }
    require(aliases.all(PaletteFormat::isValidAlias)) {
        "Palette aliases must use letters, numbers, and underscores, starting with a letter or underscore."
    }
    require(aliases.distinct().size == aliases.size) {
        "Palette aliases must be unique."
    }

    val template = templateDirectory.toAbsolutePath().normalize()
    require(Files.isDirectory(template)) {
        "Project template is unavailable at $template."
    }
    val parent = projectsDirectory.toAbsolutePath().normalize()
    Files.createDirectories(parent)
    require(Files.isDirectory(parent)) { "Projects location must be a folder." }
    val target = parent.resolve(projectName).normalize()
    require(target.parent == parent) { "Project must be created directly inside the projects folder." }
    Files.createDirectory(target)

    try {
        val templateIssue = templateProjectValidationError(template)
        require(templateIssue == null) {
            "Project template at $template is incomplete: $templateIssue. " +
                "Run :compose-ide:stageBundledProject to stage a complete starter project, " +
                "or set -Dkonsole.templateDir to the staged template."
        }
        copyProjectTemplate(template, target)
        val sheetPath = target.resolve("assets/game/sprites.png")
        Files.createDirectories(sheetPath.parent)
        val sheet = BufferedImage(sheetWidth, sheetHeight, BufferedImage.TYPE_INT_ARGB)
        if (!ImageIO.write(sheet, "png", sheetPath.toFile())) {
            throw IOException("No PNG encoder is available to create the spritesheet.")
        }

        val palettePath = target.resolve("assets/game/palette.txt")
        Files.writeString(palettePath, PaletteFormat.format(palette))
        Files.writeString(
            target.resolve("assets/game/tileflags.txt"),
            TileFlagsFormat.format(TileFlagData(emptyList())),
        )
        Files.writeString(
            target.resolve("assets/game/tilemap.txt"),
            TileMapFormat.format(
                TileMap(
                    mapWidth,
                    mapHeight,
                    IntArray(mapWidth * mapHeight) { TileMap.EMPTY },
                    tilemapTileWidth,
                    tilemapTileHeight,
                ),
            ),
        )
        Files.writeString(
            target.resolve("settings.gradle"),
            "rootProject.name = '${projectName.replace("'", "\\'")}'\n",
        )
        val configuration = Properties().apply {
            setProperty("screen.width", screenWidth.toString())
            setProperty("screen.height", screenHeight.toString())
            setProperty("tilemap.width", mapWidth.toString())
            setProperty("tilemap.height", mapHeight.toString())
            setProperty("tilemap.tile.width", tilemapTileWidth.toString())
            setProperty("tilemap.tile.height", tilemapTileHeight.toString())
            setProperty("version", "1.0.0")
        }
        Files.newOutputStream(target.resolve("assets/game/konsole.properties")).use {
            configuration.store(it, "Konsole game configuration")
        }
        Files.writeString(
            target.resolve(PROJECT_METADATA_FILE),
            "$PROJECT_FORMAT_VERSION_KEY=$CURRENT_PROJECT_FORMAT_VERSION\n" +
                "$PROJECT_RELEASE_VERSION_KEY=$currentReleaseVersion\n",
        )
        return ProjectRepository.openProject(target, currentReleaseVersion = currentReleaseVersion)
    } catch (error: Exception) {
        target.toFile().deleteRecursively()
        throw error
    }
}

private fun copyProjectTemplate(template: Path, target: Path) {
    Files.walk(template).use { paths ->
        paths.forEach { source ->
            val relative = template.relativize(source)
            if (relative.toString().isEmpty()) return@forEach
            require(!Files.isSymbolicLink(source)) {
                "Project template must not contain symbolic links: $relative"
            }
            val destination = target.resolve(relative.toString())
            if (Files.isDirectory(source, LinkOption.NOFOLLOW_LINKS)) {
                Files.createDirectories(destination)
            } else if (Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)) {
                Files.createDirectories(destination.parent)
                Files.copy(source, destination, StandardCopyOption.COPY_ATTRIBUTES)
            }
        }
    }
}
