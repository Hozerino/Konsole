package konsole

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SpriteSheetTest {
    init {
        TestColors.installPalette()
    }
    @Test
    fun `draws sprites by index with top row numbered first`() {
        val sheet = SpriteSheet(
            width = 4,
            height = 2,
            pixels = intArrayOf(
                Colors.TRANSPARENT, Colors.TRANSPARENT, Colors.TRANSPARENT, Colors.TRANSPARENT,
                TestColors.RED, Colors.TRANSPARENT, TestColors.GREEN, Colors.TRANSPARENT
            ),
            tileWidth = 2,
            tileHeight = 2
        )
        val framebuffer = Framebuffer(4, 2)

        sheet.draw(framebuffer, index = 0, x = 0, y = 0)
        sheet.draw(framebuffer, index = 1, x = 2, y = 0)

        assertEquals(TestColors.RED, framebuffer.getPixel(0, 1))
        assertEquals(Colors.TRANSPARENT, framebuffer.getPixel(0, 0))
        assertEquals(TestColors.GREEN, framebuffer.getPixel(2, 1))
    }

    @Test
    fun `transparent pixels preserve existing destination pixels`() {
        val sheet = SpriteSheet(1, 1, intArrayOf(Colors.TRANSPARENT), 1, 1)
        val framebuffer = Framebuffer(1, 1)
        framebuffer.setPixel(0, 0, "RED")

        sheet.draw(framebuffer, index = 0, x = 0, y = 0)

        assertEquals(TestColors.RED, framebuffer.getPixel(0, 0))
    }

    @Test
    fun `draws arbitrary pixel regions from top left source coordinates`() {
        val sheet = SpriteSheet(
            width = 4,
            height = 3,
            pixels = intArrayOf(
                TestColors.GRAY, TestColors.ORANGE, TestColors.LIGHT_GRAY, TestColors.DARK_GRAY,
                TestColors.YELLOW, TestColors.CYAN, TestColors.MAGENTA, TestColors.BLACK,
                TestColors.RED, TestColors.GREEN, TestColors.BLUE, TestColors.WHITE
            ),
            tileWidth = 2,
            tileHeight = 1
        )
        val framebuffer = Framebuffer(2, 1)

        sheet.drawRegion(framebuffer, sourceX = 1, sourceY = 0, x = 0, y = 0, width = 2, height = 1)

        assertEquals(TestColors.GREEN, framebuffer.getPixel(0, 0))
        assertEquals(TestColors.BLUE, framebuffer.getPixel(1, 0))
    }

    @Test
    fun `draws tiles by x and y tile coordinates`() {
        val sheet = SpriteSheet(
            width = 4,
            height = 2,
            pixels = intArrayOf(
                TestColors.RED, TestColors.RED, TestColors.GREEN, TestColors.GREEN,
                TestColors.RED, TestColors.RED, TestColors.GREEN, TestColors.GREEN
            ),
            tileWidth = 2,
            tileHeight = 2
        )
        val framebuffer = Framebuffer(2, 2)

        sheet.drawTile(framebuffer, tileX = 1, tileY = 0, x = 0, y = 0)

        assertEquals(TestColors.GREEN, framebuffer.getPixel(0, 0))
        assertEquals(TestColors.GREEN, framebuffer.getPixel(1, 1))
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

    @Test
    fun `rejects pixel regions outside the spritesheet`() {
        val sheet = SpriteSheet(16, 8, IntArray(16 * 8), 8, 8)

        assertFailsWith<IllegalArgumentException> {
            sheet.drawRegion(Framebuffer(8, 8), sourceX = 9, sourceY = 0, x = 0, y = 0, width = 8, height = 8)
        }
    }
}
