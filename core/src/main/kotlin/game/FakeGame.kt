package game

import konsole.Button
import konsole.Colors
import konsole.Game
import konsole.Graphics
import konsole.Input

class FakeGame : Game {
    private var dotX = 0
    private var dotY = 0
    private var maxX = 0
    private var maxY = 0
    private var red = false
    private var ray = false

    override fun initialize(graphics: Graphics) {
        dotX = graphics.framebuffer.width / 2
        dotY = graphics.framebuffer.height / 2
        maxX = graphics.framebuffer.width - 1
        maxY = graphics.framebuffer.height - 1
        println("inits")
    }

    override fun update(input: Input) {
        red = false
        ray = false

        if (input.isPressed(Button.UP)) dotY = (dotY + 1).coerceAtMost(maxY)
        if (input.isPressed(Button.DOWN)) dotY = (dotY - 1).coerceAtLeast(0)
        if (input.isPressed(Button.LEFT)) dotX = (dotX - 1).coerceAtLeast(0)
        if (input.isPressed(Button.RIGHT)) dotX = (dotX + 1).coerceAtMost(maxX)

        if (input.isPressed(Button.A)) {
            red = true
        }


        if (input.isPressed(Button.B)) {
            ray = true
        }
    }

    override fun draw(graphics: Graphics) {
        graphics.cls(Colors.BLUE)
        graphics.dot(dotX, dotY, Colors.RED)
        if (red) {
            graphics.circle(dotX, dotY, 5, Colors.RED)
        }

        if (ray) {
            graphics.line(dotX, dotY, dotX + 30, dotY, color = 2)
        }
    }
}
