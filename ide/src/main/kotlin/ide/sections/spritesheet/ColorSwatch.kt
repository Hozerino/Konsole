package ide.sections.spritesheet

import com.badlogic.gdx.Input
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener

/** A small colour button used by the sheet palette. */
class ColorSwatch(
    val color: Int,
    private val pixel: Texture,
    private val onSelect: (Int) -> Unit
) : Actor() {
    var selected = false

    init {
        addListener(object : ClickListener(Input.Buttons.LEFT) {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                onSelect(color)
            }
        })
    }

    override fun draw(batch: Batch, parentAlpha: Float) {
        val red = (color ushr 24 and 0xff) / 255f
        val green = (color ushr 16 and 0xff) / 255f
        val blue = (color ushr 8 and 0xff) / 255f
        val alpha = (color and 0xff) / 255f

        if (alpha <= 0f) {
            batch.setColor(0.28f, 0.29f, 0.33f, parentAlpha)
            batch.draw(pixel, x, y, width, height)
            batch.setColor(0.42f, 0.43f, 0.48f, parentAlpha)
            val cell = width / 2f
            batch.draw(pixel, x, y, cell, cell)
            batch.draw(pixel, x + cell, y + cell, cell, cell)
        } else {
            batch.setColor(red, green, blue, alpha * parentAlpha)
            batch.draw(pixel, x, y, width, height)
        }

        if (selected) {
            batch.setColor(1f, 1f, 1f, parentAlpha)
            val thickness = 2f
            batch.draw(pixel, x, y, width, thickness)
            batch.draw(pixel, x, y + height - thickness, width, thickness)
            batch.draw(pixel, x, y, thickness, height)
            batch.draw(pixel, x + width - thickness, y, thickness, height)
        }
        batch.setColor(1f, 1f, 1f, 1f)
    }
}
