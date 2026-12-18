package ide.compose.infrastructure

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.LinkOption
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardOpenOption
import java.nio.file.FileVisitResult
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributes
import java.awt.image.BufferedImage
import java.io.IOException
import java.io.StringReader
import java.util.Properties
import ide.compose.application.ports.ProjectWorkspace
import kotlin.math.min
import javax.imageio.ImageIO
import konsole.PaletteEntry
import konsole.PaletteFormat
import konsole.TileFlagData
import konsole.TileFlagsFormat
import konsole.TileMap
import konsole.TileMapFormat

class ProjectRepository private constructor(override val root: Path) : ProjectWorkspace {
    override val projectName: String by lazy { readProjectName() }
    override val projectVersion: String by lazy { readProjectVersion() }
    override val sourcePath: Path = resolveGameSourcePath()
    override val spritesheetPath: Path = root.resolve("assets/game/sprites.png")
    override val palettePath: Path = root.resolve("assets/game/palette.txt")
    override val tileFlagsPath: Path = root.resolve("assets/game/tileflags.txt")
    override val tileMapPath: Path = root.resolve("assets/game/tilemap.txt")
    val propertiesPath: Path = spritesheetPath.parent.resolve("konsole.properties")
    private val sourceDirectory: Path = sourcePath.parent

