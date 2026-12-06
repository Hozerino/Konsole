package ide.compose

import androidx.compose.ui.window.Window
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import ide.compose.application.IdeController
import ide.compose.domain.ApiDocumentation
import ide.compose.infrastructure.ProjectRepository
import ide.compose.ui.IdeWindow
import ide.compose.ui.ProjectStartScreen
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun main() = application {
    var controller by remember { mutableStateOf<IdeController?>(null) }
    var closePromptVisible by remember { mutableStateOf(false) }
    var savingBeforeClose by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun closeApplication() {
        controller?.dispose()
        exitApplication()
    }

    Window(
        onCloseRequest = {
            val active = controller
            if (active?.hasUnsavedSpritesheetChanges() == true) {
                closePromptVisible = true
            } else {
                closeApplication()
            }
        },
        state = rememberWindowState(size = DpSize(1280.dp, 900.dp)),
        title = "Konsole IDE — Compose",
    ) {
        LaunchedEffect(Unit) {
            withContext(Dispatchers.Default) {
                ApiDocumentation.warmUp()
            }
        }
        val activeController = controller
        if (activeController == null) {
            val projectsDirectory = System.getProperty("konsole.projectsDir")
                ?: Paths.get(System.getProperty("user.dir"), "Projects").toString()
            val templateDirectory = System.getProperty("konsole.templateDir")
                ?: defaultTemplateDirectory().toString()
            ProjectStartScreen(
                projectsDirectory = projectsDirectory,
                templateDirectory = templateDirectory,
                onProjectReady = { project ->
                    controller = IdeController(project)
                },
            )
        } else {
            IdeWindow(
                controller = activeController,
                closePromptVisible = closePromptVisible,
                savingBeforeClose = savingBeforeClose,
                onSaveAndClose = {
                    if (!savingBeforeClose) {
                        savingBeforeClose = true
                        scope.launch {
                            val saved = activeController.saveSpritesheetBeforeClosing()
                            savingBeforeClose = false
                            if (saved) {
                                closePromptVisible = false
                                closeApplication()
                            }
                        }
                    }
                },
                onDiscardAndClose = {
                    closePromptVisible = false
                    closeApplication()
                },
                onCancelClose = { closePromptVisible = false },
            )
        }
    }
}

/**
 * Finds a complete starter-project template when the IDE is launched directly
 * from an IDE instead of a packaged release. The release passes
 * `konsole.templateDir`, but a plain `main()` launch has no such property.
 *
 * `release/template` only holds the Gradle build files. The Gradle wrapper,
 * starter source, and engine JARs are added by `:compose-ide:stageBundledProject`
 * into `compose-ide/build/bundled-project`, so prefer a staged copy when one
 * exists and fall back to `release/template` only to produce a clear error.
 */
private fun defaultTemplateDirectory(): Path {
    val userDirectory = Paths.get(System.getProperty("user.dir")).toAbsolutePath().normalize()
    val roots = buildList {
        add(userDirectory)
        repositoryRoot(userDirectory)?.let { root -> if (root != userDirectory) add(root) }
    }
    val relativeCandidates = listOf(
        "compose-ide/build/bundled-project",
        "build/bundled-project",
        "build/release/staging/project-template",
        "release/template",
    )
    val candidates = roots.flatMap { root -> relativeCandidates.map(root::resolve) }.distinct()
    return candidates.firstOrNull(::isCompleteTemplate)
        ?: userDirectory.resolve("release/template")
}

private fun repositoryRoot(start: Path): Path? {
    var current: Path? = start
    repeat(5) {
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

private fun isCompleteTemplate(directory: Path): Boolean =
    Files.isRegularFile(directory.resolve("build.gradle")) &&
        Files.isRegularFile(directory.resolve("settings.gradle")) &&
        (Files.isRegularFile(directory.resolve("gradlew.bat")) ||
            Files.isRegularFile(directory.resolve("gradlew"))) &&
        Files.isRegularFile(directory.resolve("gradle/wrapper/gradle-wrapper.jar")) &&
        Files.isRegularFile(directory.resolve("src/main/kotlin/game/FakeGame.kt")) &&
        Files.isRegularFile(directory.resolve("libs/core-1.0.0.jar")) &&
        Files.isRegularFile(directory.resolve("libs/Konsole-1.0.0.jar"))
