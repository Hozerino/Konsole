package copps.engine.lwjgl3

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Pixmap
import konsole.SpriteSheet

/** Loads a PNG asset into platform-independent RGBA8888 sprite data. */
object SpriteSheetLoader {
    fun load(path: String, tileWidth: Int = 8, tileHeight: Int = 8): SpriteSheet {
        val stagedPath = System.getProperty("konsole.spritesheet")
        val pixmap = if (stagedPath == null) {
            Pixmap(Gdx.files.classpath(path))
        } else {
            Pixmap(Gdx.files.absolute(stagedPath))
        }
        try {
            val pixels = IntArray(pixmap.width * pixmap.height)
            for (y in 0 until pixmap.height) {
                for (x in 0 until pixmap.width) {
                    val bottomLeftY = pixmap.height - 1 - y
                    pixels[bottomLeftY * pixmap.width + x] = pixmap.getPixel(x, y)
                }
            }
            return SpriteSheet(pixmap.width, pixmap.height, pixels, tileWidth, tileHeight)
        } finally {
            pixmap.dispose()
        }
    }
}
