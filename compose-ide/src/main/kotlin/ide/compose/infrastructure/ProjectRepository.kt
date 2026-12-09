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
import java.util.Properties
import javax.imageio.ImageIO
import konsole.PaletteEntry
import konsole.PaletteFormat

class ProjectRepository private constructor(val root: Path) {
    /** True for the repository's own `core/...` source layout, false for a bundled game project. */
    val isRepositoryProject: Boolean =
        Files.isRegularFile(root.resolve("core/src/main/kotlin/game/FakeGame.kt"))

    /** True for a bundled game project. */
    val isBundledProject: Boolean = !isRepositoryProject

    val sourcePath: Path = if (isBundledProject) {
        root.resolve("src/main/kotlin/game/FakeGame.kt")
    } else {
        root.resolve("core/src/main/kotlin/game/FakeGame.kt")
    }
    val spritesheetPath: Path = if (isBundledProject) {
        root.resolve("assets/game/sprites.png")
    } else {
        root.resolve("core/src/main/resources/game/sprites.png")
    }
    val palettePath: Path = if (isBundledProject) {
        root.resolve("assets/game/palette.txt")
    } else {
        root.resolve("core/src/main/resources/game/palette.txt")
    }
    val propertiesPath: Path = spritesheetPath.parent.resolve("konsole.properties")
    private val sourceDirectory: Path = sourcePath.parent

