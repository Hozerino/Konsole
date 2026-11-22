package konsole

import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch

class FramebufferRenderer(
    private val framebuffer: Framebuffer
) {
    private val pixmap = Pixmap(
        framebuffer.width,
        framebuffer.height,
        Pixmap.Format.RGBA8888
    )

    private val texture = Texture(pixmap).apply {
        setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
        setWrap(
            Texture.TextureWrap.ClampToEdge,
            Texture.TextureWrap.ClampToEdge
        )
    }

    fun upload() {
        val pixels = framebuffer.getPixels()

        for (y in 0 until framebuffer.height) {
            for (x in 0 until framebuffer.width) {
                val color = pixels[y * framebuffer.width + x]

                // Pixmap has a top-left origin.
                // Our framebuffer has a bottom-left origin.
                pixmap.drawPixel(
                    x,
                    framebuffer.height - 1 - y,
                    color
                )
            }
        }

        texture.draw(pixmap, 0, 0)
    }

    fun render(batch: SpriteBatch) {
        batch.begin()
        batch.draw(
            texture,
            0f,
            0f,
            framebuffer.width.toFloat(),
            framebuffer.height.toFloat()
        )
        batch.end()
    }

    fun dispose() {
        texture.dispose()
        pixmap.dispose()
    }
}
