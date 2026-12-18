package ide.compose.infrastructure

import konsole.Game
import java.io.ByteArrayInputStream
import java.io.DataInputStream
import java.io.File
import java.io.IOException
import java.lang.reflect.Modifier
import java.net.URLClassLoader
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes

internal data class GameClassDeclaration(
    val className: String,
    val relativePath: String,
)

/**
 * Finds the concrete classes implementing [Game] in a project's compiled
 * output. Reflection is authoritative when classes are available; source text
 * is never parsed, so comments, strings, aliases and formatting cannot produce
 * false positives.
 */
internal fun findGameImplementations(root: Path): List<GameClassDeclaration> {
    val classRoots = compiledClassRoots(root)
    if (classRoots.isEmpty()) return emptyList()

    val classFiles = compiledClassFiles(classRoots)
    if (classFiles.isEmpty()) return emptyList()

    val urls = (classRoots + dependencyJars(root)).map { it.toUri().toURL() }.toTypedArray()
    val loader = ProjectClassLoader(urls, Game::class.java.classLoader)
    try {
        val gameType = Game::class.java
        val declarations = linkedMapOf<String, GameClassDeclaration>()
        classFiles.sortedBy { it.className }.forEach { classFile ->
            val type = runCatching {
                Class.forName(classFile.className, false, loader)
            }.getOrNull() ?: return@forEach
            if (type.isInterface || type.isAnnotation || type.isEnum || type.isSynthetic ||
                Modifier.isAbstract(type.modifiers) || !gameType.isAssignableFrom(type)
            ) {
                return@forEach
            }
            val sourceFile = runCatching {
                Files.readAllBytes(classFile.path)
            }.getOrNull()?.let(::readSourceFileAttribute)
            val relativePath = resolveSourceRelativePath(root, classFile.className, sourceFile)
            declarations[classFile.className] = GameClassDeclaration(
                className = classFile.className,
                relativePath = relativePath,
            )
        }
        return declarations.values.sortedBy { it.className }
    } finally {
        loader.close()
    }
}

internal fun hasCompiledClasses(root: Path): Boolean =
    compiledClassRoots(root).any { classRoot ->
        var found = false
        Files.walkFileTree(classRoot, object : SimpleFileVisitor<Path>() {
            override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                if (dir != classRoot && (attrs.isSymbolicLink || Files.isSymbolicLink(dir))) {
                    return FileVisitResult.SKIP_SUBTREE
                }
                return if (found) FileVisitResult.TERMINATE else FileVisitResult.CONTINUE
            }

            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                if (attrs.isRegularFile && !attrs.isSymbolicLink &&
                    file.fileName.toString().endsWith(".class")
                ) {
                    found = true
                    return FileVisitResult.TERMINATE
                }
                return FileVisitResult.CONTINUE
            }
        })
        found
    }

private fun compiledClassFiles(classRoots: List<Path>): List<ClassFile> {
    val classFiles = mutableListOf<ClassFile>()
    for (classRoot in classRoots) {
        Files.walkFileTree(classRoot, object : SimpleFileVisitor<Path>() {
            override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                if (dir != classRoot && (attrs.isSymbolicLink || Files.isSymbolicLink(dir))) {
                    return FileVisitResult.SKIP_SUBTREE
                }
                return FileVisitResult.CONTINUE
            }

            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                if (attrs.isRegularFile && !attrs.isSymbolicLink &&
                    file.fileName.toString().endsWith(".class")
                ) {
                    val className = classRoot.relativize(file)
                        .joinToString(".") { it.toString() }
                        .removeSuffix(".class")
                    if (className != "module-info" && className != "package-info" &&
                        !className.startsWith("META-INF.")
                    ) {
                        classFiles.add(ClassFile(file, className))
                    }
                }
                return FileVisitResult.CONTINUE
            }
        })
    }
    return classFiles
}

