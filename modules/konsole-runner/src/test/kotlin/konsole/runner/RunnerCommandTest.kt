package konsole.runner

import konsole.runner.adapters.`in`.RunnerCommand
import konsole.runner.adapters.`in`.RunnerCli
import konsole.runner.application.ports.GameContentPort
import konsole.runner.application.ports.GameFolderLoaderPort
import konsole.runner.application.ports.GameHostPort
import konsole.runner.application.ports.GameSourcePickerPort
import konsole.runner.application.ports.KCartLoaderPort
import konsole.runner.usecases.LaunchGameFolderUseCase
import konsole.runner.usecases.LaunchKCartUseCase
import konsole.runner.usecases.RunGameUseCase
import java.nio.file.Paths
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RunnerCommandTest {
    @Test
    fun parsesBrowseAndExplicitLaunchCommands() {
        assertEquals(RunnerCommand.BrowseCartridge, RunnerCommand.parse(emptyArray()))
        assertEquals(
            RunnerCommand.OpenCartridge(Paths.get("game.kcart").toAbsolutePath().normalize()),
            RunnerCommand.parse(arrayOf("--cartridge", "game.kcart")),
        )
        assertEquals(
            RunnerCommand.OpenGameFolder(Paths.get(".").toAbsolutePath().normalize()),
            RunnerCommand.parse(arrayOf("--game-dir", ".")),
        )
    }

    @Test
    fun cliDispatchesCommandsToSourceSpecificUseCases() {
        val cartridgePath = Paths.get("game.kcart").toAbsolutePath().normalize()
        val gameFolderPath = Paths.get(".").toAbsolutePath().normalize()
        val selectedPath = Paths.get("selected.kcart").toAbsolutePath().normalize()
        val content = object : GameContentPort {
            override val entryPoint = "game.TestGame"
            override val classLoader = javaClass.classLoader
            override fun loadPalette() = Unit
            override fun assetsDirectory() = Paths.get(".")
            override fun gameProperties() = Properties()
            override fun close() = Unit
        }
        val loadedCartridges = mutableListOf<java.nio.file.Path>()
        val loadedFolders = mutableListOf<java.nio.file.Path>()
        val host = GameHostPort { _, _, _ -> }
        val launchKCart = LaunchKCartUseCase(
            KCartLoaderPort {
                loadedCartridges.add(it)
                content
            },
            GameSourcePickerPort { selectedPath },
            RunGameUseCase(host),
        )
        val launchGameFolder = LaunchGameFolderUseCase(
            GameFolderLoaderPort {
                loadedFolders.add(it)
                content
            },
            RunGameUseCase(host),
        )

        RunnerCli.run(emptyArray(), launchKCart, launchGameFolder)
        RunnerCli.run(arrayOf("--cartridge", cartridgePath.toString()), launchKCart, launchGameFolder)
        RunnerCli.run(arrayOf("--game-dir", gameFolderPath.toString()), launchKCart, launchGameFolder)

        assertEquals(listOf(selectedPath, cartridgePath), loadedCartridges)
        assertEquals(listOf(gameFolderPath), loadedFolders)
    }

    @Test
    fun rejectsMalformedLaunchCommands() {
        assertFailsWith<IllegalArgumentException> { RunnerCommand.parse(arrayOf("--cartridge")) }
        assertFailsWith<IllegalArgumentException> { RunnerCommand.parse(arrayOf("--game-dir", ".", "extra")) }
        assertFailsWith<IllegalArgumentException> { RunnerCommand.parse(arrayOf("game.kcart")) }
    }
}
