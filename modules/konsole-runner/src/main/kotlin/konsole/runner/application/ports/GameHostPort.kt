package konsole.runner.application.ports

import konsole.runner.domain.GameConfiguration


internal fun interface GameHostPort {
    fun launch(content: GameContentPort, configuration: GameConfiguration, restartArgs: Array<String>)
}
