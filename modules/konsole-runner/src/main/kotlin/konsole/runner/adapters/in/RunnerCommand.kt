package konsole.runner.adapters.`in`

import java.nio.file.Paths

internal sealed interface RunnerCommand {
    data object BrowseCartridge : RunnerCommand
    data class OpenCartridge(val path: java.nio.file.Path) : RunnerCommand
    data class OpenGameFolder(val path: java.nio.file.Path) : RunnerCommand

    companion object {
        fun parse(arguments: Array<String>): RunnerCommand = when {
            arguments.isEmpty() -> BrowseCartridge
            arguments.size == 2 && arguments[0] == "--cartridge" ->
                OpenCartridge(Paths.get(arguments[1]).toAbsolutePath().normalize())
            arguments.size == 2 && arguments[0] == "--game-dir" ->
                OpenGameFolder(Paths.get(arguments[1]).toAbsolutePath().normalize())
            else -> throw IllegalArgumentException(
                "Usage: java -jar konsole_runner.jar [--cartridge <file.kcart> | --game-dir <project-folder>]",
            )
        }
    }
}
