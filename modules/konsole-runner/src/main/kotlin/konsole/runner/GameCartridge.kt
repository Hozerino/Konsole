package konsole.runner

import konsole.Game
import java.io.IOException
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties
import java.util.zip.ZipFile
import java.util.stream.Collectors

internal class GameCartridge private constructor(
    val entryPoint: String,
    val classLoader: URLClassLoader,
    private val extractedDirectory: Path,
) : AutoCloseable {
    fun createGame(graphics: konsole.Graphics, input: konsole.Input): Game {
        val type = Class.forName(entryPoint, true, classLoader)
        val constructor = try {
            type.getDeclaredConstructor(konsole.Graphics::class.java, konsole.Input::class.java)
        } catch (error: NoSuchMethodException) {
            throw IllegalArgumentException(
                "$entryPoint must declare a constructor with (Graphics, Input) parameters.",
                error,
            )
        }
        return constructor.newInstance(graphics, input) as? Game
            ?: throw IllegalArgumentException("$entryPoint does not implement konsole.Game")
    }

    fun loadPalette() {
        val stream = classLoader.getResourceAsStream("game/palette.txt")
            ?: throw IllegalArgumentException("Cartridge is missing game/palette.txt.")
        stream.bufferedReader().use { konsole.Palette.load(it.readText()) }
    }

    fun resource(path: String): java.io.InputStream? = classLoader.getResourceAsStream(path)

    fun assetsDirectory(): Path = extractedDirectory

    fun gameProperties(): Properties {
        val properties = Properties()
        resource("game/konsole.properties")?.use(properties::load)
        return properties
    }

    override fun close() {
        classLoader.close()
        extractedDirectory.toFile().deleteRecursively()
    }

    companion object {
        private const val MANIFEST_PATH = "META-INF/konsole-cartridge.properties"
        private const val FORMAT_VERSION = "1"
        private const val API_VERSION = "1"
        private const val MAX_ENTRIES = 20_000
        private const val MAX_UNCOMPRESSED_BYTES = 512L * 1024 * 1024

        fun open(path: Path): GameCartridge {
            require(Files.isRegularFile(path)) { "Cartridge file does not exist: $path" }
            val manifest = ZipFile(path.toFile()).use { archive ->
                val entry = archive.getEntry(MANIFEST_PATH)
                    ?: throw IllegalArgumentException("Not a Konsole cartridge: missing $MANIFEST_PATH.")
                require(entry.size in 0..65_536) { "Cartridge manifest exceeds the 64 KB size limit." }
                Properties().apply {
                    archive.getInputStream(entry).use(::load)
                }
            }
            require(manifest.getProperty("formatVersion") == FORMAT_VERSION) {
                "Unsupported cartridge format version '${manifest.getProperty("formatVersion") ?: "missing"}'."
            }
            require(manifest.getProperty("apiVersion") == API_VERSION) {
                "Unsupported Konsole API version '${manifest.getProperty("apiVersion") ?: "missing"}'."
            }
            val entryPoint = manifest.getProperty("entryPoint")?.trim().orEmpty()
            require(entryPoint.matches(Regex("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)*"))) {
                "Cartridge entryPoint is missing or invalid."
            }

            val extraction = Files.createTempDirectory("konsole-cartridge-")
            try {
                extract(path, extraction)
                Files.createDirectories(extraction.resolve("lib"))
                val dependencies = Files.list(extraction.resolve("lib")).use { files ->
                    files.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".jar") }
                        .sorted()
                        .map { it.toUri().toURL() }
                        .collect(Collectors.toList())
                }
                val urls = listOf(extraction.toUri().toURL()) + dependencies
                return GameCartridge(
                    entryPoint,
                    URLClassLoader(urls.toTypedArray(), GameCartridge::class.java.classLoader),
                    extraction,
                )
            } catch (error: Exception) {
                extraction.toFile().deleteRecursively()
                throw error
            }
        }

        private fun extract(archivePath: Path, destination: Path) {
            ZipFile(archivePath.toFile()).use { archive ->
                val entries = archive.entries()
                var entryCount = 0
                var totalBytes = 0L
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    entryCount++
                    require(entryCount <= MAX_ENTRIES) { "Cartridge contains too many files." }
                    require('\\' !in entry.name) { "Cartridge contains an invalid path." }
                    val relative = Path.of(entry.name).normalize()
                    require(!relative.isAbsolute && relative.nameCount > 0 &&
                        relative.none { it.toString() == ".." }
                    ) { "Cartridge contains an unsafe path: ${entry.name}" }
                    val output = destination.resolve(relative).normalize()
                    require(output.startsWith(destination)) {
                        "Cartridge contains an unsafe path: ${entry.name}"
                    }
                    if (entry.isDirectory) {
                        Files.createDirectories(output)
                    } else {
                        Files.createDirectories(output.parent)
                        archive.getInputStream(entry).use { input ->
                            Files.newOutputStream(output).use { target ->
                                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                                while (true) {
                                    val read = input.read(buffer)
                                    if (read < 0) break
                                    totalBytes += read
                                    if (totalBytes > MAX_UNCOMPRESSED_BYTES) {
                                        throw IOException("Cartridge expands beyond the 512 MB size limit.")
                                    }
                                    target.write(buffer, 0, read)
                                }
                            }
                        }
                    }
                }
            }
            require(Files.isRegularFile(destination.resolve(MANIFEST_PATH))) {
                "Cartridge manifest was not extracted."
            }
            Files.createDirectories(destination.resolve("lib"))
        }
    }
}
