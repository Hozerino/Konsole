package ide.compose.ui.components

import ide.compose.ui.tilemap.flagColor
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class StudioThemeTest {
    @Test
    fun bundledFontsAndLicensesShipOnTheClasspath() {
        listOf(
            "ide/fonts/PixelifySans.ttf",
            "ide/fonts/VT323-Regular.ttf",
            "ide/fonts/OFL-PixelifySans.txt",
            "ide/fonts/OFL-VT323.txt",
        ).forEach { resource ->
            val stream = javaClass.classLoader.getResourceAsStream(resource)
            assertNotNull(stream, "Missing bundled resource $resource")
            assertTrue(stream.use { it.readBytes().isNotEmpty() }, "Empty bundled resource $resource")
        }
    }

    @Test
    fun k98ThemeDefinesReadableSelectionAndChromeContrast() {
        val colors = K98Theme.colors
        assertEquals(colors.Text, colors.TextBright)
        assertNotEquals(colors.Selection, colors.Text)
        assertEquals(colors.OnSelection, colors.TitleBarText)
        assertTrue(colors.FlagColors.isNotEmpty())
    }

    @Test
    fun flagMarkersUseTheThemePaletteDeterministically() {
        val palette = K98Theme.colors.FlagColors
        val first = flagColor("solid", palette)
        val second = flagColor("solid", palette)
        assertEquals(first, second)
        assertTrue(first in palette)
        // The compatibility helper matches the production theme by default.
        assertEquals(first, flagColor("solid"))
    }
}
