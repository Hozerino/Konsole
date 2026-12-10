package konsole.runner.adapters.`in`

import konsole.runner.usecases.LaunchGameFolderUseCase
import konsole.runner.usecases.LaunchKCartUseCase

internal object RunnerCli {
    fun run(
        arguments: Array<String>,
        launchKCart: LaunchKCartUseCase,
        launchGameFolder: LaunchGameFolderUseCase,
    ) {
        val command = RunnerCommand.parse(arguments)
        when (command) {
            RunnerCommand.BrowseCartridge -> launchKCart.execute()
            is RunnerCommand.OpenCartridge -> launchKCart.execute(command.path)
            is RunnerCommand.OpenGameFolder -> launchGameFolder.execute(command.path)
        }
    }
}
