package konsole.runner

import konsole.runner.application.ports.GameFolderLoaderPort
import konsole.runner.application.ports.GameContentPort
import konsole.runner.application.ports.GameHostPort
import konsole.runner.application.ports.GameSourcePickerPort
import konsole.runner.application.ports.KCartLoaderPort
import konsole.runner.usecases.LaunchGameFolderUseCase
import konsole.runner.usecases.LaunchKCartUseCase
import konsole.runner.usecases.RunGameUseCase
import konsole.runner.domain.GameConfiguration
import java.nio.file.Path
import java.nio.file.Paths
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LaunchGameTest {
    @Test
    fun kcartUseCaseLoadsRequestedCartridgeAndRunsSharedGameLogic() {
        val content = TestContent(Properties().apply {
            setProperty("screen.width", "320")
            setProperty("screen.height", "180")
        })
        val path = Paths.get("game.kcart").toAbsolutePath().normalize()
        var loadedPath: Path? = null
        var receivedConfiguration: GameConfiguration? = null
        var restartArguments: Array<String>? = null
        val runGame = RunGameUseCase(GameHostPort { loaded, configuration, restartArgs ->
            assertEquals(content, loaded)
            receivedConfiguration = configuration
            restartArguments = restartArgs
        })
        val useCase = LaunchKCartUseCase(
            KCartLoaderPort {
                loadedPath = it
                content
            },
            GameSourcePickerPort { error("The picker should not be used when a path is supplied.") },
            runGame,
        )

        useCase.execute(path)

        assertEquals(path, loadedPath)
        assertEquals(GameConfiguration(320, 180), receivedConfiguration)
        assertEquals(arrayOf("--cartridge", path.toString()).toList(), restartArguments?.toList())
        assertFalse(content.isClosed)
    }

    @Test
    fun kcartUseCaseUsesPickerWhenNoPathIsProvided() {
        val selectedPath = Paths.get("selected.kcart").toAbsolutePath().normalize()
        val content = TestContent(Properties())
        var loadedPath: Path? = null
        var hostLaunched = false
        val useCase = LaunchKCartUseCase(
            KCartLoaderPort {
                loadedPath = it
                content
            },
            GameSourcePickerPort { selectedPath },
            RunGameUseCase(GameHostPort { _, _, _ -> hostLaunched = true }),
        )

        useCase.execute()

        assertEquals(selectedPath, loadedPath)
        assertTrue(hostLaunched)
    }

    @Test
    fun cancelledKcartPickerDoesNotLoadOrLaunchGame() {
        var contentLoaded = false
        var hostLaunched = false
        val useCase = LaunchKCartUseCase(
            KCartLoaderPort {
                contentLoaded = true
                error("Content should not load when browsing is cancelled.")
            },
            GameSourcePickerPort { null },
            RunGameUseCase(GameHostPort { _, _, _ -> hostLaunched = true }),
        )

        useCase.execute()

        assertFalse(contentLoaded)
        assertFalse(hostLaunched)
    }

    @Test
    fun gameFolderUseCaseLoadsFolderAndRunsSharedGameLogic() {
        val content = TestContent(Properties())
        val path = Paths.get(".").toAbsolutePath().normalize()
        var loadedPath: Path? = null
        var restartArguments: Array<String>? = null
        val useCase = LaunchGameFolderUseCase(
            GameFolderLoaderPort {
                loadedPath = it
                content
            },
            RunGameUseCase(GameHostPort { loaded, _, restartArgs ->
                assertEquals(content, loaded)
                restartArguments = restartArgs
            }),
        )

        useCase.execute(path)

        assertEquals(path, loadedPath)
        assertEquals(arrayOf("--game-dir", path.toString()).toList(), restartArguments?.toList())
    }

    @Test
    fun sharedRunUseCaseClosesContentWhenStartupConfigurationIsInvalid() {
        val content = TestContent(Properties().apply { setProperty("screen.width", "wide") })
        var hostLaunched = false

        kotlin.test.assertFailsWith<IllegalArgumentException> {
            RunGameUseCase(GameHostPort { _, _, _ -> hostLaunched = true })
                .execute(content, emptyArray())
        }

        assertTrue(content.isClosed)
        assertFalse(hostLaunched)
    }

    private class TestContent(
        private val properties: Properties,
    ) : GameContentPort {
        override val entryPoint: String = "game.TestGame"
        override val classLoader: ClassLoader = javaClass.classLoader
        var isClosed: Boolean = false
            private set

        override fun loadPalette() = Unit
        override fun assetsDirectory(): Path = Paths.get(".")
        override fun gameProperties(): Properties = properties
        override fun close() {
            isClosed = true
        }
    }
}
