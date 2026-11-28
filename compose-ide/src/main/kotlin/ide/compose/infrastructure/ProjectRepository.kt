package ide.compose.infrastructure

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

class ProjectRepository private constructor(val root: Path) {
    val sourcePath: Path = root.resolve("core/src/main/kotlin/game/FakeGame.kt")
    val spritesheetPath: Path = root.resolve("core/src/main/resources/game/sprites.png")
    val palettePath: Path = root.resolve("core/src/main/resources/game/palette.txt")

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
