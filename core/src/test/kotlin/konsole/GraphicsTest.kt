package konsole

import kotlin.test.Test
import kotlin.test.assertEquals

class GraphicsTest {
    @Test
    fun `dot draws a single pixel`() {
        val framebuffer = Framebuffer(4, 4)
        val graphics = Graphics(framebuffer)

        graphics.dot(1, 2, Colors.RED)

        assertEquals(Colors.RED, framebuffer.getPixel(1, 2))
        assertEquals(Colors.TRANSPARENT, framebuffer.getPixel(0, 0))
    }

    @Test
    fun `rect can draw an outline with a fill`() {
        val framebuffer = Framebuffer(5, 5)
        val graphics = Graphics(framebuffer)

        graphics.rect(1, 1, 3, 3, Colors.WHITE, Colors.BLUE)

        assertEquals(Colors.WHITE, framebuffer.getPixel(1, 1))
        assertEquals(Colors.WHITE, framebuffer.getPixel(2, 1))
        assertEquals(Colors.BLUE, framebuffer.getPixel(2, 2))
        assertEquals(Colors.TRANSPARENT, framebuffer.getPixel(0, 0))
    }

    @Test
    fun `filled rect covers inclusive corners`() {
        val framebuffer = Framebuffer(4, 4)
        val graphics = Graphics(framebuffer)

        graphics.rect(0, 0, 2, 2, Colors.RED)

        assertEquals(Colors.RED, framebuffer.getPixel(0, 0))
        assertEquals(Colors.RED, framebuffer.getPixel(2, 2))
        assertEquals(Colors.TRANSPARENT, framebuffer.getPixel(3, 3))
    }

    @Test
    fun `circle is filled and clipped`() {
        val framebuffer = Framebuffer(9, 9)
        val graphics = Graphics(framebuffer)

        graphics.circle(4, 4, 2, Colors.RED)

        assertEquals(Colors.RED, framebuffer.getPixel(4, 4))
        assertEquals(Colors.RED, framebuffer.getPixel(4, 6))
        assertEquals(Colors.TRANSPARENT, framebuffer.getPixel(0, 0))
    }

    @Test
    fun `line includes both endpoints`() {
        val framebuffer = Framebuffer(5, 5)
        val graphics = Graphics(framebuffer)

        graphics.line(0, 0, 4, 4, Colors.RED)

        assertEquals(Colors.RED, framebuffer.getPixel(0, 0))
        assertEquals(Colors.RED, framebuffer.getPixel(2, 2))
        assertEquals(Colors.RED, framebuffer.getPixel(4, 4))
    }

    @Test
    fun `spr uses pixel source coordinates and dimensions`() {
        val sheet = SpriteSheet(
            width = 4,
            height = 2,
            pixels = intArrayOf(
                Colors.YELLOW, Colors.CYAN, Colors.MAGENTA, Colors.BLACK,
                Colors.RED, Colors.GREEN, Colors.BLUE, Colors.WHITE
            ),
            tileWidth = 2,
            tileHeight = 2
        )
        val framebuffer = Framebuffer(2, 1)
        val graphics = Graphics(framebuffer, sheet)

        graphics.spr(sourceX = 1, sourceY = 0, x = 0, y = 0, width = 2, height = 1)

        assertEquals(Colors.GREEN, framebuffer.getPixel(0, 0))
        assertEquals(Colors.BLUE, framebuffer.getPixel(1, 0))
    }

    @Test
    fun `sprTile addresses tiles by tile coordinates`() {
        val sheet = SpriteSheet(
            width = 16,
            height = 8,
            pixels = IntArray(16 * 8) { index ->
                if (index % 16 < 8) Colors.RED else Colors.GREEN
            }
        )
        val framebuffer = Framebuffer(8, 8)
        val graphics = Graphics(framebuffer, sheet)

        graphics.sprTile(tileX = 1, tileY = 0, x = 0, y = 0)

        assertEquals(Colors.GREEN, framebuffer.getPixel(0, 0))
        assertEquals(Colors.GREEN, framebuffer.getPixel(7, 7))
    }
}
