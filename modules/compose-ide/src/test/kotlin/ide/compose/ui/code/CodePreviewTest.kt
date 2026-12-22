package ide.compose.ui.code

import ide.compose.ui.code.preview.*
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
        screenWidth: Int = 64,
        screenHeight: Int = 64,
        flipBitsAt: (Int, Int) -> Int = { _, _ -> 0 },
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
        screenWidth = screenWidth,
        screenHeight = screenHeight,
        tileAt = tileAt,
        flipBitsAt = flipBitsAt,
    )

    @Test
    fun previewsSprAcrossCaretPositionsAndAnchorsAtClosingParen() {
        val source = "graphics.spr(playerX, playerY, 1, 2, 2, 1, true, false)"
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
        val source = "val a = 1\ngraphics.spr(10, 10, 0, 0)\nval b = 2"
        assertNull(analyze(source, cursor = 0))
        assertNull(analyze(source, cursor = source.indexOf("graphics")))
        assertNull(analyze(source, cursor = source.indexOf("val b")))
    }

    @Test
    fun previewsSprInsideNestedParenthesizedDestinationArgs() {
        val source = "graphics.spr((playerX + 1), playerY, 0, 0)"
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
        val source = "println(graphics.spr(10, 10, 0, 0))"
        assertNull(analyze(source, cursor = source.length))
        assertNotNull(analyze(source, cursor = source.indexOf("spr")))
    }

    @Test
    fun previewsSprWithNamedArgsAndTrailingComma() {
        val source = """
            graphics.spr(
                x = px,
                y = py,
                tileX = 2,
                tileY = 3,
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
    fun clipsMapPreviewToProjectScreenStartingAtSelectedSourceCell() {
        val preview = analyze(
            "graphics.map(0, 0, 4, 1)",
            mapWidth = 20,
            mapHeight = 20,
            screenWidth = 32,
            screenHeight = 16,
        ) { x, y -> y * 8 + x }

        assertNotNull(preview)
        assertEquals(CodePreview.Kind.TILEMAP, preview.kind)
        assertEquals(4, preview.left)
        assertEquals(1, preview.top)
        assertEquals(4, preview.width)
        assertEquals(2, preview.height)
        assertEquals(listOf(12, 13, 14, 15, 20, 21, 22, 23), preview.tiles)
        assertEquals(32, preview.pixelWidth)
        assertEquals(16, preview.pixelHeight)
    }

    @Test
    fun clipsOversizedExplicitMapDimensionsButKeepsSmallerDimensions() {
        val oversized = analyze(
            "graphics.map(px, py, 2, 3, 10, 10)",
            mapWidth = 20,
            mapHeight = 20,
            screenWidth = 24,
            screenHeight = 16,
        ) { x, y -> (y % 8) * 8 + (x % 8) }
        assertNotNull(oversized)
        assertEquals(3, oversized.width)
        assertEquals(2, oversized.height)
        assertEquals(6, oversized.tiles.size)
        assertEquals(2, oversized.left)
        assertEquals(3, oversized.top)

        val smaller = analyze(
            "graphics.map(px, py, 2, 3, 2, 1)",
            mapWidth = 20,
            mapHeight = 20,
            screenWidth = 24,
            screenHeight = 16,
        )
        assertNotNull(smaller)
        assertEquals(2, smaller.width)
        assertEquals(1, smaller.height)
    }

    @Test
    fun clipsPartialLastTilePixelsForCustomTileSpacing() {
        val preview = analyze(
            "graphics.map(cameraX, -cameraY, 1, 2, 4, 4)",
            mapWidth = 8,
            mapHeight = 8,
            mapTileWidth = 10,
            mapTileHeight = 8,
            screenWidth = 14,
            screenHeight = 9,
        ) { x, y -> y * 8 + x }

        assertNotNull(preview)
        assertEquals(2, preview.width)
        assertEquals(2, preview.height)
        assertEquals(14, preview.pixelWidth)
        assertEquals(9, preview.pixelHeight)
        assertEquals(listOf(17, 18, 25, 26), preview.tiles)
    }

    @Test
    fun showsEmptyStateWhenVisibleMapRegionHasNoDrawableTiles() {
        val preview = analyze(
            "graphics.map(0, 0, 4, 1)",
            mapWidth = 8,
            mapHeight = 8,
            screenWidth = 16,
            screenHeight = 16,
        ) { _, _ -> TileMap.EMPTY }

        assertNotNull(preview)
        assertEquals(CodePreview.Kind.TILEMAP, preview.kind)
        assertEquals("No map tiles in the visible screen-sized region.", preview.emptyMessage)
    }

    @Test
    fun clipsLargeValidTileMapsBeforeApplyingPreviewCellLimit() {
        val source = "graphics.map(0, 0)"
        val preview = analyze(source, mapWidth = 80, mapHeight = 80) { _, _ -> 0 }
        assertNotNull(preview)
        assertEquals(8, preview.width)
        assertEquals(8, preview.height)
        assertEquals(64, preview.tiles.size)
    }

    @Test
    fun rejectsIncompleteOrMalformedCalls() {
        assertNull(analyze("graphics.spr(10, 10, 0, 0"))
        assertNull(analyze("graphics.spr(10, 10, 0)"))
        assertNull(analyze("graphics.spr(10, 10, , 0)"))
        assertNull(analyze("graphics.spr(x +, 10, 0, 0)"))
        assertNull(analyze("graphics.spr(10, 10, 0, 0, widthTiles = )"))
        assertNull(analyze("graphics.spr(10, 10, 0, 0, unknown = 8)"))
        assertNull(analyze("graphics.spr(10, 10, 0, 0, sourceX = 8)"))
        assertNull(analyze("graphics.spr(y = 10, 10, 0, 0)"))
        assertNull(analyze("graphics.spr(\"10\", 10, 0, 0)"))
        assertNull(analyze("graphics.spr(true, 10, 0, 0)"))
        assertNull(analyze("graphics.spr(10.5, 10, 0, 0)"))
        assertNull(analyze("graphics.spr(10L, 10, 0, 0)"))
        assertNull(analyze("graphics.spr(10, 10, 0, 0, flipX = 1)"))
        assertNull(analyze("graphics.map(0)"))
        assertNull(analyze("graphics.map()"))
    }

    @Test
    fun showsRuntimeErrorsForOutOfBoundsSpriteAndMapCalls() {
        assertEquals("tileX is outside the sheet", analyze("graphics.spr(10, 10, -1, 0)")?.errorMessage)
        assertEquals(
            "tile region extends beyond the sheet",
            analyze("graphics.spr(10, 10, 7, 0, 2, 1)", sheetWidth = 64, sheetHeight = 64)?.errorMessage,
        )
        assertEquals(
            "tileWidth must be positive",
            analyze("graphics.spr(10, 10, 0, 0, 0, 1)")?.errorMessage,
        )
        assertEquals(
            "Map source (8, 0) is outside the 8x8 tile map.",
            analyze("graphics.map(0, 0, 8, 0)", mapWidth = 8, mapHeight = 8)?.errorMessage,
        )
        assertEquals(
            "Map region (4, 0) 5x1 extends beyond the 8x8 tile map.",
            analyze("graphics.map(0, 0, 4, 0, 5, 1)", mapWidth = 8, mapHeight = 8)?.errorMessage,
        )
        assertEquals(
            "Map width and height must be positive.",
            analyze("graphics.map(0, 0, 0, 0, 0, 1)", mapWidth = 8, mapHeight = 8)?.errorMessage,
        )
        // Sheet has 64 tiles (8x8); tile index 64 is out of bounds at runtime.
        assertEquals(
            "Map cell (0, 0) uses tile 64, but the sprite sheet has 64 tiles.",
            analyze("graphics.map(0, 0)", sheetWidth = 64, sheetHeight = 64) { _, _ -> 64 }?.errorMessage,
        )
    }

    @Test
    fun ignoresCommentsStringsDeclarationsAndWrongReceivers() {
        assertNull(analyze("// graphics.spr(10, 10, 0, 0)"))
        assertNull(analyze("/* graphics.spr(10, 10, 0, 0) */"))
        assertNull(analyze("\"graphics.spr(10, 10, 0, 0)\""))
        assertNull(analyze("fun spr(a: Int, b: Int, c: Int, d: Int) {}"))
        assertNull(analyze("spr(10, 10, 0, 0)"))
        assertNull(analyze("val player = Player()\nplayer.spr(10, 10, 0, 0)"))
        assertNull(analyze("val sheet = SpriteSheet(64, 64, IntArray(64 * 64))\nsheet.spr(10, 10, 0, 0)"))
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

    @Test
    fun cropsRenderedMapPreviewAtScreenPixelBoundary() {
        val sheetWidth = 16
        val sheetHeight = 8
        val pixels = IntArray(sheetWidth * sheetHeight)
        for (y in 0 until 8) {
            for (x in 0 until 8) pixels[y * sheetWidth + x] = 0xFF0000FF.toInt()
            for (x in 8 until 16) pixels[y * sheetWidth + x] = 0x00FF00FF
        }
        val preview = CodePreview(
            kind = CodePreview.Kind.TILEMAP,
            left = 0,
            top = 0,
            width = 2,
            height = 1,
            closeParenIndex = 17,
            tiles = listOf(0, 1),
            columns = 2,
            tileWidth = 10,
            screenWidth = 14,
            screenHeight = 8,
        )

        val bitmap = renderTileMapPreviewImage(preview, sheetWidth, sheetHeight, pixels)
        assertNotNull(bitmap)
        val pixelMap = bitmap.toPixelMap()
        assertEquals(14, pixelMap.width)
        assertEquals(8, pixelMap.height)
        assertEquals(1f, pixelMap[9, 0].red)
        assertEquals(1f, pixelMap[10, 0].green)
        assertEquals(1f, pixelMap[13, 0].green)
    }

    @Test
    fun recordsAndRendersPerCellMapFlips() {
        val sheetWidth = 8
        val sheetHeight = 8
        val pixels = IntArray(sheetWidth * sheetHeight) { index ->
            if (index % sheetWidth < 4) 0xFF0000FF.toInt() else 0x00FF00FF
        }
        val preview = analyze(
            "graphics.map(0, 0)",
            sheetWidth = sheetWidth,
            sheetHeight = sheetHeight,
            tileAt = { _, _ -> 0 },
            flipBitsAt = { _, _ -> TileMap.FLIP_X },
        )

        assertNotNull(preview)
        assertEquals(List(64) { TileMap.FLIP_X }, preview.tileFlips)

        val bitmap = renderTileMapPreviewImage(preview, sheetWidth, sheetHeight, pixels)
        assertNotNull(bitmap)
        val pixelMap = bitmap.toPixelMap()
        // The source tile is red on the left and green on the right; flipping puts green first.
        assertEquals(1f, pixelMap[0, 0].green)
        assertEquals(1f, pixelMap[7, 0].red)
    }
}
