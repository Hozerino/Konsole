package game

import konsole.Button
import konsole.Game
import konsole.Graphics
import konsole.Input

class Player(
    var x: Int,
    var y: Int,
    var flip: Boolean = false,
    var spriteTile: Int = 4
)

class FakeGame(
    private val graphics: Graphics,
    private val input: Input,
) : Game {
    private val player = Player(x = 0, y = 0)
    private var maxX = 56
    private var maxY = 56
    private var shoot = false

    override fun initialize() {
        maxX = (graphics.framebuffer.width - 8).coerceAtLeast(0)
        maxY = (graphics.framebuffer.height - 8).coerceAtLeast(0)
        player.x = maxX / 2
        player.y = maxY / 2
    }

    override fun update() {
        shoot = false
        if (input.isPressed(Button.UP)) player.y = (player.y + 1).coerceAtMost(maxY)
        if (input.isPressed(Button.DOWN)) player.y = (player.y - 1).coerceAtLeast(0)
        if (input.isPressed(Button.LEFT)) player.x = (player.x - 1).coerceAtLeast(0)
        if (input.isPressed(Button.RIGHT)) player.x = (player.x + 1).coerceAtMost(maxX)

        if (input.isPressed(Button.A)) {
            shoot = true
        }
    }

    override fun draw() {
        graphics.cls("BLUE")
        graphics.sprTile(x = player.x, y = player.y, tileX = player.spriteTile, tileY = 0)
        if (shoot) {
            graphics.circle(player.x, player.y, 5, "RED")
            graphics.line(player.x, player.y, player.x + 30, player.y, "RED")
        }
    }
}
