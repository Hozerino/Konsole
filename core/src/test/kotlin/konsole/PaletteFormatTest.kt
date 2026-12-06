package konsole

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PaletteFormatTest {
    @Test
    fun parsesAliasesAndSkipsComments() {
        val entries = PaletteFormat.parse(
            """
            // project colors
            ; another comment
            BACKGROUND=000000FF
            PLAYER=FF8040FF
            =00FF00FF
            """.trimIndent(),
        )

        assertEquals(
            listOf(
                PaletteEntry("BACKGROUND", 0x000000FF),
                PaletteEntry("PLAYER", 0xFF8040FF.toInt()),
                PaletteEntry("", 0x00FF00FF),
            ),
            entries,
        )
        assertEquals(entries, PaletteFormat.parse(PaletteFormat.format(entries)))
    }

    @Test
    fun keepsDuplicateHexValuesForDifferentAliases() {
        val entries = listOf(
            PaletteEntry("BACKGROUND", 0x000000FF),
            PaletteEntry("BLACK", 0x000000FF),
        )

        assertEquals(2, PaletteFormat.parse(PaletteFormat.format(entries)).size)
    }

    @Test
    fun rejectsEntriesWithoutAliasSeparator() {
        val error = assertFailsWith<IllegalArgumentException> {
            PaletteFormat.parse("000000FF")
        }

        assertTrue(error.message.orEmpty().contains("expected ALIAS=RRGGBBAA"))
    }

    @Test
    fun rejectsNonCanonicalColorText() {
        assertFailsWith<IllegalArgumentException> { PaletteFormat.parse("RED=#FF0000") }
        assertFailsWith<IllegalArgumentException> { PaletteFormat.parse("RED=FF0000") }
        assertFailsWith<IllegalArgumentException> { PaletteFormat.parse("RED=0xFF0000FF") }
    }

    @Test
    fun resolvesAliasesFromLoadedPaletteText() {
        Palette.load(
            """
            BACKGROUND=000000FF
            PLAYER=FF8040FF
            UNNAMED=00FF00FF
            """.trimIndent(),
        )
        try {
            assertEquals(0x000000FF, Palette.resolve("BACKGROUND"))
            assertEquals(0xFF8040FF.toInt(), Palette.resolve("PLAYER"))
            assertTrue("PLAYER" in Palette)
            assertEquals(setOf("BACKGROUND", "PLAYER", "UNNAMED"), Palette.aliases)
        } finally {
            Palette.reset()
        }
    }

    @Test
    fun loadsTheBundledPaletteFileFromTheClasspath() {
        try {
            Palette.loadFromClasspath("/game/palette.txt")

            assertEquals(
                setOf("BACKGROUND", "PLAYER", "SKIN", "BROWN", "GREEN", "WHITE"),
                Palette.aliases,
            )
        } finally {
            Palette.reset()
        }
    }

    @Test
    fun rejectsUnknownAliasesAndDuplicateAliasNames() {
        Palette.load(listOf(PaletteEntry("RED", 0xFF0000FF.toInt())))
        try {
            val error = assertFailsWith<IllegalArgumentException> {
                Palette.resolve("BLUE")
            }
            assertTrue(error.message.orEmpty().contains("Unknown palette color 'BLUE'"))
        } finally {
            Palette.reset()
        }

        assertFailsWith<IllegalArgumentException> {
            Palette.load(
                listOf(
                    PaletteEntry("RED", 0xFF0000FF.toInt()),
                    PaletteEntry("RED", 0x00FF00FF),
                ),
            )
        }
    }
}