    fun sourceFiles(): List<String> = Files.walk(sourceDirectory).use { paths ->
        paths.filter { path ->
            path != sourceDirectory &&
                path.startsWith(sourceDirectory) &&
                !hasSymlinkFromRoot(path) &&
                Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) &&
                path.fileName.toString().endsWith(".kt")
        }.map(::toProjectRelativePath).sorted().toList()
    }

    fun readSource(projectRelativePath: String): String = Files.readString(resolveSourcePath(projectRelativePath))

    fun saveSource(projectRelativePath: String, source: String) {
        Files.writeString(resolveSourcePath(projectRelativePath), source)
    }

    fun textAssetPath(kind: ide.compose.domain.ProjectAssetKind): String {
        val path = when (kind) {
            ide.compose.domain.ProjectAssetKind.PALETTE -> palettePath
            ide.compose.domain.ProjectAssetKind.PROPERTIES -> propertiesPath
            ide.compose.domain.ProjectAssetKind.SPRITESHEET ->
                throw IllegalArgumentException("The spritesheet is not a text asset.")
        }
        return toProjectRelativePath(path)
    }

    fun readTextAsset(kind: ide.compose.domain.ProjectAssetKind): String {
        val path = resolveTextAssetPath(kind)
        require(Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) {
            "The selected project asset does not exist."
        }
        return Files.readString(path)
    }

    fun saveEditorDocument(projectRelativePath: String, content: String) {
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

    fun createSourceFile(fileName: String): String {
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

    fun projectTree(): List<ide.compose.domain.ProjectTreeNode> {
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
                        path.fileName.toString().endsWith(".kt"))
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
    fun projectAssets(): List<ide.compose.domain.ProjectAsset> = buildList {
        add(ide.compose.domain.ProjectAsset("sprites.png", toProjectRelativePath(spritesheetPath), ide.compose.domain.ProjectAssetKind.SPRITESHEET))
        add(ide.compose.domain.ProjectAsset("palette.txt", toProjectRelativePath(palettePath), ide.compose.domain.ProjectAssetKind.PALETTE))
        add(ide.compose.domain.ProjectAsset("konsole.properties", toProjectRelativePath(propertiesPath), ide.compose.domain.ProjectAssetKind.PROPERTIES))
    }.filter { asset ->
        Files.isRegularFile(root.resolve(asset.path), LinkOption.NOFOLLOW_LINKS) &&
            !hasSymlinkFromRoot(root.resolve(asset.path))
    }

    fun readSettings(): ide.compose.domain.ProjectSettings {
        val defaults = ide.compose.domain.ProjectSettings()
        if (!Files.isRegularFile(propertiesPath, LinkOption.NOFOLLOW_LINKS) ||
            hasSymlinkFromRoot(propertiesPath)
        ) {
            return defaults
        }
        val properties = Properties()
        Files.newInputStream(propertiesPath).use(properties::load)
        return ide.compose.domain.ProjectSettings(
            screenWidth = properties.getProperty("screen.width")
                ?.toIntOrNull()
                ?.takeIf { it in 16..2048 }
                ?: defaults.screenWidth,
            screenHeight = properties.getProperty("screen.height")
                ?.toIntOrNull()
                ?.takeIf { it in 16..2048 }
                ?: defaults.screenHeight,
        )
    }

    fun saveSettings(settings: ide.compose.domain.ProjectSettings) {
        require(settings.screenWidth in 16..2048 && settings.screenHeight in 16..2048) {
            "Game resolution dimensions must be between 16 and 2048 pixels."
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
        Files.createDirectories(propertiesPath.parent)
        Files.newOutputStream(propertiesPath).use {
            properties.store(it, "Konsole game configuration")
        }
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

    private fun resolveTextAssetPath(kind: ide.compose.domain.ProjectAssetKind): Path {
        val path = when (kind) {
            ide.compose.domain.ProjectAssetKind.PALETTE -> palettePath
            ide.compose.domain.ProjectAssetKind.PROPERTIES -> propertiesPath
            ide.compose.domain.ProjectAssetKind.SPRITESHEET ->
                throw IllegalArgumentException("The spritesheet is not a text asset.")
        }
        require(!hasSymlinkFromRoot(path)) {
            "The selected project asset cannot be a symbolic link."
        }
        return path
    }

    fun renameSourceEntry(projectRelativePath: String, newName: String): String {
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
            "The game entry point FakeGame.kt cannot be renamed."
        }
        val target = source.resolveSibling(newName)
        Files.move(source, target)
        return toProjectRelativePath(target)
    }

    fun deleteSourceEntry(projectRelativePath: String) {
        val target = resolveSourceEntry(projectRelativePath)
        require(!containsGameEntryPoint(target)) {
            "The game entry point FakeGame.kt cannot be deleted."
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

    private fun containsGameEntryPoint(path: Path): Boolean {
        val gameEntryPoint = sourceDirectory.resolve("FakeGame.kt")
        return (path == gameEntryPoint || gameEntryPoint.startsWith(path)) &&
            Files.exists(gameEntryPoint, LinkOption.NOFOLLOW_LINKS)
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
        private const val ENGINE_LIBRARY = "Konsole-1.0.0.jar"

        fun createProject(
            projectsDirectory: Path,
            projectName: String,
            templateDirectory: Path,
            screenWidth: Int,
            screenHeight: Int,
            sheetWidth: Int,
            sheetHeight: Int,
            palette: List<PaletteEntry>,
        ): ProjectRepository {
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
                    target.resolve("settings.gradle"),
                    "rootProject.name = '${projectName.replace("'", "\\'")}'\n",
                )
                val configuration = Properties().apply {
                    setProperty("screen.width", screenWidth.toString())
                    setProperty("screen.height", screenHeight.toString())
                    setProperty("version", "1.0.0")
                }
                Files.newOutputStream(target.resolve("assets/game/konsole.properties")).use {
                    configuration.store(it, "Konsole game configuration")
                }
                return openProject(target)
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

        fun openProject(projectPath: Path): ProjectRepository {
            val root = projectPath.toAbsolutePath().normalize()
            val validationError = validateProjectRoot(root)
            if (validationError != null) throw IllegalArgumentException(validationError)
            return ProjectRepository(root)
        }

        fun validateProjectRoot(root: Path): String? {
            if (!Files.isDirectory(root)) return "Selected folder does not exist."

            val repositoryProject = Files.isRegularFile(
                root.resolve("core/src/main/kotlin/game/FakeGame.kt"),
            )
            if (!repositoryProject) {
                val bundledSource = root.resolve("src/main/kotlin/game/FakeGame.kt")
                val bundledSprites = root.resolve("assets/game/sprites.png")
                val looksBundled = Files.isRegularFile(bundledSource) ||
                    Files.isDirectory(root.resolve("libs")) ||
                    Files.isRegularFile(root.resolve("build.gradle")) ||
                    Files.isRegularFile(root.resolve("build.gradle.kts")) ||
                    Files.isRegularFile(root.resolve("settings.gradle")) ||
                    Files.isRegularFile(root.resolve("settings.gradle.kts"))
                if (!looksBundled) {
                    return "Missing required game source: src/main/kotlin/game/FakeGame.kt"
                }
                if (!Files.isRegularFile(bundledSource)) {
                    return "Missing required game source: src/main/kotlin/game/FakeGame.kt"
                }
                if (!Files.isRegularFile(bundledSprites)) {
                    return "Missing required spritesheet: assets/game/sprites.png"
                }
                val libraries = root.resolve("libs")
                if (!Files.isDirectory(libraries)) return "Missing required folder: libs"
                if (!Files.isRegularFile(libraries.resolve(ENGINE_LIBRARY))) {
                    return "Missing required library: libs/$ENGINE_LIBRARY"
                }
                if (!Files.isRegularFile(root.resolve("build.gradle")) &&
                    !Files.isRegularFile(root.resolve("build.gradle.kts"))
                ) {
                    return "Missing required Gradle file: build.gradle or build.gradle.kts"
                }
                if (!Files.isRegularFile(root.resolve("settings.gradle")) &&
                    !Files.isRegularFile(root.resolve("settings.gradle.kts"))
                ) {
                    return "Missing required Gradle file: settings.gradle or settings.gradle.kts"
                }
                if (!Files.isRegularFile(root.resolve("gradlew.bat")) &&
                    !Files.isRegularFile(root.resolve("gradlew"))
                ) {
                    return "Missing Gradle wrapper (gradlew.bat or gradlew)."
                }
                return null
            }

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

            val sourceGame = root.resolve("core/src/main/kotlin/game/FakeGame.kt")
            val sourceSprites = root.resolve("core/src/main/resources/game/sprites.png")
            if (!Files.isRegularFile(sourceGame)) {
                return "Missing required game source: core/src/main/kotlin/game/FakeGame.kt"
            }
            if (!Files.isRegularFile(sourceSprites)) {
                return "Missing required spritesheet: core/src/main/resources/game/sprites.png"
            }
            val runnerBuild = root.resolve("konsole-runner/build.gradle")
            val runnerEntry = root.resolve(
                "konsole-runner/src/main/kotlin/konsole/runner/KonsoleRunnerLauncher.kt",
            )
            if (!Files.isRegularFile(runnerBuild) || !Files.isRegularFile(runnerEntry)) {
                return "Missing required Konsole runner build or launcher source."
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
            if (!Files.isRegularFile(template.resolve("src/main/kotlin/game/FakeGame.kt"))) {
                return "missing src/main/kotlin/game/FakeGame.kt"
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
