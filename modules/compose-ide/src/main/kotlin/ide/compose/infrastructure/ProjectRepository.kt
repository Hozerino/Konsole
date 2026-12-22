package ide.compose.infrastructure

import ide.compose.application.ports.ProjectWorkspace
import ide.compose.domain.ProjectAsset
import ide.compose.domain.ProjectAssetKind
import ide.compose.domain.ProjectSettings
import ide.compose.domain.ProjectTreeNode
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.util.Properties
import konsole.PaletteEntry

/** File-system-backed workspace facade for one project root. */
class ProjectRepository private constructor(override val root: Path) : ProjectWorkspace {
    override val projectName: String by lazy { readProjectName() }
    override val projectVersion: String by lazy { readProjectVersion() }
    override val sourcePath: Path = root.resolve("src/main/kotlin/game/FakeGame.kt")
    override val spritesheetPath: Path = root.resolve("assets/game/sprites.png")
    override val palettePath: Path = root.resolve("assets/game/palette.txt")
    override val tileFlagsPath: Path = root.resolve("assets/game/tileflags.txt")
    override val tileMapPath: Path = root.resolve("assets/game/tilemap.txt")
    val propertiesPath: Path = spritesheetPath.parent.resolve("konsole.properties")
    private val sourceDirectory: Path = sourcePath.parent

    private val pathPolicy = ProjectPathPolicy(root)
    private val sourceStore = ProjectSourceStore(root, sourceDirectory, pathPolicy)
    private val configurationStore = ProjectConfigurationStore(propertiesPath, tileMapPath, pathPolicy)

    override fun sourceFiles(): List<String> = sourceStore.sourceFiles()

    override fun readSource(projectRelativePath: String): String =
        sourceStore.readSource(projectRelativePath)

    fun saveSource(projectRelativePath: String, source: String) {
        sourceStore.saveSource(projectRelativePath, source)
    }

    override fun createSourceFile(fileName: String): String = sourceStore.createSourceFile(fileName)

    override fun projectTree(): List<ProjectTreeNode> = sourceStore.projectTree()

    override fun renameSourceEntry(projectRelativePath: String, newName: String): String =
        sourceStore.renameSourceEntry(projectRelativePath, newName)

    override fun deleteSourceEntry(projectRelativePath: String) {
        sourceStore.deleteSourceEntry(projectRelativePath)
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
        return pathPolicy.toProjectRelativePath(path)
    }

    override fun readTextAsset(kind: ide.compose.domain.ProjectAssetKind): String {
        val path = resolveTextAssetPath(kind)
        require(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
            "The selected project asset does not exist."
        }
        return Files.readString(path)
    }

    override fun saveEditorDocument(projectRelativePath: String, content: String) {
        val propertiesRelativePath = pathPolicy.toProjectRelativePath(propertiesPath)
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

    /**
     * The only project files exposed to the user: the game code tree plus the
     * spritesheet, palette, and game configuration. Gradle, wrapper, and
     * dependency files stay hidden.
     */
    override fun projectAssets(): List<ide.compose.domain.ProjectAsset> = buildList {
        add(ide.compose.domain.ProjectAsset("sprites.png", pathPolicy.toProjectRelativePath(spritesheetPath), ide.compose.domain.ProjectAssetKind.SPRITESHEET))
        add(ide.compose.domain.ProjectAsset("tilemap.txt", pathPolicy.toProjectRelativePath(tileMapPath), ide.compose.domain.ProjectAssetKind.TILEMAP))
        add(ide.compose.domain.ProjectAsset("tileflags.txt", pathPolicy.toProjectRelativePath(tileFlagsPath), ide.compose.domain.ProjectAssetKind.TILEFLAGS))
        add(ide.compose.domain.ProjectAsset("palette.txt", pathPolicy.toProjectRelativePath(palettePath), ide.compose.domain.ProjectAssetKind.PALETTE))
        add(ide.compose.domain.ProjectAsset("konsole.properties", pathPolicy.toProjectRelativePath(propertiesPath), ide.compose.domain.ProjectAssetKind.PROPERTIES))
    }.filter { asset ->
        Files.isRegularFile(root.resolve(asset.path), LinkOption.NOFOLLOW_LINKS) &&
            !pathPolicy.hasSymlinkFromRoot(root.resolve(asset.path))
    }

    override fun readSettings(): ProjectSettings = configurationStore.readSettings()

    override fun saveSettings(settings: ProjectSettings) {
        configurationStore.saveSettings(settings)
    }

    override fun saveProjectProperties(content: String): ProjectSettings =
        configurationStore.saveProjectProperties(content)

    fun readMapSize(): Pair<Int, Int> = configurationStore.readMapSize()

    fun resizeMap(settings: ProjectSettings) {
        configurationStore.resizeMap(settings)
    }

    private fun resolveTextAssetPath(kind: ProjectAssetKind): Path {
        val path = when (kind) {
            ProjectAssetKind.PALETTE -> palettePath
            ProjectAssetKind.TILEFLAGS -> tileFlagsPath
            ProjectAssetKind.TILEMAP -> tileMapPath
            ProjectAssetKind.PROPERTIES -> propertiesPath
            ProjectAssetKind.SPRITESHEET ->
                throw IllegalArgumentException("The spritesheet is not a text asset.")
        }
        require(!pathPolicy.hasSymlinkFromRoot(path)) {
            "The selected project asset cannot be a symbolic link."
        }
        return path
    }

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

    companion object {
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
        ): ProjectRepository = createProjectFiles(
            projectsDirectory = projectsDirectory,
            projectName = projectName,
            templateDirectory = templateDirectory,
            screenWidth = screenWidth,
            screenHeight = screenHeight,
            sheetWidth = sheetWidth,
            sheetHeight = sheetHeight,
            palette = palette,
            mapWidth = mapWidth,
            mapHeight = mapHeight,
            tilemapTileWidth = tilemapTileWidth,
            tilemapTileHeight = tilemapTileHeight,
            currentReleaseVersion = currentReleaseVersion,
        )

        fun openProject(
            projectPath: Path,
            migrateLegacy: Boolean = false,
            bundledEngineLibrary: Path? = null,
            currentReleaseVersion: String = DEFAULT_RELEASE_VERSION,
            openWithoutUpdating: Boolean = false,
            forceUpdate: Boolean = false,
        ): ProjectRepository {
            val root = projectPath.toAbsolutePath().normalize()
            val validationError = validateProjectRoot(root)
            if (validationError != null) throw IllegalArgumentException(validationError)
            if (requiresMigration(root, currentReleaseVersion) || forceUpdate) {
                require(forceUpdate || migrateLegacy || openWithoutUpdating) {
                    "This is an older project. Confirm migration before opening it."
                }
                if (migrateLegacy || forceUpdate) {
                    migrateProject(root, bundledEngineLibrary, currentReleaseVersion)
                }
            }
            return ProjectRepository(root)
        }

        fun requiresMigration(
            projectPath: Path,
            currentReleaseVersion: String = DEFAULT_RELEASE_VERSION,
        ): Boolean = requiresProjectMigration(projectPath, currentReleaseVersion)

        fun validateProjectRoot(root: Path): String? = validateProjectRootFiles(root)

        internal fun fromRoot(root: Path): ProjectRepository =
            ProjectRepository(root.toAbsolutePath().normalize())
    }
}
