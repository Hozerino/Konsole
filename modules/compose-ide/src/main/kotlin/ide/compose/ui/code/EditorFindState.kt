package ide.compose.ui.code

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/**
 * Owns the find/replace query state and computes the resulting editor selection.
 * The editor remains responsible for applying the selection and text changes.
 */
internal class EditorFindState {
    var visible by mutableStateOf(false)
    var replaceVisible by mutableStateOf(false)
    var query by mutableStateOf(TextFieldValue(""))
    var replacement by mutableStateOf(TextFieldValue(""))
    var matchCase by mutableStateOf(false)
    var focusRequest by mutableStateOf(0)
        private set

    fun matches(text: String): List<EditorMatch> =
        if (visible && query.text.isNotEmpty()) {
            findEditorMatches(text, query.text, matchCase)
        } else {
            emptyList()
        }

    fun currentMatchIndex(text: String, selection: TextRange): Int =
        activeEditorMatch(matches(text), selection.min, selection.max)

    fun open(text: String, selection: TextRange): TextRange? {
        if (!visible) {
            val selectedText = text.substring(selection.min, selection.max)
            query = if (selectedText.isNotEmpty() && !selectedText.contains('\n')) {
                TextFieldValue(selectedText, selection = TextRange(0, selectedText.length))
            } else {
                query.copy(selection = TextRange(0, query.text.length))
            }
            visible = true
        } else {
            query = query.copy(selection = TextRange(0, query.text.length))
        }
        focusRequest++
        if (query.text.isEmpty()) return null
        val matches = findEditorMatches(text, query.text, matchCase)
        val index = activeEditorMatch(matches, selection.min, selection.max)
        return if (index >= 0) matches[index].asSelection() else null
    }

    fun close() {
        visible = false
        replaceVisible = false
        focusRequest++
    }

    fun toggleReplace(editable: Boolean) {
        if (editable) replaceVisible = !replaceVisible
    }

    fun updateQuery(value: TextFieldValue, text: String, selection: TextRange): TextRange? {
        query = value
        if (value.text.isEmpty()) return null
        val matches = findEditorMatches(text, value.text, matchCase)
        val index = activeEditorMatch(matches, selection.min, selection.max).let { if (it >= 0) it else 0 }
        return matches.getOrNull(index)?.asSelection()
    }

    fun toggleMatchCase(text: String, selection: TextRange): TextRange? {
        val nextMatchCase = !matchCase
        matchCase = nextMatchCase
        if (query.text.isEmpty()) return null
        val matches = findEditorMatches(text, query.text, nextMatchCase)
        val index = activeEditorMatch(matches, selection.min, selection.max).let { if (it >= 0) it else 0 }
        return matches.getOrNull(index)?.asSelection()
    }

    fun next(text: String, selection: TextRange): TextRange? {
        val matches = matches(text)
        if (matches.isEmpty()) return null
        val current = activeEditorMatch(matches, selection.min, selection.max)
        val index = if (current in 0 until matches.lastIndex) current + 1 else 0
        return matches[index].asSelection()
    }

    fun previous(text: String, selection: TextRange): TextRange? {
        val matches = matches(text)
        if (matches.isEmpty()) return null
        val current = activeEditorMatch(matches, selection.min, selection.max)
        val index = if (current in 1..matches.lastIndex) current - 1 else matches.lastIndex
        return matches[index].asSelection()
    }

    fun replaceCurrent(text: String, selection: TextRange, editable: Boolean): Pair<String, TextRange>? {
        if (!editable) return null
        val matches = matches(text)
        if (matches.isEmpty()) return null
        val current = activeEditorMatch(matches, selection.min, selection.max)
        val match = matches[current.coerceAtLeast(0)]
        val updated = text.replaceRange(match.start, match.end, replacement.text)
        val caret = match.start + replacement.text.length
        val matchesAfter = findEditorMatches(updated, query.text, matchCase)
        val nextIndex = matchesAfter.indexOfFirst { it.start >= caret }.let { if (it >= 0) it else 0 }
        val nextSelection = if (matchesAfter.isEmpty()) {
            TextRange(caret.coerceIn(0, updated.length))
        } else {
            val next = matchesAfter[nextIndex]
            TextRange(next.start, next.end)
        }
        return updated to nextSelection
    }

    fun replaceAll(text: String, editable: Boolean): Pair<String, TextRange>? {
        if (!editable) return null
        val matches = matches(text)
        if (matches.isEmpty()) return null
        val updated = replaceAllEditorMatches(text, matches, replacement.text)
        val caret = matches.first().start + replacement.text.length
        return updated to TextRange(caret.coerceIn(0, updated.length))
    }

    private fun EditorMatch.asSelection(): TextRange = TextRange(start, end)
}
