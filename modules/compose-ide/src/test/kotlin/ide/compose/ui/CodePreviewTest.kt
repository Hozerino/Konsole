package ide.compose.ui

import androidx.compose.ui.graphics.toPixelMap
import konsole.TileMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class CodePreviewTest {
    private fun analyze(
        source: String,
        cursor: Int = source.length,
        sheetWidth: Int = 64,
        sheetHeight: Int = 64,
        mapWidth: Int = 8,
        mapHeight: Int = 8,
        mapTileWidth: Int = 8,
        mapTileHeight: Int = 8,
        tileAt: (Int, Int) -> Int = { x, y -> if (x == 0 && y == 0) 0 else TileMap.EMPTY },
    ): CodePreview? = analyzeCodePreview(
        source = source,
        cursor = cursor,
        sheetWidth = sheetWidth,
        sheetHeight = sheetHeight,
        mapWidth = mapWidth,
        mapHeight = mapHeight,
        mapTileWidth = mapTileWidth,
        mapTileHeight = mapTileHeight,
        tileAt = tileAt,
    )

    @Test
    fun previewsSprAcrossCaretPositionsAndAnchorsAtClosingParen() {
        val source = "graphics.spr(8, 16, playerX, playerY, 16, 8, true, false)"
        val closeParen = source.lastIndexOf(')')
        val cursors = listOf(
            source.indexOf("spr"),
            source.indexOf("spr") + 2,
            source.indexOf("spr") + 3,
            source.indexOf("playerX"),
            closeParen,
            source.length,
        )

        cursors.forEach { cursor ->
            val preview = analyze(source, cursor = cursor)
            assertNotNull(preview, "Expected preview at cursor $cursor")
            assertEquals(CodePreview.Kind.SPRITE, preview.kind)
            assertEquals(8, preview.left)
            assertEquals(16, preview.top)
            assertEquals(16, preview.width)
            assertEquals(8, preview.height)
            assertEquals(true, preview.flipX)
            assertEquals(false, preview.flipY)
            assertEquals(closeParen, preview.closeParenIndex)
        }
    }

    @Test
    fun returnsNullWhenCaretMovesOutsideCall() {
        val source = "val a = 1\ngraphics.spr(0, 0, 10, 10)\nval b = 2"
        assertNull(analyze(source, cursor = 0))
        assertNull(analyze(source, cursor = source.indexOf("graphics")))
        assertNull(analyze(source, cursor = source.indexOf("val b")))
    }

    @Test
    fun previewsSprInsideNestedParenthesizedDestinationArgs() {
        val source = "graphics.spr(0, 0, (playerX + 1), playerY)"
        val insideNested = source.indexOf("playerX") + 2
        val preview = analyze(source, cursor = insideNested)

        assertNotNull(preview)
        assertEquals(0, preview.left)
        assertEquals(0, preview.top)
        assertEquals(8, preview.width)
        assertEquals(8, preview.height)
    }

    @Test
    fun ignoresOuterUnrelatedCallWrappingSpr() {
        val source = "println(graphics.spr(0, 0, 10, 10))"
        assertNull(analyze(source, cursor = source.length))
        assertNotNull(analyze(source, cursor = source.indexOf("spr")))
    }

    @Test
    fun previewsSprTileWithNamedArgsAndTrailingComma() {
        val source = """
            graphics.sprTile(
                tileX = 2,
                tileY = 3,
                x = px,
                y = py,
                widthTiles = 2,
                flipY = true,
            )
        """.trimIndent()

        val preview = analyze(source)
        assertNotNull(preview)
        assertEquals(CodePreview.Kind.SPRITE, preview.kind)
        assertEquals(16, preview.left)
        assertEquals(24, preview.top)
        assertEquals(16, preview.width)
        assertEquals(8, preview.height)
        assertEquals(false, preview.flipX)
        assertEquals(true, preview.flipY)
    }

    @Test
    fun previewsSpriteSheetDrawRegionAndDrawTile() {
        val regionSource = "sheet.drawRegion(fb, 8, 8, x, y, 16, 16)"
        val region = analyze(regionSource)
        assertNotNull(region)
        assertEquals(CodePreview.Kind.SPRITE, region.kind)
        assertEquals(8, region.left)
        assertEquals(8, region.top)
        assertEquals(16, region.width)
        assertEquals(16, region.height)

        val tileSource = "sheet.drawTile(fb, 1, 2, x, y, 2, 1)"
        val tile = analyze(tileSource)
        assertNotNull(tile)
        assertEquals(8, tile.left)
        assertEquals(16, tile.top)
        assertEquals(16, tile.width)
        assertEquals(8, tile.height)
    }

    @Test
    fun previewsMapWithDefaultAndExplicitBounds() {
        val fullSource = "graphics.map(0, 0)"
        val full = analyze(fullSource, mapWidth = 4, mapHeight = 3) { x, y -> y * 4 + x }
        assertNotNull(full)
        assertEquals(CodePreview.Kind.TILEMAP, full.kind)
        assertEquals(0, full.left)
        assertEquals(0, full.top)
        assertEquals(4, full.width)
        assertEquals(3, full.height)
        assertEquals((0 until 12).toList(), full.tiles)

        val subSource = "graphics.map(-camX, -camY, 1, 1, 2, 2)"
        val sub = analyze(subSource, mapWidth = 4, mapHeight = 3) { x, y -> y * 4 + x }
        assertNotNull(sub)
        assertEquals(1, sub.left)
        assertEquals(1, sub.top)
        assertEquals(2, sub.width)
        assertEquals(2, sub.height)
        assertEquals(listOf(5, 6, 9, 10), sub.tiles)
    }

    @Test
    fun previewsLargeValidTileMapsBeyond4096Tiles() {
        val source = "graphics.map(0, 0)"
        val preview = analyze(source, mapWidth = 80, mapHeight = 80) { _, _ -> 0 }
        assertNotNull(preview)
        assertEquals(80, preview.width)
        assertEquals(80, preview.height)
        assertEquals(6400, preview.tiles.size)
    }

    @Test
    fun rejectsIncompleteOrMalformedCalls() {
        assertNull(analyze("graphics.spr(0, 0, 10, 10"))
        assertNull(analyze("graphics.spr(0, 0, 10)"))
        assertNull(analyze("graphics.spr(0, 0, , 10)"))
        assertNull(analyze("graphics.spr(0, 0, x +, 10)"))
        assertNull(analyze("graphics.spr(0, 0, 10, 10, width = )"))
        assertNull(analyze("graphics.spr(0, 0, 10, 10, unknown = 8)"))
        assertNull(analyze("graphics.spr(0, 0, 10, 10, sourceX = 8)"))
        assertNull(analyze("graphics.spr(sourceY = 0, 0, 10, 10)"))
        assertNull(analyze("graphics.spr(0, 0, \"10\", 10)"))
        assertNull(analyze("graphics.spr(0, 0, true, 10)"))
        assertNull(analyze("graphics.spr(0, 0, 10.5, 10)"))
        assertNull(analyze("graphics.spr(0L, 0, 10, 10)"))
        assertNull(analyze("graphics.spr(0, 0, 10, 10, flipX = 1)"))
        assertNull(analyze("graphics.map(0)"))
        assertNull(analyze("graphics.map()"))
    }

    @Test
    fun rejectsOutOfBoundsAndInvalidMapTiles() {
        assertNull(analyze("graphics.spr(-1, 0, 10, 10)"))
        assertNull(analyze("graphics.spr(60, 0, 10, 10, 8, 8)", sheetWidth = 64, sheetHeight = 64))
        assertNull(analyze("graphics.spr(0, 0, 10, 10, 0, 8)"))
        assertNull(analyze("graphics.sprTile(8, 0, 10, 10)", sheetWidth = 64, sheetHeight = 64))
        assertNull(analyze("graphics.sprTile(7, 0, 10, 10, 2, 1)", sheetWidth = 64, sheetHeight = 64))
        assertNull(analyze("graphics.map(0, 0, 8, 0)", mapWidth = 8, mapHeight = 8))
        assertNull(analyze("graphics.map(0, 0, 4, 0, 5, 1)", mapWidth = 8, mapHeight = 8))
        assertNull(analyze("graphics.map(0, 0, 0, 0, 0, 1)", mapWidth = 8, mapHeight = 8))
        // Sheet has 64 tiles (8x8); tile index 64 is out of bounds at runtime.
        assertNull(analyze("graphics.map(0, 0)", sheetWidth = 64, sheetHeight = 64) { _, _ -> 64 })
    }

    @Test
    fun ignoresCommentsStringsDeclarationsAndWrongReceivers() {
        assertNull(analyze("// graphics.spr(0, 0, 10, 10)"))
        assertNull(analyze("/* graphics.spr(0, 0, 10, 10) */"))
        assertNull(analyze("\"graphics.spr(0, 0, 10, 10)\""))
        assertNull(analyze("fun spr(a: Int, b: Int, c: Int, d: Int) {}"))
        assertNull(analyze("spr(0, 0, 10, 10)"))
        assertNull(analyze("val player = Player()\nplayer.spr(0, 0, 10, 10)"))
        assertNull(analyze("val sheet = SpriteSheet(64, 64, IntArray(64 * 64))\nsheet.spr(0, 0, 10, 10)"))
        assertNull(analyze("val g: Graphics\ng.drawTile(fb, 0, 0, 10, 10)"))
    }

    @Test
    fun rendersTileMapPreviewImageWithTransparentEmptyCells() {
        val sheetWidth = 16
        val sheetHeight = 16
        val pixels = IntArray(sheetWidth * sheetHeight)
        // Tile 0 (top-left 8x8): solid red RGBA (0xFF0000FF)
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                pixels[y * sheetWidth + x] = 0xFF0000FF.toInt()
            }
        }
        val preview = CodePreview(
            kind = CodePreview.Kind.TILEMAP,
            left = 0,
            top = 0,
            width = 2,
            height = 1,
            closeParenIndex = 17,
            tiles = listOf(0, TileMap.EMPTY),
            columns = 2,
            tileWidth = 8,
            tileHeight = 8,
        )

        val bitmap = renderTileMapPreviewImage(preview, sheetWidth, sheetHeight, pixels)
        assertNotNull(bitmap)
        val pixelMap = bitmap.toPixelMap()
        assertEquals(16, pixelMap.width)
        assertEquals(8, pixelMap.height)
        assertEquals(1f, pixelMap[0, 0].red)
        assertEquals(1f, pixelMap[0, 0].alpha)
        assertEquals(0f, pixelMap[8, 0].alpha)
    }
}
