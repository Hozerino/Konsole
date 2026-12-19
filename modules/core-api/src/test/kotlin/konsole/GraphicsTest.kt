package konsole

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GraphicsTest {
    init {
        TestColors.installPalette()
    }

    @Test
    fun `screen dimensions expose framebuffer size through read only properties`() {
        val graphics = Graphics(Framebuffer(96, 64))

        assertEquals(96, graphics.screenWidth)
        assertEquals(64, graphics.screenHeight)
    }

    @Test
    fun `dot draws a single pixel`() {
        val framebuffer = Framebuffer(4, 4)
        val graphics = Graphics(framebuffer)

        graphics.dot(1, 2, "RED")

        assertEquals(TestColors.RED, framebuffer.getPixel(1, 2))
        assertEquals(Colors.TRANSPARENT, framebuffer.getPixel(0, 0))
    }

    @Test
    fun `rect can draw an outline with a fill`() {
        val framebuffer = Framebuffer(5, 5)
        val graphics = Graphics(framebuffer)

        graphics.rect(1, 1, 3, 3, "WHITE", "BLUE")

        assertEquals(TestColors.WHITE, framebuffer.getPixel(1, 1))
        assertEquals(TestColors.WHITE, framebuffer.getPixel(2, 1))
        assertEquals(TestColors.BLUE, framebuffer.getPixel(2, 2))
        assertEquals(Colors.TRANSPARENT, framebuffer.getPixel(0, 0))
    }

    @Test
    fun `filled rect covers inclusive corners`() {
        val framebuffer = Framebuffer(4, 4)
        val graphics = Graphics(framebuffer)

        graphics.rect(0, 0, 2, 2, "RED")

        assertEquals(TestColors.RED, framebuffer.getPixel(0, 0))
        assertEquals(TestColors.RED, framebuffer.getPixel(2, 2))
        assertEquals(Colors.TRANSPARENT, framebuffer.getPixel(3, 3))
    }

    @Test
    fun `circle is filled and clipped`() {
        val framebuffer = Framebuffer(9, 9)
        val graphics = Graphics(framebuffer)

        graphics.circle(4, 4, 2, "RED")

        assertEquals(TestColors.RED, framebuffer.getPixel(4, 4))
        assertEquals(TestColors.RED, framebuffer.getPixel(4, 6))
        assertEquals(Colors.TRANSPARENT, framebuffer.getPixel(0, 0))
    }

    @Test
    fun `line includes both endpoints`() {
        val framebuffer = Framebuffer(5, 5)
        val graphics = Graphics(framebuffer)

        graphics.line(0, 0, 4, 4, "RED")

        assertEquals(TestColors.RED, framebuffer.getPixel(0, 0))
        assertEquals(TestColors.RED, framebuffer.getPixel(2, 2))
        assertEquals(TestColors.RED, framebuffer.getPixel(4, 4))
    }

    @Test
    fun `spr draws a tile at destination coordinates before source coordinates`() {
        val sheet = SpriteSheet(
            width = 16,
            height = 8,
            pixels = IntArray(16 * 8) { index ->
                if (index % 16 < 8) TestColors.RED else TestColors.GREEN
            }
        )
        val framebuffer = Framebuffer(8, 8)
        val graphics = Graphics(framebuffer, sheet)

        graphics.spr(0, 0, 1, 0)

        assertEquals(TestColors.GREEN, framebuffer.getPixel(0, 0))
        assertEquals(TestColors.GREEN, framebuffer.getPixel(7, 7))
    }

    @Test
    fun `drawing rejects colors missing from the loaded palette`() {
        val graphics = Graphics(Framebuffer(2, 2))

        val error = assertFailsWith<IllegalArgumentException> {
            graphics.cls("MISSING")
        }

        assertTrue(error.message.orEmpty().contains("Unknown palette color 'MISSING'"))
    }

    @Test
    fun `map draws rows downward from the first cell top left`() {
        val sheet = SpriteSheet(
            width = 16,
            height = 8,
            pixels = IntArray(16 * 8) { index ->
                if (index % 16 < 8) TestColors.RED else TestColors.GREEN
            },
        )
        val map = TileMap(
            width = 2,
            height = 2,
            tiles = intArrayOf(1, 0, 0, 1),
        )
        val framebuffer = Framebuffer(16, 16)
        val graphics = Graphics(framebuffer, sheet, map)

        graphics.map(x = 0, y = 0)

        assertEquals(TestColors.GREEN, framebuffer.getPixel(0, 0))
        assertEquals(TestColors.RED, framebuffer.getPixel(8, 0))
        assertEquals(TestColors.RED, framebuffer.getPixel(0, 8))
        assertEquals(TestColors.GREEN, framebuffer.getPixel(8, 8))
    }

    @Test
    fun `map source offset defaults to the rest of the map`() {
        val sheet = SpriteSheet(
            width = 16,
            height = 8,
            pixels = IntArray(16 * 8) { index ->
                if (index % 16 < 8) TestColors.RED else TestColors.GREEN
            },
        )
        val map = TileMap(
            width = 3,
            height = 2,
            tiles = intArrayOf(0, 1, 0, 1, 0, 1),
        )
        val framebuffer = Framebuffer(16, 8)
        val graphics = Graphics(framebuffer, sheet, map)

        graphics.map(x = 0, y = 0, tileX = 1, tileY = 1)

        assertEquals(TestColors.RED, framebuffer.getPixel(0, 0))
        assertEquals(TestColors.GREEN, framebuffer.getPixel(8, 0))
    }

    @Test
    fun `map reports the requested region when it is outside the map`() {
        val sheet = SpriteSheet(8, 8, IntArray(64) { TestColors.RED })
        val map = TileMap(2, 2, intArrayOf(0, 0, 0, 0))
        val graphics = Graphics(Framebuffer(16, 16), sheet, map)

        val error = assertFailsWith<IllegalArgumentException> {
            graphics.map(0, 0, tileX = 1, tileY = 0, widthTiles = 2, heightTiles = 1)
        }
        assertTrue(error.message.orEmpty().contains("(1, 0) 2x1"))
        assertTrue(error.message.orEmpty().contains("2x2"))
    }

    @Test
    fun `map skips empty cells`() {
        val sheet = SpriteSheet(8, 8, IntArray(64) { TestColors.RED })
        val map = TileMap(2, 1, intArrayOf(-1, 0))
        val framebuffer = Framebuffer(16, 8)
        val graphics = Graphics(framebuffer, sheet, map)

        graphics.map(x = 0, y = 0)

        assertEquals(Colors.TRANSPARENT, framebuffer.getPixel(0, 0))
        assertEquals(TestColors.RED, framebuffer.getPixel(8, 0))
    }

    @Test
    fun `map draws flipped cells using the stored orientation`() {
        val sheet = SpriteSheet(
            width = 8,
            height = 8,
            pixels = IntArray(64) { index ->
                val x = index % 8
                val y = index / 8
                when {
                    x < 4 && y < 4 -> TestColors.RED
                    x >= 4 && y < 4 -> TestColors.GREEN
                    x < 4 -> TestColors.BLUE
                    else -> TestColors.YELLOW
                }
            },
        )
        val map = TileMap(3, 1, intArrayOf(0, 0, 0))
        map.setFlipped(0, 0, 0, flipX = true, flipY = false)
        map.setFlipped(1, 0, 0, flipX = false, flipY = true)
        map.setFlipped(2, 0, 0, flipX = true, flipY = true)
        val framebuffer = Framebuffer(24, 8)
        val graphics = Graphics(framebuffer, sheet, map)

        graphics.map(x = 0, y = 0)

        assertEquals(TestColors.GREEN, framebuffer.getPixel(0, 0))
        assertEquals(TestColors.BLUE, framebuffer.getPixel(8, 0))
        assertEquals(TestColors.YELLOW, framebuffer.getPixel(16, 0))
        assertTrue(graphics.mflipX(0, 0))
        assertTrue(graphics.mflipY(1, 0))
    }

    @Test
    fun `mset stores cell flips and mget returns the plain tile`() {
        val sheet = SpriteSheet(8, 8, IntArray(64) { TestColors.RED })
        val map = TileMap(1, 1, intArrayOf(-1))
        val graphics = Graphics(Framebuffer(8, 8), sheet, map)

        graphics.mset(0, 0, 4, flipX = true, flipY = true)
        assertEquals(4, graphics.mget(0, 0))
        assertTrue(graphics.mflipX(0, 0))
        assertTrue(graphics.mflipY(0, 0))

        graphics.mset(0, 0, 4)
        assertEquals(4, graphics.mget(0, 0))
        assertFalse(graphics.mflipX(0, 0))
        assertFalse(graphics.mflipY(0, 0))
    }

    @Test
    fun `map clips offscreen cells while drawing partially visible tiles`() {
        val sheet = SpriteSheet(8, 8, IntArray(64) { TestColors.RED })
        val map = TileMap(3, 2, IntArray(6))
        val framebuffer = Framebuffer(16, 16)
        val graphics = Graphics(framebuffer, sheet, map)

        graphics.map(x = -4, y = -3)

        assertEquals(TestColors.RED, framebuffer.getPixel(0, 0))
        assertEquals(TestColors.RED, framebuffer.getPixel(3, 4))
        assertEquals(TestColors.RED, framebuffer.getPixel(4, 0))
        assertEquals(TestColors.RED, framebuffer.getPixel(15, 12))
        assertEquals(Colors.TRANSPARENT, framebuffer.getPixel(0, 13))
    }

    @Test
    fun `map keeps a tile visible when sprite dimensions exceed map spacing`() {
        val sheet = SpriteSheet(8, 8, IntArray(64) { TestColors.RED })
        val map = TileMap(2, 1, intArrayOf(0, TileMap.EMPTY), tileWidth = 4, tileHeight = 4)
        val framebuffer = Framebuffer(4, 4)
        val graphics = Graphics(framebuffer, sheet, map)

        graphics.map(x = -7, y = 0)

        assertEquals(TestColors.RED, framebuffer.getPixel(0, 0))
    }

    @Test
    fun `map rejects tile indices outside the sheet`() {
        val sheet = SpriteSheet(8, 8, IntArray(64) { TestColors.RED })
        val map = TileMap(1, 1, intArrayOf(2))
        val graphics = Graphics(Framebuffer(8, 8), sheet, map)

        assertFailsWith<IllegalArgumentException> {
            graphics.map(0, 0)
        }
    }

    @Test
    fun `mget and mset read and write map cells`() {
        val sheet = SpriteSheet(8, 8, IntArray(64) { TestColors.RED })
        val map = TileMap(2, 2, IntArray(4) { -1 })
        val graphics = Graphics(Framebuffer(8, 8), sheet, map)

        graphics.mset(1, 1, 0)

        assertEquals(0, graphics.mget(1, 1))
        assertEquals(-1, graphics.mget(0, 0))
        assertEquals(-1, graphics.mget(9, 9))
    }

    @Test
    fun `fget and fset use named flags`() {
        TileFlags.load("flags=SOLID,HAZARD\n")
        try {
            val sheet = SpriteSheet(8, 8, IntArray(64) { TestColors.RED })
            val graphics = Graphics(Framebuffer(8, 8), sheet)

            graphics.fset(0, "SOLID", true)

            assertTrue(graphics.fget(0, "SOLID"))
            assertTrue(graphics.getFlagTile(0, "SOLID"))
            assertFalse(graphics.fget(-1, "SOLID"))
            assertFailsWith<IllegalArgumentException> {
                graphics.fget(0, "MISSING")
            }
        } finally {
            TileFlags.reset()
        }
    }

    @Test
    fun `print draws a glyph in white at the requested position`() {
        val framebuffer = Framebuffer(64, 64)
        val graphics = Graphics(framebuffer)

        graphics.print(2, 3, "A", size = TextSize.SMALL)

        assertEquals(TestColors.WHITE, framebuffer.getPixel(3, 3))
        assertEquals(TestColors.WHITE, framebuffer.getPixel(2, 4))
        assertEquals(TestColors.WHITE, framebuffer.getPixel(6, 7))
        assertEquals(Colors.TRANSPARENT, framebuffer.getPixel(2, 3))
        assertEquals(Colors.TRANSPARENT, framebuffer.getPixel(0, 0))
    }

    @Test
    fun `print uses the requested palette color`() {
        val framebuffer = Framebuffer(64, 64)
        val graphics = Graphics(framebuffer)

        graphics.print(2, 3, "A", "RED", TextSize.SMALL)

        assertEquals(TestColors.RED, framebuffer.getPixel(3, 3))
        assertEquals(TestColors.RED, framebuffer.getPixel(6, 7))
        assertEquals(Colors.TRANSPARENT, framebuffer.getPixel(2, 3))
    }

    @Test
    fun `print defaults color to white and size to auto`() {
        val default = Framebuffer(192, 192)
        val explicit = Framebuffer(192, 192)
        val small = Framebuffer(192, 192)

        Graphics(default).print(0, 0, "A")
        Graphics(explicit).print(0, 0, "A", "WHITE", TextSize.AUTO)
        Graphics(small).print(0, 0, "A", "WHITE", TextSize.SMALL)

        assertTrue(default.getPixels().contentEquals(explicit.getPixels()))
        assertFalse(default.getPixels().contentEquals(small.getPixels()))
    }

    @Test
    fun `print rejects colors missing from the loaded palette`() {
        val graphics = Graphics(Framebuffer(64, 64))

        val error = assertFailsWith<IllegalArgumentException> {
            graphics.print(0, 0, "A", "MISSING")
        }

        assertTrue(error.message.orEmpty().contains("Unknown palette color 'MISSING'"))
    }

    @Test
    fun `print chooses scales from the shorter screen edge`() {
        val cases = listOf(
            Triple(32, 32, listOf(1, 1, 2, 3)),
            Triple(64, 64, listOf(1, 1, 2, 3)),
            Triple(128, 128, listOf(1, 1, 2, 3)),
            Triple(192, 192, listOf(2, 1, 2, 3)),
            Triple(320, 240, listOf(2, 1, 2, 3)),
            Triple(640, 360, listOf(3, 2, 4, 6)),
            Triple(1280, 720, listOf(6, 4, 8, 12)),
            Triple(1920, 1080, listOf(8, 6, 12, 18)),
        )

        cases.forEach { (width, height, expected) ->
            assertEquals(expected[0], BitmapFont.scaleFor(TextSize.AUTO, width, height))
            assertEquals(expected[1], BitmapFont.scaleFor(TextSize.SMALL, width, height))
            assertEquals(expected[2], BitmapFont.scaleFor(TextSize.MEDIUM, width, height))
            assertEquals(expected[3], BitmapFont.scaleFor(TextSize.LARGE, width, height))
        }
    }

    @Test
    fun `print scales glyphs for medium and large text`() {
        val framebuffer = Framebuffer(192, 192)
        val graphics = Graphics(framebuffer)

        graphics.print(0, 0, "A", size = TextSize.SMALL)
        assertEquals(TestColors.WHITE, framebuffer.getPixel(4, 3))
        assertEquals(Colors.TRANSPARENT, framebuffer.getPixel(5, 3))

        framebuffer.clear("BLACK")
        graphics.print(0, 0, "A", size = TextSize.MEDIUM)
        assertEquals(TestColors.WHITE, framebuffer.getPixel(2, 0))
        assertEquals(TestColors.WHITE, framebuffer.getPixel(8, 6))
        assertEquals(TestColors.BLACK, framebuffer.getPixel(1, 0))
        assertEquals(TestColors.BLACK, framebuffer.getPixel(10, 6))

        framebuffer.clear("BLACK")
        graphics.print(0, 0, "A", size = TextSize.LARGE)
        assertEquals(TestColors.WHITE, framebuffer.getPixel(3, 0))
        assertEquals(TestColors.WHITE, framebuffer.getPixel(14, 11))
        assertEquals(TestColors.BLACK, framebuffer.getPixel(2, 0))
        assertEquals(TestColors.BLACK, framebuffer.getPixel(15, 9))
        assertEquals(TestColors.BLACK, framebuffer.getPixel(15, 12))
    }

    @Test
    fun `print handles newlines tabs and clipping`() {
        val framebuffer = Framebuffer(64, 64)
        val graphics = Graphics(framebuffer)

        graphics.print(0, 0, "A\nB", size = TextSize.SMALL)
        assertEquals(TestColors.WHITE, framebuffer.getPixel(0, 8))
        assertEquals(Colors.TRANSPARENT, framebuffer.getPixel(4, 8))

        framebuffer.clear("BLACK")
        graphics.print(0, 0, "A\tB", size = TextSize.SMALL)
        assertEquals(TestColors.WHITE, framebuffer.getPixel(30, 0))
        assertEquals(TestColors.BLACK, framebuffer.getPixel(36, 0))

        framebuffer.clear("BLACK")
        graphics.print(-1, -1, "A", size = TextSize.SMALL)
        assertEquals(TestColors.WHITE, framebuffer.getPixel(3, 0))
        assertEquals(TestColors.BLACK, framebuffer.getPixel(0, 0))

        framebuffer.clear("BLACK")
        graphics.print(200, 200, "A", size = TextSize.SMALL)
        assertTrue(framebuffer.getPixels().all { it == TestColors.BLACK })
    }

    @Test
    fun `print draws unsupported characters as question marks`() {
        val unknown = Framebuffer(16, 16)
        val question = Framebuffer(16, 16)

        Graphics(unknown).print(0, 0, "\u2603", size = TextSize.SMALL)
        Graphics(question).print(0, 0, "?", size = TextSize.SMALL)

        assertTrue(unknown.getPixels().contentEquals(question.getPixels()))
    }

    @Test
    fun `getFlagPixel resolves the map cell and its sprite tile`() {
        TileFlags.load("flags=SOLID\n0=SOLID\n")
        try {
            val sheet = SpriteSheet(16, 8, IntArray(16 * 8) { TestColors.RED })
            val map = TileMap(2, 2, intArrayOf(0, 1, 1, 0))
            val graphics = Graphics(Framebuffer(16, 16), sheet, map)

            assertTrue(graphics.getFlagPixel(0, 0, "SOLID"))
            assertTrue(graphics.getFlagPixel(7, 7, "SOLID"))
            assertTrue(graphics.getFlagPixel(8, 8, "SOLID"))
            assertFalse(graphics.getFlagPixel(8, 0, "SOLID"))
            assertFalse(graphics.getFlagPixel(0, 8, "SOLID"))
            assertFalse(graphics.getFlagPixel(-1, -1, "SOLID"))
            assertFailsWith<IllegalArgumentException> {
                graphics.getFlagPixel(0, 0, "MISSING")
            }
        } finally {
            TileFlags.reset()
        }
    }
}
