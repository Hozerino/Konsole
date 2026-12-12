package ide.compose.ui.code

/** One non-overlapping occurrence of the find query in the editor text. */
internal data class EditorMatch(val start: Int, val end: Int)

/**
 * Finds non-overlapping matches of [query] in [text].
 *
 * Empty queries never match. Matching walks forward by the query length so
 * replacing a result cannot make the same characters match twice.
 */
internal fun findEditorMatches(
    text: String,
    query: String,
    matchCase: Boolean,
): List<EditorMatch> {
    if (query.isEmpty()) return emptyList()
    val matches = mutableListOf<EditorMatch>()
    var searchFrom = 0
    while (searchFrom <= text.length - query.length) {
        val start = text.indexOf(query, searchFrom, ignoreCase = !matchCase)
        if (start < 0) break
        matches += EditorMatch(start, start + query.length)
        searchFrom = start + query.length
    }
    return matches
}

/**
 * Returns the match that owns the current selection, or the first match that
 * starts at or after it. Returns -1 when the selection is after every match.
 */
internal fun activeEditorMatch(
    matches: List<EditorMatch>,
    selectionStart: Int,
    selectionEnd: Int,
): Int {
    if (matches.isEmpty()) return -1
    val exact = matches.indexOfFirst { it.start == selectionStart && it.end == selectionEnd }
    if (exact >= 0) return exact
    val containing = matches.indexOfFirst { selectionStart >= it.start && selectionStart < it.end }
    if (containing >= 0) return containing
    return matches.indexOfFirst { it.start >= selectionStart }
}

/** Applies all [matches] to [text] in one pass, preserving text between them. */
internal fun replaceAllEditorMatches(
    text: String,
    matches: List<EditorMatch>,
    replacement: String,
): String {
    if (matches.isEmpty()) return text
    return buildString(text.length) {
        var cursor = 0
        for (match in matches) {
            append(text, cursor, match.start)
            append(replacement)
            cursor = match.end
        }
        append(text, cursor, text.length)
    }
}