    private fun resolveGameSourcePath(): Path {
        val reflected = findGameImplementations(root)
            .singleOrNull()
            ?.relativePath
            ?.let { root.resolve(it).normalize() }
            ?.takeIf { Files.isRegularFile(it, LinkOption.NOFOLLOW_LINKS) && !hasSymlinkFromRoot(it) }
        if (reflected != null) return reflected

        val conventional = root.resolve("src/main/kotlin/game/KGame.kt")
        if (Files.isRegularFile(conventional, LinkOption.NOFOLLOW_LINKS) &&
            !hasSymlinkFromRoot(conventional)
        ) {
            return conventional
        }

        val sourceRoot = root.resolve("src/main/kotlin")
        if (Files.isDirectory(sourceRoot, LinkOption.NOFOLLOW_LINKS) &&
            !Files.isSymbolicLink(sourceRoot)
        ) {
            val firstSource = mutableListOf<Path>()
            Files.walkFileTree(sourceRoot, object : SimpleFileVisitor<Path>() {
                override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                    if (dir != sourceRoot && (attrs.isSymbolicLink || Files.isSymbolicLink(dir))) {
                        return FileVisitResult.SKIP_SUBTREE
                    }
                    return FileVisitResult.CONTINUE
                }

                override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                    if (attrs.isRegularFile && !attrs.isSymbolicLink &&
                        file.fileName.toString().endsWith(".kt")
                    ) {
                        firstSource.add(file)
                    }
                    return FileVisitResult.CONTINUE
                }
            })
            firstSource.sortedBy { it.toString() }.firstOrNull()?.let { return it }
        }
        return root.resolve("src/main/kotlin/game/KGame.kt")
    }

    override fun sourceFiles(): List<String> = Files.walk(sourceDirectory).use { paths ->
        paths.filter { path ->
            path != sourceDirectory &&
                path.startsWith(sourceDirectory) &&
                !hasSymlinkFromRoot(path) &&
                Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) &&
                isEditorTextFile(path.fileName.toString())
        }.map(::toProjectRelativePath).sorted().toList()
    }

    override fun readSource(projectRelativePath: String): String =
        Files.readString(resolveReadableSourcePath(projectRelativePath))

    fun saveSource(projectRelativePath: String, source: String) {
        Files.writeString(resolveSourcePath(projectRelativePath), source)
    }

    override fun textAssetPath(kind: ide.compose.domain.ProjectAssetKind): String {
        val path = when (kind) {
            ide.compose.domain.ProjectAssetKind.PALETTE -> palettePath
            ide.compose.domain.ProjectAssetKind.TILEFLAGS -> tileFlagsPath
            ide.compose.domain.ProjectAssetKind.TILEMAP -> tileMapPath
            ide.compose.domain.ProjectAssetKind.PROPERTIES -> propertiesPath
            ide.compose.domain.ProjectAssetKind.SPRITESHEET ->
                throw IllegalArgumentException("The spritesheet is not a text asset.")
        }
        return toProjectRelativePath(path)
    }

    override fun readTextAsset(kind: ide.compose.domain.ProjectAssetKind): String {
        val path = resolveTextAssetPath(kind)
        require(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
            "The selected project asset does not exist."
        }
        return Files.readString(path)
    }

    override fun saveEditorDocument(projectRelativePath: String, content: String) {
        val propertiesRelativePath = toProjectRelativePath(propertiesPath)
        if (projectRelativePath == propertiesRelativePath) {
            val path = resolveTextAssetPath(ide.compose.domain.ProjectAssetKind.PROPERTIES)
            require(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                "The selected project asset does not exist."
            }
            Files.writeString(path, content)
        } else {
            saveSource(projectRelativePath, content)
        }
    }

    override fun createSourceFile(fileName: String): String {
        require(fileName.matches(Regex("[A-Za-z][A-Za-z0-9_]*\\.kt"))) {
            "Use a Kotlin filename containing only letters, numbers, and underscores."
        }
        require(!hasSymlinkFromRoot(sourceDirectory)) {
            "The game source folder cannot contain symbolic links."
        }
        Files.createDirectories(sourceDirectory)
        val target = sourceDirectory.resolve(fileName)
        Files.writeString(
            target,
            "package game\n\n",
            StandardOpenOption.CREATE_NEW,
            StandardOpenOption.WRITE,
        )
        return toProjectRelativePath(target)
    }

    override fun projectTree(): List<ide.compose.domain.ProjectTreeNode> {
        if (!Files.isDirectory(sourceDirectory, LinkOption.NOFOLLOW_LINKS) ||
            hasSymlinkFromRoot(sourceDirectory)
        ) {
            return emptyList()
        }
        val tree = TreeBranch("", "", true)
        Files.walk(sourceDirectory).use { paths ->
            paths.filter { path ->
                path != sourceDirectory &&
                    !hasSymlinkFromRoot(path) &&
                    (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS) ||
                        Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) &&
                        isEditorTextFile(path.fileName.toString()))
            }.forEach { addTreePath(tree, it, sourceDirectory) }
        }
        return tree.children.values
            .sortedWith(compareBy<TreeBranch> { !it.isDirectory }.thenBy { it.name.lowercase() })
            .map(TreeBranch::toNode)
    }

    /**
     * The only project files exposed to the user: the game code tree plus the
     * spritesheet, palette, and game configuration. Gradle, wrapper, and
     * dependency files stay hidden.
     */
    override fun projectAssets(): List<ide.compose.domain.ProjectAsset> = buildList {
        add(ide.compose.domain.ProjectAsset("sprites.png", toProjectRelativePath(spritesheetPath), ide.compose.domain.ProjectAssetKind.SPRITESHEET))
        add(ide.compose.domain.ProjectAsset("tilemap.txt", toProjectRelativePath(tileMapPath), ide.compose.domain.ProjectAssetKind.TILEMAP))
        add(ide.compose.domain.ProjectAsset("tileflags.txt", toProjectRelativePath(tileFlagsPath), ide.compose.domain.ProjectAssetKind.TILEFLAGS))
        add(ide.compose.domain.ProjectAsset("palette.txt", toProjectRelativePath(palettePath), ide.compose.domain.ProjectAssetKind.PALETTE))
        add(ide.compose.domain.ProjectAsset("konsole.properties", toProjectRelativePath(propertiesPath), ide.compose.domain.ProjectAssetKind.PROPERTIES))
    }.filter { asset ->
        Files.isRegularFile(root.resolve(asset.path), LinkOption.NOFOLLOW_LINKS) &&
            !hasSymlinkFromRoot(root.resolve(asset.path))
    }

    override fun readSettings(): ide.compose.domain.ProjectSettings {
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

    override fun saveSettings(settings: ide.compose.domain.ProjectSettings) {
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

    override fun saveProjectProperties(content: String): ide.compose.domain.ProjectSettings {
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

    private fun resolveSourcePath(projectRelativePath: String): Path {
        val candidate = root.resolve(projectRelativePath).normalize()
        require(candidate.startsWith(sourceDirectory) && candidate.fileName.toString().endsWith(".kt")) {
            "Only Kotlin source files in the project source folder can be edited."
        }
        require(!hasSymlinkFromRoot(candidate) &&
            Files.isRegularFile(candidate, LinkOption.NOFOLLOW_LINKS)
        ) {
            "The selected source file does not exist."
        }
        return candidate
    }

    private fun resolveReadableSourcePath(projectRelativePath: String): Path {
        val candidate = root.resolve(projectRelativePath).normalize()
        require(
            candidate.startsWith(sourceDirectory) &&
                isEditorTextFile(candidate.fileName.toString()),
        ) {
            "Only Kotlin source and text files in the project source folder can be opened."
        }
        require(!hasSymlinkFromRoot(candidate) &&
            Files.isRegularFile(candidate, LinkOption.NOFOLLOW_LINKS)
        ) {
            "The selected source file does not exist."
        }
        return candidate
    }

    private fun isEditorTextFile(fileName: String): Boolean =
        fileName.endsWith(".kt") || fileName.endsWith(".txt", ignoreCase = true)

    private fun resolveTextAssetPath(kind: ide.compose.domain.ProjectAssetKind): Path {
        val path = when (kind) {
            ide.compose.domain.ProjectAssetKind.PALETTE -> palettePath
            ide.compose.domain.ProjectAssetKind.TILEFLAGS -> tileFlagsPath
            ide.compose.domain.ProjectAssetKind.TILEMAP -> tileMapPath
            ide.compose.domain.ProjectAssetKind.PROPERTIES -> propertiesPath
            ide.compose.domain.ProjectAssetKind.SPRITESHEET ->
                throw IllegalArgumentException("The spritesheet is not a text asset.")
        }
        require(!hasSymlinkFromRoot(path)) {
            "The selected project asset cannot be a symbolic link."
        }
        return path
    }

    override fun renameSourceEntry(projectRelativePath: String, newName: String): String {
        val source = resolveSourceEntry(projectRelativePath)
        val isDirectory = Files.isDirectory(source, LinkOption.NOFOLLOW_LINKS)
        val validName = if (isDirectory) {
            newName.matches(Regex("[A-Za-z][A-Za-z0-9_]*"))
        } else {
            newName.matches(Regex("[A-Za-z][A-Za-z0-9_]*\\.kt"))
        }
        require(validName) {
            if (isDirectory) {
                "Use a folder name containing only letters, numbers, and underscores."
            } else {
                "Use a Kotlin filename containing only letters, numbers, and underscores."
            }
        }
        require(!containsGameEntryPoint(source)) {
            "The game entry point ${sourcePath.fileName} cannot be renamed."
        }
        val target = source.resolveSibling(newName)
        Files.move(source, target)
        return toProjectRelativePath(target)
    }

    override fun deleteSourceEntry(projectRelativePath: String) {
        val target = resolveSourceEntry(projectRelativePath)
        require(!containsGameEntryPoint(target)) {
            "The game entry point ${sourcePath.fileName} cannot be deleted."
        }
        Files.walkFileTree(target, object : SimpleFileVisitor<Path>() {
            override fun visitFile(file: Path, attributes: BasicFileAttributes): FileVisitResult {
                Files.delete(file)
                return FileVisitResult.CONTINUE
            }

            override fun postVisitDirectory(dir: Path, error: java.io.IOException?): FileVisitResult {
                if (error != null) throw error
                Files.delete(dir)
                return FileVisitResult.CONTINUE
            }
        })
    }

    private fun resolveSourceEntry(projectRelativePath: String): Path {
        val candidate = root.resolve(projectRelativePath).normalize()
        require(candidate.startsWith(sourceDirectory) && candidate != sourceDirectory) {
            "Only files and folders inside the game source folder can be changed."
        }
        require(!hasSymlinkFromRoot(candidate) &&
            (Files.isDirectory(candidate, LinkOption.NOFOLLOW_LINKS) ||
                Files.isRegularFile(candidate, LinkOption.NOFOLLOW_LINKS) &&
                candidate.fileName.toString().endsWith(".kt"))
        ) {
            "The selected game source file or folder does not exist."
        }
        return candidate
    }

    private fun containsGameEntryPoint(path: Path): Boolean =
        sourcePath.startsWith(path) && Files.exists(sourcePath, LinkOption.NOFOLLOW_LINKS)

    private fun readProjectName(): String {
        val settings = root.resolve("settings.gradle")
        val configured = runCatching {
            if (!Files.isRegularFile(settings)) return@runCatching null
            ROOT_PROJECT_NAME.find(Files.readString(settings))?.groupValues?.getOrNull(1)
        }.getOrNull()?.trim()
        return configured?.takeIf { it.isNotEmpty() }
            ?: root.fileName?.toString()?.takeIf { it.isNotBlank() }
            ?: "Project"
    }

    private fun readProjectVersion(): String {
        val metadataPath = root.resolve(".kproject")
        val version = runCatching {
            if (!Files.isRegularFile(metadataPath)) return@runCatching null
            val metadata = Properties()
            Files.newInputStream(metadataPath).use(metadata::load)
            metadata.getProperty(PROJECT_RELEASE_VERSION_KEY)
        }.getOrNull()?.trim()?.removePrefix("v")
        return version?.takeIf { it.isNotEmpty() } ?: "—"
    }

    private fun hasSymlinkFromRoot(path: Path): Boolean {
        val normalized = path.toAbsolutePath().normalize()
        if (!normalized.startsWith(root)) return true
        var current = root
        for (segment in root.relativize(normalized)) {
            current = current.resolve(segment)
            if (Files.isSymbolicLink(current)) return true
        }
        return false
    }

    private fun toProjectRelativePath(path: Path): String =
        root.relativize(path).toString().replace('\\', '/')

    private fun addTreePath(tree: TreeBranch, path: Path, base: Path = root) {
        val relative = base.relativize(path.normalize())
        var current = tree
        var currentPath = base
        relative.forEachIndexed { index, segment ->
            currentPath = currentPath.resolve(segment)
            val name = segment.toString()
            val isDirectory = index < relative.nameCount - 1 ||
                Files.isDirectory(currentPath, LinkOption.NOFOLLOW_LINKS)
            val projectPath = toProjectRelativePath(currentPath)
            current = current.children.getOrPut(name) {
                TreeBranch(name, projectPath, isDirectory)
            }
        }
    }

    companion object {
        private const val ENGINE_LIBRARY = "konsole_runner.jar"
        private const val PROJECT_METADATA_FILE = ".kproject"
        private const val LEGACY_PROJECT_METADATA_FILE = ".konsole-project"
        private const val PROJECT_FORMAT_VERSION_KEY = "project.format.version"
        private const val PROJECT_RELEASE_VERSION_KEY = "project.release.version"
        private const val CURRENT_PROJECT_FORMAT_VERSION = 3
        const val DEFAULT_RELEASE_VERSION = "0.0.1"
        private val ROOT_PROJECT_NAME = Regex("""rootProject\.name\s*=\s*['"]([^'"]+)['"]""")

        fun createProject(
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
            currentReleaseVersion: String = DEFAULT_RELEASE_VERSION,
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
                val templateIssue = templateValidationError(template)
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
                // The project was just copied from the starter template and has
                // not been compiled yet. Its entry source is resolved lazily;
                // the IDE's prepare step compiles the classes used by later
                // reflection-based validation.
                return ProjectRepository(target)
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

        fun openProject(
            projectPath: Path,
            migrateLegacy: Boolean = false,
            bundledEngineLibrary: Path? = null,
            currentReleaseVersion: String = DEFAULT_RELEASE_VERSION,
        ): ProjectRepository {
            val root = projectPath.toAbsolutePath().normalize()
            val validationError = validateProjectRoot(root)
            if (validationError != null) throw IllegalArgumentException(validationError)
            if (requiresMigration(root, currentReleaseVersion)) {
                require(migrateLegacy) {
                    "This is an older project. Confirm migration before opening it."
                }
                migrateProject(root, bundledEngineLibrary, currentReleaseVersion)
            }
            return ProjectRepository(root)
        }

        fun requiresMigration(
            projectPath: Path,
            currentReleaseVersion: String = DEFAULT_RELEASE_VERSION,
        ): Boolean {
            val currentVersion = parseReleaseVersion(currentReleaseVersion)
                ?: throw IllegalArgumentException("Invalid IDE release version: $currentReleaseVersion.")
            val root = projectPath.toAbsolutePath().normalize()
            val validationError = validateProjectRoot(root)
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

        private fun migrateProject(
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
        private fun upgradeBuildScript(path: Path) {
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

        private fun writeProjectVersion(path: Path, formatVersion: Int, releaseVersion: String) {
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

        private fun parseReleaseVersion(value: String): List<Int>? {
            val normalized = value.removePrefix("v")
            if (!normalized.matches(Regex("[0-9]+(\\.[0-9]+)*"))) return null
            return normalized.split('.').map { it.toIntOrNull() ?: return null }
        }

        private fun compareReleaseVersions(left: List<Int>, right: List<Int>): Int {
            val length = maxOf(left.size, right.size)
            for (index in 0 until length) {
                val comparison = (left.getOrElse(index) { 0 }).compareTo(right.getOrElse(index) { 0 })
                if (comparison != 0) return comparison
            }
            return 0
        }

        private fun formatReleaseVersion(version: List<Int>): String = version.joinToString(".")

        private fun writeIfMissing(path: Path, content: String) {
            if (Files.exists(path, LinkOption.NOFOLLOW_LINKS)) {
                require(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
                    "Cannot migrate project: ${path.fileName} is not a regular file."
                }
                return
            }
            Files.writeString(path, content, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)
        }

        private fun replaceEngineLibrary(source: Path, target: Path) {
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

        private fun writeProperties(path: Path, properties: Properties) {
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

        fun validateProjectRoot(root: Path): String? {
            if (!Files.isDirectory(root)) return "Selected folder does not exist."

            for (required in listOf(
                listOf("build.gradle", "build.gradle.kts"),
                listOf("settings.gradle", "settings.gradle.kts"),
            )) {
                if (required.none { Files.isRegularFile(root.resolve(it)) }) {
                    return "Missing required Gradle file: ${required.joinToString(" or ")}"
                }
            }
            if (!Files.isRegularFile(root.resolve("gradlew.bat")) &&
                !Files.isRegularFile(root.resolve("gradlew"))
            ) {
                return "Missing Gradle wrapper (gradlew.bat or gradlew)."
            }

            // Reflection is authoritative once the project has compiled output.
            // A project that has never been built has no classes to inspect, so
            // its source tree is checked instead and the IDE compiles it after
            // opening. This keeps freshly copied or cleaned projects openable
            // without parsing source text.
            if (hasCompiledClasses(root)) {
                val gameImplementations = findGameImplementations(root)
                if (gameImplementations.isEmpty()) {
                    return "Project must define exactly one class that implements the Game interface, " +
                        "but found none."
                }
                if (gameImplementations.size > 1) {
                    val declarations = gameImplementations.joinToString(", ") {
                        "${it.className} (${it.relativePath})"
                    }
                    return "Project must define exactly one class that implements the Game interface, " +
                        "but found ${gameImplementations.size}: $declarations"
                }
            } else if (!hasGameSource(root)) {
                return "Project must define exactly one class that implements the Game interface, " +
                    "but found none."
            }

            val bundledSprites = root.resolve("assets/game/sprites.png")
            if (!Files.isRegularFile(bundledSprites)) {
                return "Missing required spritesheet: assets/game/sprites.png"
            }
            val libraries = root.resolve("libs")
            if (!Files.isDirectory(libraries)) return "Missing required folder: libs"
            if (!Files.isRegularFile(libraries.resolve(ENGINE_LIBRARY))) {
                return "Missing required library: libs/$ENGINE_LIBRARY"
            }
            return null
        }

        /**
         * Checks the parts of a starter template that project creation needs but
         * does not generate itself. The spritesheet, palette, and project
         * configuration are written by [createProject], so they may be absent.
         */
        private fun templateValidationError(template: Path): String? {
            if (!Files.isRegularFile(template.resolve("build.gradle")) &&
                !Files.isRegularFile(template.resolve("build.gradle.kts"))
            ) {
                return "missing build.gradle"
            }
            if (!Files.isRegularFile(template.resolve("settings.gradle")) &&
                !Files.isRegularFile(template.resolve("settings.gradle.kts"))
            ) {
                return "missing settings.gradle"
            }
            if (!Files.isRegularFile(template.resolve("gradlew.bat")) &&
                !Files.isRegularFile(template.resolve("gradlew"))
            ) {
                return "missing the Gradle wrapper (gradlew.bat or gradlew)"
            }
            if (!Files.isRegularFile(template.resolve("gradle/wrapper/gradle-wrapper.jar")) ||
                !Files.isRegularFile(template.resolve("gradle/wrapper/gradle-wrapper.properties"))
            ) {
                return "missing the Gradle wrapper files under gradle/wrapper"
            }
            if (!hasGameSource(template)) {
                return "missing game source under src/main/kotlin"
            }
            if (!Files.isRegularFile(template.resolve("libs/$ENGINE_LIBRARY"))) {
                return "missing libs/$ENGINE_LIBRARY"
            }
            return null
        }

        internal fun fromRoot(root: Path): ProjectRepository =
            ProjectRepository(root.toAbsolutePath().normalize())
    }

    private class TreeBranch(
        val name: String,
        val path: String,
        val isDirectory: Boolean,
        val children: MutableMap<String, TreeBranch> = linkedMapOf(),
    ) {
        fun toNode(): ide.compose.domain.ProjectTreeNode =
            ide.compose.domain.ProjectTreeNode(
                name = name,
                path = path,
                isDirectory = isDirectory,
                children = children.values
                    .sortedWith(compareBy<TreeBranch> { !it.isDirectory }.thenBy { it.name.lowercase() })
                    .map(TreeBranch::toNode),
            )
    }
}
