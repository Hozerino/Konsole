package konsole.runner.adapters.out.content

import konsole.Palette
import konsole.runner.application.ports.GameContentPort
import java.lang.reflect.Modifier
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties

internal class GameFolder private constructor(
    override val entryPoint: String,
    private val assets: Path,
    private val loader: URLClassLoader,
) : GameContentPort {
    override val classLoader: ClassLoader
        get() = loader

    override fun loadPalette() {
        val stream = loader.getResourceAsStream("game/palette.txt")
            ?: throw IllegalArgumentException("Game folder is missing game/palette.txt.")
        stream.bufferedReader().use { Palette.load(it.readText()) }
    }

    override fun assetsDirectory(): Path = assets

    override fun gameProperties(): Properties {
        val properties = Properties()
        loader.getResourceAsStream("game/konsole.properties")?.use(properties::load)
        return properties
    }

    override fun close() {
        loader.close()
    }

    companion object {
        fun open(path: Path): GameFolder {
            val root = path.toAbsolutePath().normalize()
            require(Files.isDirectory(root)) { "Game folder does not exist: $root" }

            val classDirectories = listOf(
                root.resolve("build/classes/kotlin/main"),
                root.resolve("build/classes/java/main"),
                root.resolve("build/tmp/kotlin-classes/main"),
            ).filter(Files::isDirectory)
            require(classDirectories.isNotEmpty()) {
                "Game folder has no compiled output. Build the game first, then select its project folder."
            }

            val assets = root.resolve("assets").takeIf(Files::isDirectory) ?: root
            val urls = classDirectories
                .map { it.toUri().toURL() }
                .toMutableList()
            listOf(
                root.resolve("build/resources/main"),
                root.resolve("build/classes/java/main"),
                root.resolve("build/tmp/kotlin-classes/main"),
            ).filter(Files::isDirectory).distinct().forEach { urls += it.toUri().toURL() }
            if (Files.isDirectory(root.resolve("assets"))) {
                urls += root.resolve("assets").toUri().toURL()
            }
            val dependencyDirectories = listOf(
                root.resolve("libs"),
                root.resolve("lib"),
                root.resolve("build/libs"),
                root.resolve("build/runner-libs"),
            )
            dependencyDirectories.filter(Files::isDirectory).forEach { directory ->
                Files.list(directory).use { jars ->
                    jars.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".jar") }
                        .filter { it.fileName.toString() != "konsole_runner.jar" }
                        .sorted()
                        .forEach { urls += it.toUri().toURL() }
                }
            }

            val loader = URLClassLoader(urls.distinct().toTypedArray(), GameFolder::class.java.classLoader)
            try {
                val discovered = discoverGameImplementations(classDirectories, loader)
                val requested = System.getProperty("konsole.gameClass")?.trim()?.takeIf { it.isNotEmpty() }
                val entryPoint = when {
                    requested != null && requested in discovered -> requested
                    discovered.size == 1 -> discovered.single()
                    discovered.isEmpty() -> throw IllegalArgumentException(
                        "Game folder has no class that implements konsole.Game. Build the game first, " +
                            "then select its project folder.",
                    )
                    else -> throw IllegalArgumentException(
                        "Game folder must define exactly one class that implements konsole.Game, " +
                            "but found ${discovered.size}: ${discovered.joinToString(", ")}",
                    )
                }
                return GameFolder(entryPoint, assets, loader)
            } catch (error: Throwable) {
                loader.close()
                throw error
            }
        }

        private fun discoverGameImplementations(
            classDirectories: List<Path>,
            loader: ClassLoader,
        ): List<String> {
            val gameType = konsole.Game::class.java
            val found = sortedSetOf<String>()
            classDirectories.forEach { directory ->
                Files.walk(directory).use { paths ->
                    paths.filter { path ->
                        Files.isRegularFile(path) && path.fileName.toString().endsWith(".class")
                    }.forEach { classFile ->
                        val className = directory.relativize(classFile)
                            .joinToString(".") { it.toString() }
                            .removeSuffix(".class")
                        if (className == "module-info" || className == "package-info" ||
                            className.startsWith("META-INF.")
                        ) {
                            return@forEach
                        }
                        val type = runCatching {
                            Class.forName(className, false, loader)
                        }.getOrNull() ?: return@forEach
                        if (!type.isInterface && !type.isAnnotation && !type.isEnum && !type.isSynthetic &&
                            !Modifier.isAbstract(type.modifiers) && gameType.isAssignableFrom(type)
                        ) {
                            found.add(className)
                        }
                    }
                }
            }
            return found.toList()
        }
    }
}
