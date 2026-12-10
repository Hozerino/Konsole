package konsole.runner.adapters.out.libgdx

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input as GdxInput
import konsole.Button
import konsole.Input

/** Maps the abstract console buttons onto the desktop keyboard. */
class KeyboardInput : Input {
    override fun isPressed(button: Button): Boolean = when (button) {
        Button.UP -> isKeyPressed(GdxInput.Keys.UP) || isKeyPressed(GdxInput.Keys.W)
        Button.DOWN -> isKeyPressed(GdxInput.Keys.DOWN) || isKeyPressed(GdxInput.Keys.S)
        Button.LEFT -> isKeyPressed(GdxInput.Keys.LEFT) || isKeyPressed(GdxInput.Keys.A)
        Button.RIGHT -> isKeyPressed(GdxInput.Keys.RIGHT) || isKeyPressed(GdxInput.Keys.D)
        Button.A -> isKeyPressed(GdxInput.Keys.Z) ||
            isKeyPressed(GdxInput.Keys.J) ||
            isKeyPressed(GdxInput.Keys.SPACE)
        Button.B -> isKeyPressed(GdxInput.Keys.X) ||
            isKeyPressed(GdxInput.Keys.K) ||
            isKeyPressed(GdxInput.Keys.SHIFT_LEFT)
    }

    private fun isKeyPressed(key: Int): Boolean = Gdx.input.isKeyPressed(key)
}
