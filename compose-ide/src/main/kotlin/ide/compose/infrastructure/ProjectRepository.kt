package ide.compose.infrastructure

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.LinkOption
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardOpenOption
import java.nio.file.FileVisitResult
import java.nio.file.attribute.BasicFileAttributes

class ProjectRepository private constructor(val root: Path) {
    val isJarBasedProject: Boolean =
        Files.isRegularFile(root.resolve("src/main/kotlin/game/FakeGame.kt")) &&
            Files.isDirectory(root.resolve("libs"))
    val sourcePath: Path = if (isJarBasedProject) {
        root.resolve("src/main/kotlin/game/FakeGame.kt")
    } else {
        root.resolve("core/src/main/kotlin/game/FakeGame.kt")
    }
    val spritesheetPath: Path = if (isJarBasedProject) {
        root.resolve("assets/game/sprites.png")
    } else {
        root.resolve("core/src/main/resources/game/sprites.png")
    }
    val palettePath: Path = if (isJarBasedProject) {
        root.resolve("assets/game/palette.txt")
    } else {
        root.resolve("core/src/main/resources/game/palette.txt")
    }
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
        val tree = TreeBranch("", "", true)
        listOf("build.gradle", "settings.gradle", "gradle.properties", "README.md").forEach { name ->
            val file = root.resolve(name)
            if (!hasSymlinkFromRoot(file) && Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                addTreePath(tree, file)
            }
        }
        val allowedRoots = buildList {
            add(sourceDirectory)
            add(spritesheetPath.parent)
            if (isJarBasedProject) add(root.resolve("libs"))
        }
        allowedRoots.forEach { allowedRoot ->
            if (Files.isDirectory(allowedRoot, LinkOption.NOFOLLOW_LINKS) &&
                allowedRoot.startsWith(root) &&
                !hasSymlinkFromRoot(allowedRoot)
            ) {
                Files.walk(allowedRoot).use { paths ->
                    paths.filter { path ->
                        path != allowedRoot &&
                            !hasSymlinkFromRoot(path) &&
                            (Files.isDirectory(path, LinkOption.NOFOLLOW_LINKS) ||
                                Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) &&
                                (!isJarBasedProject || allowedRoot != root.resolve("libs") ||
                                    path.fileName.toString().endsWith(".jar")) &&
                                (allowedRoot != sourceDirectory || path.fileName.toString().endsWith(".kt")))
                    }.forEach { addTreePath(tree, it) }
                }
                addTreePath(tree, allowedRoot)
            }
        }
        return tree.children.values
            .sortedWith(compareBy<TreeBranch> { !it.isDirectory }.thenBy { it.name.lowercase() })
            .map(TreeBranch::toNode)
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

    private fun addTreePath(tree: TreeBranch, path: Path) {
        val relative = root.relativize(path.normalize())
        var current = tree
        var currentPath = root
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
        fun openProject(projectPath: Path): ProjectRepository {
            val root = projectPath.toAbsolutePath().normalize()
            val validationError = validateProjectRoot(root)
            if (validationError != null) throw IllegalArgumentException(validationError)
            return ProjectRepository(root)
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

            val jarGame = root.resolve("src/main/kotlin/game/FakeGame.kt")
            val jarSprites = root.resolve("assets/game/sprites.png")
            if (Files.isRegularFile(jarGame) || Files.isDirectory(root.resolve("libs"))) {
                if (!Files.isRegularFile(jarGame)) {
                    return "Missing required game source: src/main/kotlin/game/FakeGame.kt"
                }
                if (!Files.isRegularFile(jarSprites)) {
                    return "Missing required spritesheet: assets/game/sprites.png"
                }
                val libraries = root.resolve("libs")
                if (!Files.isDirectory(libraries)) return "Missing required folder: libs"
                for (library in listOf("core-1.0.0.jar", "Konsole-1.0.0.jar")) {
                    if (!Files.isRegularFile(libraries.resolve(library))) {
                        return "Missing required library: libs/$library"
                    }
                }
                return null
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
                "konsole-runner/src/main/kotlin/copps/engine/lwjgl3/KonsoleRunnerLauncher.kt",
            )
            if (!Files.isRegularFile(runnerBuild) || !Files.isRegularFile(runnerEntry)) {
                return "Missing required Konsole runner build or launcher source."
            }
            return null
        }

        fun fromSystemProperties(): ProjectRepository {
            val configuredRoot = System.getProperty("konsole.projectDir")
                ?: System.getProperty("user.dir")
            return ProjectRepository(Paths.get(configuredRoot).toAbsolutePath().normalize())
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
