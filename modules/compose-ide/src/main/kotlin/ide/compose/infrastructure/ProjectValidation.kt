package ide.compose.infrastructure

import java.nio.file.Files
import java.nio.file.Path

fun validateProjectRootFiles(root: Path): String? {
    if (!Files.isDirectory(root)) return "Selected folder does not exist."

    for (required in listOf(
        listOf("build.gradle", "build.gradle.kts"),
        listOf("settings.gradle", "settings.gradle.kts"),
    )) {
        if (required.none { Files.isRegularFile(root.resolve(it)) }) {
            return "Missing required Gradle file: ${required.joinToString(" or ")}"
        }
    }
    if (!Files.isRegularFile(root.resolve("gradlew.bat")) &&
        !Files.isRegularFile(root.resolve("gradlew"))
    ) {
        return "Missing Gradle wrapper (gradlew.bat or gradlew)."
    }

    val bundledSource = root.resolve("src/main/kotlin/game/FakeGame.kt")
    val bundledSprites = root.resolve("assets/game/sprites.png")
    if (!Files.isRegularFile(bundledSource)) {
        return "Missing required game source: src/main/kotlin/game/FakeGame.kt"
    }
    if (!Files.isRegularFile(bundledSprites)) {
        return "Missing required spritesheet: assets/game/sprites.png"
    }
    val libraries = root.resolve("libs")
    if (!Files.isDirectory(libraries)) return "Missing required folder: libs"
    if (!Files.isRegularFile(libraries.resolve(ENGINE_LIBRARY))) {
        return "Missing required library: libs/$ENGINE_LIBRARY"
    }
    return null
}

/**
 * Checks the parts of a starter template that project creation needs but
 * does not generate itself. The spritesheet, palette, and project
 * configuration are written by [createProject], so they may be absent.
 */
internal fun templateProjectValidationError(template: Path): String? {
    if (!Files.isRegularFile(template.resolve("build.gradle")) &&
        !Files.isRegularFile(template.resolve("build.gradle.kts"))
    ) {
        return "missing build.gradle"
    }
    if (!Files.isRegularFile(template.resolve("settings.gradle")) &&
        !Files.isRegularFile(template.resolve("settings.gradle.kts"))
    ) {
        return "missing settings.gradle"
    }
    if (!Files.isRegularFile(template.resolve("gradlew.bat")) &&
        !Files.isRegularFile(template.resolve("gradlew"))
    ) {
        return "missing the Gradle wrapper (gradlew.bat or gradlew)"
    }
    if (!Files.isRegularFile(template.resolve("gradle/wrapper/gradle-wrapper.jar")) ||
        !Files.isRegularFile(template.resolve("gradle/wrapper/gradle-wrapper.properties"))
    ) {
        return "missing the Gradle wrapper files under gradle/wrapper"
    }
    if (!Files.isRegularFile(template.resolve("src/main/kotlin/game/FakeGame.kt"))) {
        return "missing src/main/kotlin/game/FakeGame.kt"
    }
    if (!Files.isRegularFile(template.resolve("libs/$ENGINE_LIBRARY"))) {
        return "missing libs/$ENGINE_LIBRARY"
    }
    return null
}
