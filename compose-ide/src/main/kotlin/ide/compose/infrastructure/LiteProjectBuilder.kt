package ide.compose.infrastructure

import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.util.Comparator
import java.util.Properties
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Builds and packages LITE projects without Gradle.
 *
 * LITE projects keep the same layout as FAT projects (`src/main/kotlin/game`,
 * `assets/game`, and `libs` jars) but contain no build files. The game is compiled
 * with the bundled Kotlin compiler and launched with the running Java, so the
 * IDE works with nothing installed but its own runtime.
 */
class LiteProjectBuilder(
    private val project: ProjectRepository,
    private val kotlinCompilerDirectory: Path,
    private val javaHome: Path,
) {
    private val javaExecutable: Path = IdePaths.javaExecutable(javaHome)
    private val classesDirectory: Path = project.root.resolve("build/classes")
    private val assetsDirectory: Path = project.root.resolve("assets")
    private val librariesDirectory: Path = project.root.resolve("libs")

    fun prepare(onOutput: (String) -> Unit) {
        if (!Files.isDirectory(kotlinCompilerDirectory.resolve("lib"))) {
            throw IOException(
                "The Kotlin compiler is missing from $kotlinCompilerDirectory. " +
                    "Run from a complete FantasyKonsole release or stage :compose-ide:stageKotlinCompiler.",
            )
        }
        if (!Files.isRegularFile(javaExecutable)) {
            throw IOException("Java runtime executable is missing: $javaExecutable")
        }
        onOutput("LITE project ready. Compile & Run will use ${javaHome}.\n")
    }

    fun compile(
        onOutput: (String) -> Unit,
        onProcess: (Process?) -> Unit,
    ): Int {
        val sources = project.sourceFiles().map { project.root.resolve(it) }
        if (sources.isEmpty()) {
            onOutput("No Kotlin sources found under ${project.sourcePath.parent}.\n")
            return 1
        }
        deleteDirectory(classesDirectory)
        Files.createDirectories(classesDirectory)

        val classpath = libraryClasspath()
        val command = buildList {
            add(javaExecutable.toString())
            add("-Dfile.encoding=UTF-8")
            add("-cp")
            add(kotlinCompilerDirectory.resolve("lib").toString() + File.separator + "*")
            add("org.jetbrains.kotlin.cli.jvm.K2JVMCompiler")
            add("-classpath")
            add(classpath)
            add("-d")
            add(classesDirectory.toString())
            add("-jvm-target")
            add("11")
            add("-no-stdlib")
            add("-no-reflect")
            sources.forEach { add(it.toString()) }
        }
        onOutput("Compiling ${sources.size} Kotlin file(s) with the bundled Kotlin compiler...\n")
        return runProcess(command, project.root, onOutput, onProcess)
    }

    fun run(
        spritesheet: Path?,
        onOutput: (String) -> Unit,
        onProcess: (Process?) -> Unit,
    ): Int {
        val configuration = readGameConfiguration()
        val command = buildList {
            add(javaExecutable.toString())
            add("--add-exports=java.base/jdk.internal.misc=ALL-UNNAMED")
            add("-Dfile.encoding=UTF-8")
            add("-Dkonsole.gameClass=game.FakeGame")
            add("-Dkonsole.width=${configuration.getProperty("screen.width", "64")}")
            add("-Dkonsole.height=${configuration.getProperty("screen.height", "64")}")
            spritesheet?.let { add("-Dkonsole.spritesheet=$it") }
            add("-cp")
            add(runtimeClasspath())
            add("konsole.runner.Lwjgl3Launcher")
        }
        onOutput("Launching the game...\n")
        return runProcess(command, assetsDirectory, onOutput, onProcess)
    }

    fun packageRelease(
        onOutput: (String) -> Unit,
        onProcess: (Process?) -> Unit,
    ): Path {
        val releaseRoot = project.root.resolve("build/release")
        val inputDirectory = releaseRoot.resolve("input")
        val imageDirectory = releaseRoot.resolve("app")
        deleteDirectory(inputDirectory)
        deleteDirectory(imageDirectory)
        Files.createDirectories(inputDirectory)

        val gameJar = inputDirectory.resolve("game.jar")
        onOutput("Building ${gameJar.fileName}...\n")
        buildReleaseJar(gameJar)

        val appName = project.root.fileName.toString()
        val safeName = appName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val appVersion = readGameConfiguration().getProperty("version", "1.0.0")
            .takeIf { it.matches(Regex("[0-9]+(\\.[0-9]+)*")) } ?: "1.0.0"
        val jpackage = locateJpackage()
        val command = listOf(
            jpackage.toString(),
            "--type", "app-image",
            "--name", appName,
            "--app-version", appVersion,
            "--input", inputDirectory.toString(),
            "--main-jar", "game.jar",
            "--main-class", "konsole.runner.Lwjgl3Launcher",
            "--dest", imageDirectory.toString(),
            "--add-modules", "java.base,java.desktop,java.logging,java.xml,jdk.unsupported",
            "--java-options", "-Dfile.encoding=UTF-8",
            "--java-options", "-Dkonsole.gameClass=game.FakeGame",
        )
        onOutput("Creating a private Java runtime with jpackage...\n")
        val exitCode = runProcess(command, project.root, onOutput, onProcess)
        if (exitCode != 0) {
            throw IOException("jpackage failed with exit code $exitCode.")
        }

        val appImage = imageDirectory.resolve(appName)
        if (!Files.isDirectory(appImage)) {
            throw IOException("jpackage did not create $appImage.")
        }

        val platform = releasePlatform()
        val releaseDirectory = project.root.resolve("release")
        Files.createDirectories(releaseDirectory)
        val archive = releaseDirectory.resolve("$safeName-$platform.zip")
        onOutput("Packing $archive...\n")
        Files.newOutputStream(archive).use { output ->
            ZipOutputStream(output).use { zip ->
                addZipEntry(zip, appImage, appName)
                addGeneratedReadme(zip, appName)
            }
        }
        onOutput("Release ready: $archive\n")
        return archive
    }

    private fun buildReleaseJar(target: Path) {
        Files.newOutputStream(target).use { output ->
            ZipOutputStream(output).use { zip ->
                val seen = HashSet<String>()
                // Engine and user libraries, minus their copy of the game
                // package; the project's own classes and assets win below.
                jarFiles().forEach { jar ->
                    java.util.zip.ZipFile(jar.toFile()).use { source ->
                        source.entries().asIterator().forEach { entry ->
                            if (entry.isDirectory) return@forEach
                            if (entry.name.startsWith("game/")) return@forEach
                            if (entry.name == "META-INF/MANIFEST.MF") return@forEach
                            if (entry.name.startsWith("META-INF/") &&
                                (entry.name.endsWith(".SF", true) ||
                                    entry.name.endsWith(".DSA", true) ||
                                    entry.name.endsWith(".RSA", true))
                            ) {
                                return@forEach
                            }
                            if (!seen.add(entry.name)) return@forEach
                            zip.putNextEntry(ZipEntry(entry.name))
                            source.getInputStream(entry).use { it.copyTo(zip) }
                            zip.closeEntry()
                        }
                    }
                }
                addDirectory(zip, classesDirectory, "", seen)
                addDirectory(zip, assetsDirectory, "", seen)
                val manifest = "Manifest-Version: 1.0\r\n" +
                    "Main-Class: konsole.runner.Lwjgl3Launcher\r\n" +
                    "Enable-Native-Access: ALL-UNNAMED\r\n" +
                    "Multi-Release: true\r\n" +
                    "Add-Exports: java.base/jdk.internal.misc\r\n\r\n"
                zip.putNextEntry(ZipEntry("META-INF/MANIFEST.MF"))
                zip.write(manifest.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
    }

    private fun addDirectory(
        zip: ZipOutputStream,
        directory: Path,
        prefix: String,
        seen: MutableSet<String>,
    ) {
        if (!Files.isDirectory(directory)) return
        Files.walk(directory).use { paths ->
            paths.filter { Files.isRegularFile(it) }.forEach { file ->
                val name = prefix + directory.relativize(file).toString().replace('\\', '/')
                if (!seen.add(name)) return@forEach
                zip.putNextEntry(ZipEntry(name))
                Files.newInputStream(file).use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    private fun addZipEntry(zip: ZipOutputStream, directory: Path, prefix: String) {
        Files.walk(directory).use { paths ->
            paths.filter { Files.isRegularFile(it) }.forEach { file ->
                val name = prefix + "/" + directory.relativize(file).toString().replace('\\', '/')
                zip.putNextEntry(ZipEntry(name))
                Files.newInputStream(file).use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    private fun addGeneratedReadme(zip: ZipOutputStream, appName: String) {
        val readme = """
            $appName
            ${"=".repeat(appName.length)}

            This folder is a complete, self-contained game. It includes its own
            Java runtime, so players do not need Java, Gradle, or an internet
            connection.

            To play:
              1. Extract this ZIP.
              2. Run $appName.exe in the extracted folder.
              3. Keep the app/ and runtime/ folders next to the executable.

            To share the game, send the whole ZIP or the whole extracted folder.
            Do not move the executable away from app/ and runtime/.
        """.trimIndent() + "\n"
        zip.putNextEntry(ZipEntry("README.txt"))
        zip.write(readme.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun runtimeClasspath(): String = buildList {
        add(classesDirectory.toString())
        add(assetsDirectory.toString())
        addAll(jarFiles().map(Path::toString))
    }.joinToString(File.pathSeparator)

    private fun libraryClasspath(): String = jarFiles().joinToString(File.pathSeparator)

    private fun jarFiles(): List<Path> {
        if (!Files.isDirectory(librariesDirectory)) return emptyList()
        return Files.list(librariesDirectory).use { stream ->
            stream.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".jar") }
                .sorted(Comparator.comparing { path: Path -> path.fileName.toString() })
                .toList()
        }
    }

    private fun readGameConfiguration(): Properties = Properties().apply {
        val file = project.root.resolve("assets/game/konsole.properties")
        if (Files.isRegularFile(file)) Files.newInputStream(file).use(::load)
    }

    private fun locateJpackage(): Path {
        val executable = if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
            "jpackage.exe"
        } else {
            "jpackage"
        }
        val candidate = javaHome.resolve("bin").resolve(executable)
        if (!Files.isRegularFile(candidate)) {
            throw IOException(
                "jpackage was not found in $javaHome. Run the IDE from a full JDK " +
                    "(with a jmods folder) or from the FantasyKonsole release.",
            )
        }
        if (!Files.isDirectory(javaHome.resolve("jmods"))) {
            throw IOException(
                "jpackage needs the jmods folder from a full JDK: $javaHome",
            )
        }
        return candidate
    }

    private fun releasePlatform(): String {
        val os = System.getProperty("os.name").lowercase()
        val platform = when {
            os.contains("win") -> "windows"
            os.contains("mac") -> "macos"
            else -> "linux"
        }
        val arch = if (System.getProperty("os.arch").lowercase().contains("aarch64")) {
            "arm64"
        } else {
            "x64"
        }
        return "$platform-$arch"
    }

    private fun runProcess(
        command: List<String>,
        workingDirectory: Path,
        onOutput: (String) -> Unit,
        onProcess: (Process?) -> Unit,
    ): Int {
        val builder = ProcessBuilder(command)
            .directory(workingDirectory.toFile())
            .redirectErrorStream(true)
        val process = builder.start()
        onProcess(process)
        try {
            process.inputStream.bufferedReader().useLines { lines ->
                lines.forEach { onOutput("$it\n") }
            }
            return process.waitFor()
        } finally {
            onProcess(null)
        }
    }

    private fun deleteDirectory(directory: Path) {
        if (!Files.exists(directory)) return
        Files.walk(directory).use { paths ->
            paths.sorted(Comparator.reverseOrder()).forEach(Files::deleteIfExists)
        }
    }
}