/**
 * Loads project classes from the project's own output before asking the IDE's
 * classloader. The Konsole API must still come from the parent so that
 * [Game] has the same identity for the IDE and the loaded game class.
 */
private class ProjectClassLoader(
    urls: Array<java.net.URL>,
    parent: ClassLoader,
) : URLClassLoader(urls, parent) {
    override fun loadClass(name: String, resolve: Boolean): Class<*> {
        if (name.startsWith("java.") || name.startsWith("javax.") ||
            name.startsWith("kotlin.") || name.startsWith("konsole.")
        ) {
            return super.loadClass(name, resolve)
        }
        synchronized(getClassLoadingLock(name)) {
            var loaded = findLoadedClass(name)
            if (loaded == null) {
                loaded = runCatching { findClass(name) }.getOrNull()
            }
            if (loaded == null) {
                return super.loadClass(name, resolve)
            }
            if (resolve) resolveClass(loaded)
            return loaded
        }
    }
}

internal fun hasGameSource(root: Path): Boolean {
    val sourceRoot = root.resolve("src/main/kotlin")
    if (!Files.isDirectory(sourceRoot, LinkOption.NOFOLLOW_LINKS) ||
        Files.isSymbolicLink(sourceRoot)
    ) {
        return false
    }
    var found = false
    Files.walkFileTree(sourceRoot, object : SimpleFileVisitor<Path>() {
        override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
            if (dir != sourceRoot && (attrs.isSymbolicLink || Files.isSymbolicLink(dir))) {
                return FileVisitResult.SKIP_SUBTREE
            }
            return if (found) FileVisitResult.TERMINATE else FileVisitResult.CONTINUE
        }

        override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
            if (attrs.isRegularFile && !attrs.isSymbolicLink &&
                file.fileName.toString().endsWith(".kt")
            ) {
                found = true
                return FileVisitResult.TERMINATE
            }
            return FileVisitResult.CONTINUE
        }
    })
    return found
}

private data class ClassFile(
    val path: Path,
    val className: String,
)

private fun compiledClassRoots(root: Path): List<Path> =
    listOf(
        root.resolve("build/classes/kotlin/main"),
        root.resolve("build/classes/java/main"),
        root.resolve("build/tmp/kotlin-classes/main"),
    ).filter { Files.isDirectory(it, LinkOption.NOFOLLOW_LINKS) && !Files.isSymbolicLink(it) }

private fun dependencyJars(root: Path): List<Path> =
    listOf(
        root.resolve("libs"),
        root.resolve("lib"),
        root.resolve("build/libs"),
        root.resolve("build/runner-libs"),
    ).filter { Files.isDirectory(it, LinkOption.NOFOLLOW_LINKS) && !Files.isSymbolicLink(it) }
        .flatMap { directory ->
            Files.list(directory).use { entries ->
                entries.filter { path ->
                    Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) &&
                        !Files.isSymbolicLink(path) &&
                        path.fileName.toString().endsWith(".jar") &&
                        path.fileName.toString() != "konsole_runner.jar"
                }.sorted().toList()
            }
        }

