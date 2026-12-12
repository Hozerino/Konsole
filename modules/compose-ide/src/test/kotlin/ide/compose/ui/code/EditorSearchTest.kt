package ide.compose.ui.code

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EditorSearchTest {
    @Test
    fun findsEveryNonOverlappingOccurrence() {
        val matches = findEditorMatches("aaaa", "aa", matchCase = false)

        assertEquals(listOf(EditorMatch(0, 2), EditorMatch(2, 4)), matches)
    }

    @Test
    fun respectsTheMatchCaseToggle() {
        val insensitive = findEditorMatches("Player player PLAYER", "player", matchCase = false)
        val sensitive = findEditorMatches("Player player PLAYER", "player", matchCase = true)

        assertEquals(3, insensitive.size)
        assertEquals(listOf(EditorMatch(7, 13)), sensitive)
    }

    @Test
    fun emptyQueriesDoNotMatch() {
        assertTrue(findEditorMatches("anything", "", matchCase = false).isEmpty())
    }

    @Test
    fun resolvesTheMatchThatContainsTheSelection() {
        val matches = findEditorMatches("one two one", "one", matchCase = false)

        assertEquals(1, activeEditorMatch(matches, selectionStart = 10, selectionEnd = 13))
        assertEquals(1, activeEditorMatch(matches, selectionStart = 9, selectionEnd = 9))
    }

    @Test
    fun replacesAllMatchesWithoutTouchingOtherText() {
        val text = "red green RED"
        val matches = findEditorMatches(text, "red", matchCase = false)

        assertEquals("blue green blue", replaceAllEditorMatches(text, matches, "blue"))
    }

    @Test
    fun supportsDeletingEveryMatch() {
        val text = "a-b-a-c-a"
        val matches = findEditorMatches(text, "a", matchCase = true)

        assertEquals("-b--c-", replaceAllEditorMatches(text, matches, ""))
    }
}
