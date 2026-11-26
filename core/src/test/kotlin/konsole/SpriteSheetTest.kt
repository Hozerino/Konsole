package konsole

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SpriteSheetTest {
    @Test
    fun `draws sprites by index with top row numbered first`() {
        val sheet = SpriteSheet(
            width = 4,
            height = 2,
            pixels = intArrayOf(
                Colors.TRANSPARENT, Colors.TRANSPARENT, Colors.TRANSPARENT, Colors.TRANSPARENT,
                Colors.RED, Colors.TRANSPARENT, Colors.GREEN, Colors.TRANSPARENT
            ),
            tileWidth = 2,
            tileHeight = 2
        )
        val framebuffer = Framebuffer(4, 2)

        sheet.draw(framebuffer, index = 0, x = 0, y = 0)
        sheet.draw(framebuffer, index = 1, x = 2, y = 0)

        assertEquals(Colors.RED, framebuffer.getPixel(0, 1))
        assertEquals(Colors.TRANSPARENT, framebuffer.getPixel(0, 0))
        assertEquals(Colors.GREEN, framebuffer.getPixel(2, 1))
    }

    @Test
    fun `transparent pixels preserve existing destination pixels`() {
        val sheet = SpriteSheet(1, 1, intArrayOf(Colors.TRANSPARENT), 1, 1)
        val framebuffer = Framebuffer(1, 1)
        framebuffer.setPixel(0, 0, Colors.RED)

        sheet.draw(framebuffer, index = 0, x = 0, y = 0)

        assertEquals(Colors.RED, framebuffer.getPixel(0, 0))
    }

    @Test
    fun `rejects invalid sprite indices and regions`() {
        val sheet = SpriteSheet(16, 8, IntArray(16 * 8), 8, 8)

        assertFailsWith<IllegalArgumentException> {
            sheet.draw(Framebuffer(8, 8), index = 2, x = 0, y = 0)
        }
        assertFailsWith<IllegalArgumentException> {
            sheet.draw(Framebuffer(16, 8), index = 1, x = 0, y = 0, spriteWidth = 2)
        }
    }
}
