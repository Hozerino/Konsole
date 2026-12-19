package ide.compose.infrastructure

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Resolves the folders the IDE needs at runtime.
 *
 * In a portable release everything lives beside `fantasy_konsole_ide.jar`:
 *
 * ```
 * fantasy_konsole_ide.jar
 * runtime/jdk
 * runtime/gradle
 * templates/project
 * Projects
 * ```
 *
 * During development the staged folders under `modules/compose-ide/build` are used
 * instead. Explicit `-Dkonsole.*` properties always win, which is how the
 * Gradle `run` task and tests point at their own copies.
 */
data class IdePaths(
    val installDirectory: Path,
    val projectsDirectory: Path,
    val templateDirectory: Path,
    val gradleUserHome: Path?,
    val javaHome: Path,
    val releaseVersion: String,
    val cacheFile: Path,
    val themeFile: Path = installDirectory.resolve("ide-theme.json"),
) {
    fun validationErrors(): List<String> = buildList {
        if (!Files.isDirectory(installDirectory)) {
            add("Install folder does not exist: $installDirectory")
        }

        if (!Files.isRegularFile(templateDirectory.resolve("build.gradle"))) {
            add("Project template is missing build.gradle: $templateDirectory")
        }
        if (!Files.isRegularFile(templateDirectory.resolve("src/main/kotlin/game/FakeGame.kt"))) {
            add("Project template is missing src/main/kotlin/game/FakeGame.kt: $templateDirectory")
        }
        if (!Files.isRegularFile(templateDirectory.resolve("libs/konsole_runner.jar"))) {
            add("Project template is missing libs/konsole_runner.jar: $templateDirectory")
        }
        if (!Files.isRegularFile(javaExecutable(javaHome))) {
            add("Java runtime executable is missing: ${javaExecutable(javaHome)}")
        }
    }

    companion object {
        private const val TEMPLATE_PROPERTY = "konsole.templateDir"
        private const val PROJECTS_PROPERTY = "konsole.projectsDir"
        private const val GRADLE_HOME_PROPERTY = "konsole.gradleUserHome"
        private const val INSTALL_DIR_PROPERTY = "konsole.installDir"
        private const val CACHE_FILE_PROPERTY = "konsole.cacheFile"
        private const val THEME_FILE_PROPERTY = "konsole.themeFile"
        private const val RELEASE_VERSION_PROPERTY = "konsole.releaseVersion"

        fun resolve(): IdePaths {
            val installDirectory = resolveInstallDirectory()
            return IdePaths(
                installDirectory = installDirectory,
                projectsDirectory = property(PROJECTS_PROPERTY)?.toPath() ?: if (isRepositoryRoot(installDirectory)) {
                    installDirectory.resolve("releases/build/Projects")
                } else {
                    installDirectory.resolve("Projects")
                },
                templateDirectory = resolveTemplate(installDirectory),
                gradleUserHome = property(GRADLE_HOME_PROPERTY)?.toPath()
                    ?: installDirectory.resolve("runtime/gradle")
                        .takeIf(Files::isDirectory),
                javaHome = Paths.get(System.getProperty("java.home")),
                releaseVersion = resolveReleaseVersion(installDirectory),
                cacheFile = property(CACHE_FILE_PROPERTY)?.toPath()
                    ?: installDirectory.resolve("ide-cache.properties"),
                themeFile = property(THEME_FILE_PROPERTY)?.toPath()
                    ?: installDirectory.resolve("ide-theme.json"),
            )
        }

        private fun resolveReleaseVersion(installDirectory: Path): String {
            property(RELEASE_VERSION_PROPERTY)?.let { return it.removePrefix("v") }
            val repositoryVersion = installDirectory.resolve("releases/build-release.version")
            val installedVersion = installDirectory.resolve("release.version")
            val versionPath = if (isRepositoryRoot(installDirectory)) repositoryVersion else installedVersion
            return if (Files.isRegularFile(versionPath)) {
                Files.readString(versionPath).trim().removePrefix("v")
            } else {
                ProjectRepository.DEFAULT_RELEASE_VERSION
            }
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
                if (isRepositoryRoot(directory)) {
                    return directory
                }
                current = directory.parent
            }
            return null
        }

        private fun isRepositoryRoot(directory: Path): Boolean =
            Files.isRegularFile(directory.resolve("settings.gradle")) &&
                Files.isDirectory(directory.resolve("modules/compose-ide")) &&
                Files.isDirectory(directory.resolve("modules/core-api"))

        private fun resolveTemplate(installDirectory: Path): Path {
            property(TEMPLATE_PROPERTY)?.let { return Paths.get(it).toAbsolutePath().normalize() }
            return firstExistingDirectory(
                installDirectory.resolve("templates/project"),
                installDirectory.resolve("modules/compose-ide/build/bundled-project"),
            ) ?: installDirectory.resolve("templates/project")
        }

        private fun firstExistingDirectory(vararg candidates: Path): Path? =
            candidates.firstOrNull { Files.isDirectory(it) }

        private fun property(name: String): String? =
            System.getProperty(name)?.takeIf(String::isNotBlank)

        private fun String.toPath(): Path = Paths.get(this).toAbsolutePath().normalize()
    }
}
