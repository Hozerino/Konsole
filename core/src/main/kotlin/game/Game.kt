package game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import kotlin.math.abs
import kotlin.math.min

interface Game {
    enum class Button {
        UP,
        DOWN,
        LEFT,
        RIGHT,
        A,
        B
    }

    fun draw()
    fun update()
    fun initialize()

    companion object K {
        internal lateinit var renderer: ShapeRenderer

        const val WIDTH = 64f
        const val HEIGHT = 64f

        fun cls(color: Color) {
            renderer.color = color
            renderer.rect(0f, 0f, WIDTH, HEIGHT)
        }

        fun dot(x: Int, y: Int, color: Color) {
            renderer.set(ShapeRenderer.ShapeType.Filled)
            renderer.color = color
            renderer.rect(x.toFloat(), y.toFloat(), 1f, 1f)
        }

        fun circle(x: Int, y: Int, r: Float, color: Color) {
            renderer.set(ShapeRenderer.ShapeType.Filled)
            renderer.color = color
            val segments = (r * 2).toInt().coerceIn(12, 64)
            renderer.circle(x.toFloat(), y.toFloat(), r, segments)
        }

        fun rect(x1: Int, x2: Int, y1: Int, y2: Int, outline_color: Color, fill: Color?) {
            // Normalize coordinates in case x1 > x2 or y1 > y2
            val left = min(x1, x2).toFloat()
            val bottom = min(y1, y2).toFloat()
            val width = abs(x2 - x1).toFloat()
            val height = abs(y2 - y1).toFloat()

            if (fill != null) {
                renderer.set(ShapeRenderer.ShapeType.Filled)
                renderer.color = fill
                renderer.rect(left, bottom, width, height)
            }

            renderer.set(ShapeRenderer.ShapeType.Line)
            renderer.color = outline_color
            renderer.rect(left, bottom, width, height)
        }

        fun btn(button: Button): Boolean = when (button) {
            Button.UP -> Gdx.input.isKeyPressed(Input.Keys.UP) || Gdx.input.isKeyPressed(Input.Keys.W)
            Button.DOWN -> Gdx.input.isKeyPressed(Input.Keys.DOWN) || Gdx.input.isKeyPressed(Input.Keys.S)
            Button.LEFT -> Gdx.input.isKeyPressed(Input.Keys.LEFT) || Gdx.input.isKeyPressed(Input.Keys.A)
            Button.RIGHT -> Gdx.input.isKeyPressed(Input.Keys.RIGHT) || Gdx.input.isKeyPressed(Input.Keys.D)
            Button.A -> Gdx.input.isKeyPressed(Input.Keys.Z) || Gdx.input.isKeyPressed(Input.Keys.J) || Gdx.input.isKeyPressed(Input.Keys.SPACE)
            Button.B -> Gdx.input.isKeyPressed(Input.Keys.X) || Gdx.input.isKeyPressed(Input.Keys.K) || Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT)
        }
    }
}
