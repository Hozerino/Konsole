package ide.compose.ui.palette

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class PaletteEditorTest {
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
