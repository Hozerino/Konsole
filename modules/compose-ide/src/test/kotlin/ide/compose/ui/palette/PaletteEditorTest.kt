package ide.compose.ui.palette

import androidx.compose.ui.graphics.Color
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PaletteEditorTest {
    @Test
    fun composeColorConversionRoundTripsRgbaAndAlpha() {
        val samples = listOf(
            0x5C94FCFF,
            0xD82800FF.toInt(),
            0x12345680,
            0x00000001,
            0xFFFFFFFF.toInt(),
        )
        samples.forEach { value ->
            assertEquals(value, composeColorToRgba(rgbaToComposeColor(value)))
        }
        assertEquals(Color(0xFF112233), rgbaToComposeColor(0x112233FF))
        assertEquals(0x11223380, composeColorToRgba(Color(0x80112233)))
    }

    @Test
    fun blankNamesAreRequiredForStarterPalettes() {
        assertEquals(
            "Enter a name for this color.",
            paletteAliasIssue("   ", emptySet(), allowEmpty = false),
        )
    }

    @Test
    fun blankNamesAreAllowedForSheetColorsThatAreNotNamedYet() {
        assertNull(paletteAliasIssue("", emptySet(), allowEmpty = true))
    }

    @Test
    fun invalidSyntaxAndDuplicateNamesAreRejected() {
        assertNotNull(paletteAliasIssue("9LIVES", emptySet(), allowEmpty = true))
        assertNotNull(paletteAliasIssue("class", emptySet(), allowEmpty = true))
        assertEquals(
            "Another color already uses the name 'RED'.",
            paletteAliasIssue(" RED ", setOf("RED"), allowEmpty = true),
        )
    }

    @Test
    fun validUniqueNamesAreAccepted() {
        assertNull(paletteAliasIssue("PLAYER_2", setOf("PLAYER", "BACKGROUND"), allowEmpty = false))
    }
}
