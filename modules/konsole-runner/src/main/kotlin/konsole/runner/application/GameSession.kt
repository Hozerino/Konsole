package konsole.runner.application

import konsole.Game
import konsole.Graphics
import konsole.Input
import konsole.runner.application.ports.GameContentPort


internal class GameSession private constructor(
    val game: Game,
    private val content: GameContentPort,
) : AutoCloseable {
    override fun close() = content.close()

    companion object {
        fun open(content: GameContentPort, graphics: Graphics, input: Input): GameSession {
            content.loadPalette()
            val game = GameFactory.create(content.entryPoint, content.classLoader, graphics, input)
            return GameSession(game, content)
        }
    }
}
