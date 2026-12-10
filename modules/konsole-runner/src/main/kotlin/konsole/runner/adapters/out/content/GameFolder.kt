package konsole.runner.adapters.out.content

import konsole.Palette
import konsole.runner.application.ports.GameContentPort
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

            val outputDirectories = listOf(
                root.resolve("build/classes/kotlin/main"),
                root.resolve("build/classes/java/main"),
                root.resolve("build/resources/main"),
            ).filter(Files::isDirectory)
            val entryPoint = System.getProperty("konsole.gameClass", "game.FakeGame")
            val classFile = Path.of(entryPoint.replace('.', '/') + ".class")
            val hasGameClass = outputDirectories.any { Files.isRegularFile(it.resolve(classFile)) } ||
                Files.isRegularFile(root.resolve(classFile))
            require(hasGameClass) {
                "Game folder has no compiled output. Build the game first, then select its project folder."
            }

            val assets = root.resolve("assets").takeIf(Files::isDirectory) ?: root
            val classDirectories = outputDirectories +
                listOf(root.takeIf { Files.isRegularFile(it.resolve(classFile)) }).filterNotNull()
            val urls = classDirectories
                .distinct()
                .filter(Files::isDirectory)
                .map { it.toUri().toURL() }
                .toMutableList()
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

            return GameFolder(
                entryPoint,
                assets,
                URLClassLoader(urls.toTypedArray(), GameFolder::class.java.classLoader),
            )
        }
    }
}