private fun resolveSourceRelativePath(root: Path, className: String, sourceFile: String?): String {
    val sourceRoot = root.resolve("src/main/kotlin")
    val packageName = className.substringBeforeLast('.', "")
    val packageDirectory = packageName.replace('.', '/')
    val outerName = className.substringAfterLast('.').substringBefore('$')
    val candidates = linkedSetOf<Path>()
    if (packageDirectory.isNotEmpty()) {
        if (sourceFile != null) candidates.add(sourceRoot.resolve(packageDirectory).resolve(sourceFile))
        candidates.add(sourceRoot.resolve(packageDirectory).resolve("$outerName.kt"))
    } else {
        if (sourceFile != null) candidates.add(sourceRoot.resolve(sourceFile))
        candidates.add(sourceRoot.resolve("$outerName.kt"))
    }
    candidates.firstOrNull { isSafeRegularFile(root, it) }?.let { return relativePath(root, it) }

    if (Files.isDirectory(sourceRoot, LinkOption.NOFOLLOW_LINKS) &&
        !Files.isSymbolicLink(sourceRoot)
    ) {
        val wantedNames = setOfNotNull(sourceFile, "$outerName.kt")
        val matches = mutableListOf<Path>()
        Files.walkFileTree(sourceRoot, object : SimpleFileVisitor<Path>() {
            override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
                if (dir != sourceRoot && (attrs.isSymbolicLink || Files.isSymbolicLink(dir))) {
                    return FileVisitResult.SKIP_SUBTREE
                }
                return FileVisitResult.CONTINUE
            }

            override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
                if (attrs.isRegularFile && !attrs.isSymbolicLink &&
                    file.fileName.toString() in wantedNames
                ) {
                    matches.add(file)
                }
                return FileVisitResult.CONTINUE
            }
        })
        matches.sortedBy { it.toString() }.firstOrNull()?.let { return relativePath(root, it) }
    }
    return relativePath(root, candidates.first())
}

private fun isSafeRegularFile(root: Path, path: Path): Boolean {
    val normalized = path.toAbsolutePath().normalize()
    if (!normalized.startsWith(root.toAbsolutePath().normalize())) return false
    var current = root.toAbsolutePath().normalize()
    for (segment in current.relativize(normalized)) {
        current = current.resolve(segment)
        if (Files.isSymbolicLink(current)) return false
    }
    return Files.isRegularFile(normalized, LinkOption.NOFOLLOW_LINKS)
}

private fun relativePath(root: Path, path: Path): String =
    root.toAbsolutePath().normalize()
        .relativize(path.toAbsolutePath().normalize())
        .toString()
        .replace(File.separatorChar, '/')

private fun readSourceFileAttribute(bytes: ByteArray): String? {
    return try {
        val data = DataInputStream(ByteArrayInputStream(bytes))
        if (data.readInt() != 0xCAFEBABE.toInt()) return null
        data.readUnsignedShort()
        data.readUnsignedShort()
        val constantPoolCount = data.readUnsignedShort()
        val utf8 = arrayOfNulls<String>(constantPoolCount)
        var index = 1
        while (index < constantPoolCount) {
            when (data.readUnsignedByte()) {
                1 -> utf8[index] = data.readUTF()
                3, 4 -> skipFully(data, 4)
                5, 6 -> {
                    skipFully(data, 8)
                    index++
                }
                7, 8, 16, 19, 20 -> skipFully(data, 2)
                9, 10, 11, 12, 17, 18 -> skipFully(data, 4)
                15 -> skipFully(data, 3)
                else -> return null
            }
            index++
        }
        skipFully(data, 6)
        val interfaceCount = data.readUnsignedShort()
        skipFully(data, interfaceCount * 2)
        skipMembers(data)
        skipMembers(data)
        val attributeCount = data.readUnsignedShort()
        repeat(attributeCount) {
            val nameIndex = data.readUnsignedShort()
            val length = data.readInt()
            if (utf8.getOrNull(nameIndex) == "SourceFile" && length == 2) {
                return utf8.getOrNull(data.readUnsignedShort())
            }
            skipFully(data, length)
        }
        null
    } catch (_: IOException) {
        null
    }
}

private fun skipMembers(data: DataInputStream) {
    val memberCount = data.readUnsignedShort()
    repeat(memberCount) {
        skipFully(data, 6)
        val attributeCount = data.readUnsignedShort()
        repeat(attributeCount) {
            skipFully(data, 2)
            val length = data.readInt()
            skipFully(data, length)
        }
    }
}

private fun skipFully(data: DataInputStream, length: Int) {
    var remaining = length
    while (remaining > 0) {
        val skipped = data.skipBytes(remaining)
        if (skipped <= 0) {
            if (data.read() < 0) return
            remaining--
        } else {
            remaining -= skipped
        }
    }
}
