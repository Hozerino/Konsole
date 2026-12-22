package ide.compose.infrastructure

import ide.compose.domain.ProjectTreeNode
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.BasicFileAttributes

/** Reads and mutates game source files inside one project root. */
internal class ProjectSourceStore(
    private val root: Path,
    private val sourceDirectory: Path,
    private val pathPolicy: ProjectPathPolicy,
) {
    fun sourceFiles(): List<String> = Files.walk(sourceDirectory).use { paths ->
        paths.filter { path ->
            path != sourceDirectory &&
                path.startsWith(sourceDirectory) &&
                !hasSymlinkFromRoot(path) &&
                Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) &&
                isEditorTextFile(path.fileName.toString())
        }.map(::toProjectRelativePath).sorted().toList()
    }

    fun readSource(projectRelativePath: String): String =
        Files.readString(resolveReadableSourcePath(projectRelativePath))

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

    private fun hasSymlinkFromRoot(path: Path): Boolean = pathPolicy.hasSymlinkFromRoot(path)
    private fun toProjectRelativePath(path: Path): String = pathPolicy.toProjectRelativePath(path)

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
