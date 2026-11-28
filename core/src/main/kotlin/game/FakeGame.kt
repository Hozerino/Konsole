package game

import konsole.Button
import konsole.Colors
import konsole.Game
import konsole.Graphics
import konsole.Input

class Player(
    var x: Int,
    var y: Int,
    var flip: Boolean = false,
    var spriteTile: Int = 4
)

class FakeGame : Game {
    private val player = Player(x = 28, y = 28)

    private val MAX_X = 56
    private val MAX_Y = 56
    private var shoot = false

    override fun initialize(g: Graphics) {}

    override fun update(input: Input) {
        shoot = false
        if (input.isPressed(Button.UP)) player.y = (player.y + 1).coerceAtMost(MAX_Y)
        if (input.isPressed(Button.DOWN)) player.y = (player.y - 1).coerceAtLeast(0)
        if (input.isPressed(Button.LEFT)) player.x = (player.x - 1).coerceAtLeast(0)
        if (input.isPressed(Button.RIGHT)) player.x = (player.x + 1).coerceAtMost(MAX_X)

        if (input.isPressed(Button.A)) {
            shoot = true
        }
    }

    override fun draw(graphics: Graphics) {
        graphics.cls(Colors.BLUE)
        graphics.sprTile(x = player.x, y = player.y, tileX = player.spriteTile, tileY = 0)
        if (shoot) {
            graphics.circle(player.x, player.y, 5, Colors.RED)
            graphics.line(player.x, player.y, player.x + 30, player.y, Colors.RED)
        }
    }
}
