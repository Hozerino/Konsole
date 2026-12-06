package konsole

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class PaletteFormatTest {
    @Test
    fun parsesAliasesAndLegacyBareHexColors() {
        val entries = PaletteFormat.parse(
            """
            // project colors
            #FF0000FF
            BLUE=0000FFFF
            SHADOW=#00000080
            """.trimIndent(),
        )

        assertEquals(
            listOf(
                PaletteEntry("", 0xFF0000FF.toInt()),
                PaletteEntry("BLUE", 0x0000FFFF),
                PaletteEntry("SHADOW", 0x00000080),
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
    fun restoresNamesForLegacyUnnamedPalettes() {
        val restored = PaletteFormat.restoreLegacyAliases(
            listOf(
                PaletteEntry("", 0x000000FF),
                PaletteEntry("", 0xFF004DFF.toInt()),
                PaletteEntry("", 0x123456FF),
                PaletteEntry("", 0x000000FF),
            ),
        )

        assertEquals(
            listOf("BACKGROUND", "RED", "COLOR_1", "BLACK"),
            restored.map { it.alias },
        )
    }

    @Test
    fun keepsAPartiallyNamedPaletteExactlyAsWritten() {
        val entries = listOf(
            PaletteEntry("RED", 0xFF0000FF.toInt()),
            PaletteEntry("", 0x0000FFFF),
        )

        assertEquals(entries, PaletteFormat.restoreLegacyAliases(entries))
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

            assertTrue("BACKGROUND" in Palette)
            assertTrue("BLUE" in Palette)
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
