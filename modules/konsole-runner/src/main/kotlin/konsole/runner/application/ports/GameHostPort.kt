package konsole.runner.application.ports

import konsole.runner.domain.GameConfiguration

/** Port for a platform host that runs a loaded game session. */
internal fun interface GameHostPort {
    fun launch(content: GameContentPort, configuration: GameConfiguration, restartArgs: Array<String>)
}
