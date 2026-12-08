package ide.compose.infrastructure

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Resolves the folders the IDE needs at runtime.
 *
 * In a portable release everything lives beside `FantasyKonsoleIDE.jar`:
 *
 * ```
 * FantasyKonsoleIDE.jar
 * runtime/jdk
 * runtime/gradle
 * tools/kotlinc
 * templates/fat
 * templates/lite
 * Projects
 * ```
 *
 * During development the staged folders under `compose-ide/build` are used
 * instead. Explicit `-Dkonsole.*` properties always win, which is how the
 * Gradle `run` task and tests point at their own copies.
 */
data class IdePaths(
    val installDirectory: Path,
    val projectsDirectory: Path,
    val fatTemplateDirectory: Path,
    val liteTemplateDirectory: Path,
    val kotlinCompilerDirectory: Path,
    val gradleUserHome: Path?,
    val javaHome: Path,
) {
    fun validationErrors(): List<String> = buildList {
        if (!Files.isDirectory(installDirectory)) {
            add("Install folder does not exist: $installDirectory")
        }
        if (!Files.isRegularFile(fatTemplateDirectory.resolve("build.gradle"))) {
            add("FAT template is missing build.gradle: $fatTemplateDirectory")
        }
        if (!Files.isRegularFile(fatTemplateDirectory.resolve("src/main/kotlin/game/FakeGame.kt"))) {
            add("FAT template is missing src/main/kotlin/game/FakeGame.kt: $fatTemplateDirectory")
        }
        if (!Files.isRegularFile(fatTemplateDirectory.resolve("libs/Konsole-1.0.0.jar"))) {
            add("FAT template is missing libs/Konsole-1.0.0.jar: $fatTemplateDirectory")
        }
        if (!Files.isRegularFile(liteTemplateDirectory.resolve("src/main/kotlin/game/FakeGame.kt"))) {
            add("LITE template is missing src/main/kotlin/game/FakeGame.kt: $liteTemplateDirectory")
        }
        if (!Files.isRegularFile(liteTemplateDirectory.resolve("libs/Konsole-1.0.0.jar"))) {
            add("LITE template is missing libs/Konsole-1.0.0.jar: $liteTemplateDirectory")
        }
        val kotlinCompilerLib = kotlinCompilerDirectory.resolve("lib")
        if (!Files.isDirectory(kotlinCompilerLib) ||
            Files.list(kotlinCompilerLib).use { stream ->
                stream.noneMatch { it.fileName.toString().startsWith("kotlin-compiler-embeddable") }
            }
        ) {
            add("Kotlin compiler is missing from $kotlinCompilerLib")
        }
        if (!Files.isRegularFile(javaExecutable(javaHome))) {
            add("Java runtime executable is missing: ${javaExecutable(javaHome)}")
        }
    }

    companion object {
        private const val TEMPLATE_PROPERTY = "konsole.templateDir"
        private const val FAT_TEMPLATE_PROPERTY = "konsole.fatTemplateDir"
        private const val LITE_TEMPLATE_PROPERTY = "konsole.liteTemplateDir"
        private const val KOTLINC_PROPERTY = "konsole.kotlincDir"
        private const val PROJECTS_PROPERTY = "konsole.projectsDir"
        private const val GRADLE_HOME_PROPERTY = "konsole.gradleUserHome"
        private const val INSTALL_DIR_PROPERTY = "konsole.installDir"

        fun resolve(): IdePaths {
            val installDirectory = resolveInstallDirectory()
            return IdePaths(
                installDirectory = installDirectory,
                projectsDirectory = property(PROJECTS_PROPERTY)?.toPath()
                    ?: installDirectory.resolve("Projects"),
                fatTemplateDirectory = resolveFatTemplate(installDirectory),
                liteTemplateDirectory = resolveLiteTemplate(installDirectory),
                kotlinCompilerDirectory = property(KOTLINC_PROPERTY)?.toPath()
                    ?: firstExistingDirectory(
                        installDirectory.resolve("tools/kotlinc"),
                        installDirectory.resolve("compose-ide/build/tools/kotlinc"),
                    )
                    ?: installDirectory.resolve("tools/kotlinc"),
                gradleUserHome = property(GRADLE_HOME_PROPERTY)?.toPath()
                    ?: installDirectory.resolve("runtime/gradle")
                        .takeIf(Files::isDirectory),
                javaHome = Paths.get(System.getProperty("java.home")),
            )
        }

        fun javaExecutable(javaHome: Path): Path {
            val executable = if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
                "java.exe"
            } else {
                "java"
            }
            return javaHome.resolve("bin").resolve(executable)
        }

        private fun resolveInstallDirectory(): Path {
            property(INSTALL_DIR_PROPERTY)?.let { return Paths.get(it).toAbsolutePath().normalize() }
            val codeSource = runCatching {
                IdePaths::class.java.protectionDomain?.codeSource?.location?.toURI()
            }.getOrNull()
            val jar = codeSource?.takeIf { it.scheme == "file" }?.let { Paths.get(it) }
            if (jar != null && Files.isRegularFile(jar) && jar.fileName.toString().endsWith(".jar")) {
                val jarDirectory = jar.toAbsolutePath().normalize().parent
                // Running the IDE JAR straight out of the repository (not from
                // a portable release) should still find the staged templates.
                val repository = repositoryRoot(jarDirectory)
                if (repository != null && !Files.isDirectory(jarDirectory.resolve("runtime/jdk"))) {
                    return repository
                }
                return jarDirectory
            }
            return Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize()
        }

        private fun repositoryRoot(start: Path): Path? {
            var current: Path? = start
            repeat(6) {
                val directory = current ?: return null
                if (Files.isRegularFile(directory.resolve("settings.gradle")) &&
                    Files.isDirectory(directory.resolve("compose-ide")) &&
                    Files.isDirectory(directory.resolve("core"))
                ) {
                    return directory
                }
                current = directory.parent
            }
            return null
        }

        private fun resolveFatTemplate(installDirectory: Path): Path {
            property(FAT_TEMPLATE_PROPERTY)?.let { return Paths.get(it).toAbsolutePath().normalize() }
            // konsole.templateDir predates the LITE/FAT split and still means FAT.
            property(TEMPLATE_PROPERTY)?.let { return Paths.get(it).toAbsolutePath().normalize() }
            return firstExistingDirectory(
                installDirectory.resolve("templates/fat"),
                installDirectory.resolve("compose-ide/build/bundled-project/fat"),
            ) ?: installDirectory.resolve("templates/fat")
        }

        private fun resolveLiteTemplate(installDirectory: Path): Path {
            property(LITE_TEMPLATE_PROPERTY)?.let { return Paths.get(it).toAbsolutePath().normalize() }
            return firstExistingDirectory(
                installDirectory.resolve("templates/lite"),
                installDirectory.resolve("compose-ide/build/bundled-project/lite"),
            ) ?: installDirectory.resolve("templates/lite")
        }

        private fun firstExistingDirectory(vararg candidates: Path): Path? =
            candidates.firstOrNull { Files.isDirectory(it) }

        private fun property(name: String): String? =
            System.getProperty(name)?.takeIf(String::isNotBlank)

        private fun String.toPath(): Path = Paths.get(this).toAbsolutePath().normalize()
    }
}
