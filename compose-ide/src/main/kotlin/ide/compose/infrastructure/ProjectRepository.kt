package ide.compose.infrastructure

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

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

    fun readSource(): String = Files.readString(sourcePath)

    fun saveSource(source: String) {
        Files.writeString(sourcePath, source)
    }

    companion object {
        fun fromSystemProperties(): ProjectRepository {
            val configuredRoot = System.getProperty("konsole.projectDir")
                ?: System.getProperty("user.dir")
            return ProjectRepository(Paths.get(configuredRoot).toAbsolutePath().normalize())
        }
    }
}
