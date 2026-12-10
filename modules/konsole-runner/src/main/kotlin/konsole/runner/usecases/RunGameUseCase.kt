package konsole.runner.usecases

import konsole.runner.adapters.out.libgdx.DesktopGameHost
import konsole.runner.application.GameConfigurationFactory
import konsole.runner.application.ports.GameHostPort
import konsole.runner.application.ports.GameContentPort

/** Shared game startup used by each source-specific launch use case. */
internal class RunGameUseCase(
    private val host: GameHostPort = DesktopGameHost,
) {
    fun execute(content: GameContentPort, restartArgs: Array<String>) {
        var hostOwnsContent = false
        try {
            val configuration = GameConfigurationFactory.from(
                content.gameProperties(),
                System.getProperty("konsole.width"),
                System.getProperty("konsole.height"),
            )
            hostOwnsContent = true
            host.launch(content, configuration, restartArgs)
        } finally {
            if (!hostOwnsContent) content.close()
        }
    }
}
