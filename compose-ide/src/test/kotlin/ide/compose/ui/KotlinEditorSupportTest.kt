package ide.compose.ui

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KotlinEditorSupportTest {
    @Test
    fun doesNotSuggestIdentifierAlreadyPresentAroundCursor() {
        val source = "input.isPressed"
        val cursor = source.indexOf("isPress") + "isPress".length

        val suggestions = kotlinCompletions("isPress", source, cursor)

        assertFalse("isPressed" in suggestions)
    }

    @Test
    fun suggestsIdentifierWhenCurrentTokenIsOnlyAPrefix() {
        val source = "input.isPress"

        val suggestions = kotlinCompletions("isPress", source, source.length)

        assertTrue("isPressed" in suggestions)
    }

    @Test
    fun onlyAllowsCompletionsWhenCursorHasWhitespaceOrLineEndAfterIt() {
        assertFalse(hasCompletionSpaceAfterCursor("isPressed", 7))
        assertTrue(hasCompletionSpaceAfterCursor("isPress ed", 7))
        assertTrue(hasCompletionSpaceAfterCursor("isPress", 7))
    }
}
