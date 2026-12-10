@file:JvmName("Lwjgl3Launcher")

package konsole.runner

import konsole.runner.adapters.`in`.RunnerCli
import konsole.runner.usecases.LaunchGameFolderUseCase
import konsole.runner.usecases.LaunchKCartUseCase

/** Stable runnable-JAR entry point; delegates to the inbound CLI adapter. */
fun main(args: Array<String>) {
    RunnerCli.run(args, LaunchKCartUseCase(), LaunchGameFolderUseCase())
}
