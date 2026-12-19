package ide.compose.ui.code

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import ide.compose.ui.components.StudioColors

internal class KotlinSyntaxHighlighting(
    private val searchMatches: List<EditorMatch> = emptyList(),
    private val activeSearchMatch: EditorMatch? = null,
    private val colors: StudioColors,
) : VisualTransformation {
    override fun filter(text: androidx.compose.ui.text.AnnotatedString): TransformedText {
        val highlighted = buildAnnotatedString {
            append(text)
            SyntaxToken.findAll(text.text).forEach { match ->
                val color = when {
                    match.value.startsWith("//") || match.value.startsWith("/*") ->
                        colors.CodeComment
                    match.value.startsWith('"') || match.value.startsWith('\'') ->
                        colors.CodeString
                    match.value.firstOrNull()?.isDigit() == true -> colors.CodeNumber
                    match.value in keywords -> colors.CodeKeyword
                    else -> colors.CodeType
                }
                addStyle(SpanStyle(color = color), match.range.first, match.range.last + 1)
            }
            searchMatches.forEach { match ->
                addStyle(
                    SpanStyle(
                        background = if (match == activeSearchMatch) {
                            colors.SearchHighlightActive
                        } else {
                            colors.SearchHighlight
                        },
                    ),
                    match.start,
                    match.end,
                )
            }
        }
        return TransformedText(highlighted, OffsetMapping.Identity)
    }

    private companion object {
        val SyntaxToken = Regex(
            """//[^\n]*|/\*[\s\S]*?\*/|"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|\b(?:package|import|class|object|interface|enum|fun|val|var|override|private|public|protected|internal|if|else|when|for|while|do|return|break|continue|this|super|null|true|false|is|as|in|suspend|data|sealed|abstract|open|companion|init|constructor|try|catch|finally|throw|typealias|where)\b|\b(?:Game|Graphics|Input|Button|Colors|Framebuffer|SpriteSheet|Int|Long|Float|Double|Boolean|String|Unit|List|MutableList|Map|Set)\b|\b\d+(?:\.\d+)?\b""",
        )
        val keywords = setOf(
            "package", "import", "class", "object", "interface", "enum", "fun", "val", "var",
            "override", "private", "public", "protected", "internal", "if", "else", "when",
            "for", "while", "do", "return", "break", "continue", "this", "super", "null",
            "true", "false", "is", "as", "in", "suspend", "data", "sealed", "abstract",
            "open", "companion", "init", "constructor", "try", "catch", "finally", "throw",
            "typealias", "where",
        )
    }
}

/** The updated text and caret position after inserting an editor line break. */
internal data class EditorNewlineEdit(val text: String, val cursor: Int)

/**
 * Breaks the current editor line while preserving its leading indentation.
 * If the text before the caret ends with an opening brace, one extra
 * four-space indent is added for the new block.
 */
internal fun insertEditorNewline(
    source: String,
    selectionStart: Int,
    selectionEnd: Int,
): EditorNewlineEdit {
    val start = minOf(selectionStart, selectionEnd).coerceIn(0, source.length)
    val end = maxOf(selectionStart, selectionEnd).coerceIn(start, source.length)
    val lineBreak = if (start == 0) -1 else source.lastIndexOf('\n', start - 1)
    val lineStart = if (lineBreak < 0) 0 else lineBreak + 1
    val beforeCaret = source.substring(lineStart, start)
    val leadingIndent = beforeCaret.takeWhile { it == ' ' || it == '\t' }
    val extraIndent = if (beforeCaret.trimEnd().endsWith("{")) "    " else ""
    val insertion = "\n" + leadingIndent + extraIndent
    return EditorNewlineEdit(
        text = source.replaceRange(start, end, insertion),
        cursor = start + insertion.length,
    )
}

// Completion logic lives in KotlinIntellisense.kt.
