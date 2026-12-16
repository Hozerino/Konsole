package konsole

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TileMapTest {
    @Test
    fun parsesAndFormatsRowsWithEmptyCells() {
        val map = TileMap(
            width = 3,
            height = 2,
            tiles = intArrayOf(-1, 0, 1, 2, -1, 3),
        )

        val parsed = TileMapFormat.parse(TileMapFormat.format(map))

        assertEquals(3, parsed.width)
        assertEquals(2, parsed.height)
        assertEquals(listOf(-1, 0, 1, 2, -1, 3), parsed.tiles().toList())
        assertEquals(0, parsed[1, 0])
        assertEquals(3, parsed[2, 1])
        assertEquals(2, parsed[0, 1])
        assertEquals(-1, parsed[-1, 0])
    }

    @Test
    fun ignoresCommentsAndReadsCustomTileSizes() {
        val parsed = TileMapFormat.parse(
            """
            // generated map
            version=1
            width=2
            height=1
            tile.width=16
            tile.height=12
            tiles:
            4, -1
            """.trimIndent(),
        )

        assertEquals(16, parsed.tileWidth)
        assertEquals(12, parsed.tileHeight)
        assertEquals(4, parsed[0, 0])
        assertEquals(-1, parsed[1, 0])
    }

    @Test
    fun updatesCellsAndClipsOutOfBoundsWrites() {
        val map = TileMap(2, 2, IntArray(4) { -1 })

        map[1, 1] = 7
        map[-1, 0] = 8
        map[2, 2] = 9

        assertEquals(7, map[1, 1])
        assertEquals(-1, map[0, 0])
    }

    @Test
    fun rejectsInvalidCellsAndCellCounts() {
        assertFailsWith<IllegalArgumentException> {
            TileMap(2, 2, intArrayOf(0, 1, 2))
        }
        assertFailsWith<IllegalArgumentException> {
            TileMap(2, 2, intArrayOf(0, -2, 2, 3))
        }
        assertFailsWith<IllegalArgumentException> {
            TileMapFormat.parse("width=2\nheight=2\ntiles:\n0,1,2\n")
        }
        assertFailsWith<IllegalArgumentException> {
            TileMapFormat.parse("version=1\ntiles:\n0,1\n")
        }
    }

    @Test
    fun fillsEveryCell() {
        val map = TileMap(2, 2, IntArray(4) { -1 })

        map.fill(5)

        assertTrue(map.tiles().all { it == 5 })
    }

    @Test
    fun formatRoundTripKeepsPerCellFlips() {
        val map = TileMap(3, 1, intArrayOf(0, 1, 2))
        map.setFlipped(0, 0, 0, flipX = true, flipY = false)
        map.setFlipped(1, 0, 1, flipX = false, flipY = true)
        map.setFlipped(2, 0, 2, flipX = true, flipY = true)

        val text = TileMapFormat.format(map)
        assertTrue(text.contains("version=2"))
        assertTrue(text.contains("0x,1y,2xy"))

        val parsed = TileMapFormat.parse(text)
        assertEquals(listOf(0, 1, 2), parsed.tiles().toList())
        assertTrue(parsed.flipXAt(0, 0))
        assertTrue(parsed.flipYAt(1, 0))
        assertTrue(parsed.flipXAt(2, 0))
        assertTrue(parsed.flipYAt(2, 0))
    }

    @Test
    fun plainMapsStayVersionOneAndRejectEmptyCellFlips() {
        val map = TileMap(2, 1, intArrayOf(-1, 3))
        val text = TileMapFormat.format(map)
        assertTrue(text.contains("version=1"))
        assertFalse(text.contains("3x"))

        assertFailsWith<IllegalArgumentException> {
            TileMapFormat.parse("version=2\nwidth=1\nheight=1\ntiles:\n-1x\n")
        }
    }

    @Test
    fun resizingPreservesFlipsAndClearsRemovedCells() {
        val map = TileMap(2, 1, intArrayOf(0, 1))
        map.setFlipped(0, 0, 0, flipX = true, flipY = false)
        map.setFlipped(1, 0, 1, flipX = false, flipY = true)

        val resized = map.resized(1, 2)
        assertTrue(resized.flipXAt(0, 0))
        assertEquals(-1, resized[1, 0])
        assertEquals(-1, resized[0, 1])

        val grown = map.resized(3, 1)
        assertTrue(grown.flipYAt(1, 0))
        assertEquals(-1, grown[2, 0])
    }
}
