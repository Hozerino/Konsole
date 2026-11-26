package game

import konsole.Button
import konsole.Colors
import konsole.Game
import konsole.Graphics
import konsole.Input

class player(var x: Int, var y: Int)

class FakeGame : Game {
    val player = player(x=64, y=64)

    private val MAX_X = 63
    private val MAX_Y = 63
    private var shoot = false

    override fun initialize(g: Graphics) {}

    override fun update(input: Input) {
        shoot=false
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
        graphics.dot(player.x, player.y, Colors.RED)
        if (shoot) {
            graphics.circle(player.x, player.y, 5, Colors.RED)
            graphics.line(player.x, player.y, player.x + 30, player.y, color = 2)
        }
    }
}
