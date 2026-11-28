package ide

import konsole.Colors
import org.junit.Test
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertFailsWith

class PaletteStoreTest {
    @Test
    fun `new palette starts with defaults and adds colors already on the sheet`() {
        val directory = Files.createTempDirectory("konsole-palette-test")
        try {
            val sheetColor = 0x123456FF
            val result = PaletteStore.load(directory.resolve("palette.txt"), listOf(sheetColor))

            assertEquals(Colors.PICO8_PALETTE.size + 1, result.colors.size)
            assertTrue(sheetColor in result.colors)
            assertEquals(1, result.addedSheetColors)
            assertTrue(result.needsSave)
        } finally {
            Files.deleteIfExists(directory)
        }
    }

    @Test
    fun `saved palette reloads without re-adding existing colors`() {
        val directory = Files.createTempDirectory("konsole-palette-test")
        val path = directory.resolve("palette.txt")
        try {
            val expected = listOf(0x123456FF, 0xFEDCBA80.toInt())
            PaletteStore.save(path, expected)

            val result = PaletteStore.load(path, expected)

            assertEquals(expected, result.colors)
            assertEquals(0, result.addedSheetColors)
            assertFalse(result.needsSave)
        } finally {
            Files.deleteIfExists(path)
            Files.deleteIfExists(directory)
        }
    }

    @Test
    fun `rejects invalid palette entries`() {
        val directory = Files.createTempDirectory("konsole-palette-test")
        val path = directory.resolve("palette.txt")
        try {
            Files.writeString(path, "#12345GFF\n")

            assertFailsWith<IllegalArgumentException> {
                PaletteStore.load(path, emptyList())
            }
        } finally {
            Files.deleteIfExists(path)
            Files.deleteIfExists(directory)
        }
    }

    @Test
    fun `accepts colors with zero red channel`() {
        assertEquals(0x000000FF, PaletteStore.parseColor("#000000FF"))
        assertEquals(0x00FF00FF, PaletteStore.parseColor("00FF00"))
    }

    @Test
    fun `rejects fully transparent colors`() {
        assertEquals(null, PaletteStore.parseColor("#12345600"))
    }
}
