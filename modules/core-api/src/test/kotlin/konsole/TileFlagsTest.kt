package konsole

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TileFlagsTest {
    @Test
    fun parsesAndFormatsFlagNamesAndSparseTileAssignments() {
        val data = TileFlagsFormat.parse(
            """
            ; project flags
            version=1
            flags=SOLID, HAZARD
            tiles:
            0=SOLID
            13=SOLID,HAZARD
            4=
            """.trimIndent(),
        )

        assertEquals(listOf("SOLID", "HAZARD"), data.names)
        assertEquals(setOf("SOLID"), data.tiles[0])
        assertEquals(setOf("SOLID", "HAZARD"), data.tiles[13])
        assertFalse(4 in data.tiles)
        assertEquals(data, TileFlagsFormat.parse(TileFlagsFormat.format(data)))
    }

    @Test
    fun loadsFlagsAndAnswersQueries() {
        TileFlags.load(
            """
            flags=SOLID,HAZARD
            tiles:
            0=SOLID
            13=SOLID,HAZARD
            """.trimIndent(),
        )
        try {
            assertTrue(TileFlags.get(0, "SOLID"))
            assertFalse(TileFlags.get(0, "HAZARD"))
            assertTrue(TileFlags.get(13, "HAZARD"))
            assertFalse(TileFlags.get(-1, "SOLID"))
            assertEquals(setOf("SOLID", "HAZARD"), TileFlags.flags(13))
            assertEquals(listOf("SOLID", "HAZARD"), TileFlags.names)
        } finally {
            TileFlags.reset()
        }
    }

    @Test
    fun changesFlagsAtRuntime() {
        TileFlags.load("flags=SOLID,HAZARD\n")
        try {
            TileFlags.set(3, "SOLID", true)
            TileFlags.set(3, "HAZARD", true)
            TileFlags.set(3, "SOLID", false)

            assertFalse(TileFlags.get(3, "SOLID"))
            assertTrue(TileFlags.get(3, "HAZARD"))
            assertEquals(setOf("HAZARD"), TileFlags.flags(3))

            TileFlags.set(3, "HAZARD", false)
            assertTrue(TileFlags.flags(3).isEmpty())
        } finally {
            TileFlags.reset()
        }
    }

    @Test
    fun unknownFlagsFailWithTheAvailableFlagList() {
        TileFlags.load("flags=SOLID,HAZARD\n")
        try {
            val error = assertFailsWith<IllegalArgumentException> {
                TileFlags.get(0, "WATER")
            }
            assertTrue(error.message.orEmpty().contains("Unknown tile flag 'WATER'"))
            assertTrue(error.message.orEmpty().contains("SOLID"))
            assertTrue(error.message.orEmpty().contains("HAZARD"))
        } finally {
            TileFlags.reset()
        }
    }

    @Test
    fun rejectsUndeclaredAndDuplicateNames() {
        assertFailsWith<IllegalArgumentException> {
            TileFlagsFormat.parse("flags=SOLID\n0=WATER\n")
        }
        assertFailsWith<IllegalArgumentException> {
            TileFlagsFormat.parse("flags=SOLID,SOLID\n")
        }
        assertFailsWith<IllegalArgumentException> {
            TileFlagsFormat.parse("flags=not valid\n")
        }
    }
}
