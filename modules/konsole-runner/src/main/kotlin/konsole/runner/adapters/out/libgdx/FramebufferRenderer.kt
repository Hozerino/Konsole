package konsole.runner.adapters.out.libgdx

import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import konsole.Framebuffer
import java.nio.ByteOrder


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

    private var uploadedRevision = -1L

    fun upload() {
        if (framebuffer.revision == uploadedRevision) return

        val buffer = pixmap.pixels
        buffer.clear()



        val target = buffer.duplicate().order(ByteOrder.BIG_ENDIAN).asIntBuffer()
        framebuffer.writeTo(target, flipVertically = false)

        buffer.position(0)
        texture.draw(pixmap, 0, 0)
        uploadedRevision = framebuffer.revision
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
