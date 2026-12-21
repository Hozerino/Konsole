package ide.compose.application.controller

import ide.compose.adapters.out.filesystem.ProjectRepositoryLifecycle
import ide.compose.application.ports.GradleTaskRunner
import ide.compose.application.ports.ProjectFolderOpener
import ide.compose.application.model.ProjectBuildStatus
import ide.compose.infrastructure.ProjectRepository
import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IdeControllerTest {
    @Test
    fun updatedProjectSkipsInitialCompilation() {
        val fixture = fixture(
            source = "package game\n\nimport konsole.RemovedGraphicsApi\n\nfun main( = broken\n",
            metadata = "project.format.version=2\nproject.release.version=0.0.1\n",
        )
        val runner = RecordingGradleRunner()
        var controller: IdeController? = null
        try {
            val updatedProject = ProjectRepository.openProject(
                fixture.root,
                migrateLegacy = true,
                bundledEngineLibrary = fixture.engineLibrary,
                currentReleaseVersion = RELEASE_VERSION,
            )
            controller = IdeController(
                project = updatedProject,
                gradleRunner = runner,
                projectFolderOpener = ProjectFolderOpener {},
                projectLifecycle = ProjectRepositoryLifecycle(),
                bundledEngineLibrary = fixture.engineLibrary,
                currentReleaseVersion = RELEASE_VERSION,
                skipInitialBuild = true,
            )

            val state = controller.state.value
            assertTrue(runner.tasks.isEmpty())
            assertFalse(state.isBuilding)
            assertEquals(ProjectBuildStatus.PENDING_CHANGES, state.buildStatus)
            assertFalse(state.projectNeedsUpdate)
            assertTrue(state.output.contains("Ready."))
            assertFalse(state.output.contains("Preparing project build"))
            assertEquals(fixture.source, Files.readString(fixture.root.resolve(SOURCE_PATH)))
            assertEquals("current engine", Files.readString(fixture.root.resolve("libs/konsole_runner.jar")))
        } finally {
            controller?.dispose()
            fixture.close()
        }
    }

    @Test
    fun forceUpdateSkipsCompilationForNonCompilingGameCode() {
        val fixture = fixture(
            source = "package game\n\nimport konsole.RemovedGraphicsApi\n\nfun main( = broken\n",
            metadata = "project.format.version=3\nproject.release.version=0.0.1\n",
        )
        val runner = RecordingGradleRunner()
        var controller: IdeController? = null
        try {
            val project = ProjectRepository.openProject(
                fixture.root,
                currentReleaseVersion = RELEASE_VERSION,
            )
            controller = IdeController(
                project = project,
                gradleRunner = runner,
                projectFolderOpener = ProjectFolderOpener {},
                projectLifecycle = ProjectRepositoryLifecycle(),
                bundledEngineLibrary = fixture.engineLibrary,
                currentReleaseVersion = RELEASE_VERSION,
                skipInitialBuild = true,
            )

            assertNull(controller.forceUpdateProject())

            val state = controller.state.value
            assertTrue(runner.tasks.isEmpty())
            assertFalse(state.isBuilding)
            assertFalse(state.isProjectBuild)
            assertEquals(ProjectBuildStatus.PENDING_CHANGES, state.buildStatus)
            assertTrue(state.output.contains("Run Compile & Run or Save"))
            assertEquals(fixture.source, Files.readString(fixture.root.resolve(SOURCE_PATH)))
            assertEquals("current engine", Files.readString(fixture.root.resolve("libs/konsole_runner.jar")))
            assertEquals(
                "project.format.version=3\nproject.release.version=0.0.1\n",
                Files.readString(fixture.root.resolve(".kproject")),
            )
        } finally {
            controller?.dispose()
            fixture.close()
        }
    }

    @Test
    fun normalProjectOpenStillPreparesTheBuild() {
        val fixture = fixture(
            source = "package game\n\nfun main() = println(\"game\")\n",
            metadata = "project.format.version=3\nproject.release.version=0.0.1\n",
        )
        val runner = RecordingGradleRunner()
        var controller: IdeController? = null
        try {
            val project = ProjectRepository.openProject(
                fixture.root,
                currentReleaseVersion = RELEASE_VERSION,
            )
            controller = IdeController(
                project = project,
                gradleRunner = runner,
                projectFolderOpener = ProjectFolderOpener {},
                projectLifecycle = ProjectRepositoryLifecycle(),
                bundledEngineLibrary = fixture.engineLibrary,
                currentReleaseVersion = RELEASE_VERSION,
            )

            assertTrue(runner.started.await(10, TimeUnit.SECONDS))
            assertEquals(listOf("classes"), runner.tasks)
        } finally {
            controller?.dispose()
            fixture.close()
        }
    }

    private fun fixture(source: String, metadata: String): Fixture {
        val root = Files.createTempDirectory("konsole-ide-controller")
        Files.writeString(root.resolve("build.gradle"), "")
        Files.writeString(root.resolve("settings.gradle"), "rootProject.name = 'Fixture'\n")
        Files.writeString(root.resolve("gradlew.bat"), "")
        Files.createDirectories(root.resolve("src/main/kotlin/game"))
        Files.createDirectories(root.resolve("assets/game"))
        Files.createDirectories(root.resolve("libs"))
        Files.writeString(root.resolve(SOURCE_PATH), source)
        Files.writeString(root.resolve("assets/game/palette.txt"), "BLACK=000000FF\n")
        ImageIO.write(
            BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB),
            "png",
            root.resolve("assets/game/sprites.png").toFile(),
        )
        Files.writeString(root.resolve("libs/konsole_runner.jar"), "stale engine")
        Files.writeString(root.resolve(".kproject"), metadata)
        val engineLibrary = Files.createTempDirectory("konsole-ide-engine")
            .resolve("konsole_runner.jar")
        Files.writeString(engineLibrary, "current engine")
        return Fixture(root, engineLibrary, source)
    }

    private class RecordingGradleRunner : GradleTaskRunner {
        val tasks = mutableListOf<String>()
        val started = CountDownLatch(1)

        @Synchronized
        override fun run(
            projectDirectory: Path,
            task: String,
            environment: Map<String, String>,
            onStarted: () -> Unit,
            onOutput: (String) -> Unit,
        ): Int {
            tasks += task
            onStarted()
            started.countDown()
            return 0
        }

        override fun stop() = Unit
    }

    private data class Fixture(
        val root: Path,
        val engineLibrary: Path,
        val source: String,
    ) {
        fun close() {
            root.toFile().deleteRecursively()
            engineLibrary.parent?.toFile()?.deleteRecursively()
        }
    }

    private companion object {
        const val RELEASE_VERSION = "0.0.1"
        const val SOURCE_PATH = "src/main/kotlin/game/FakeGame.kt"
    }
}
