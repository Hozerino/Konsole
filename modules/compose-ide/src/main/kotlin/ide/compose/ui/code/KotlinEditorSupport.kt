package ide.compose.ui.code

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import ide.compose.ui.components.StudioTheme

internal class KotlinSyntaxHighlighting(
    private val searchMatches: List<EditorMatch> = emptyList(),
    private val activeSearchMatch: EditorMatch? = null,
) : VisualTransformation {
    override fun filter(text: androidx.compose.ui.text.AnnotatedString): TransformedText {
        val highlighted = buildAnnotatedString {
            append(text)
            SyntaxToken.findAll(text.text).forEach { match ->
                val color = when {
                    match.value.startsWith("//") || match.value.startsWith("/*") ->
                        StudioTheme.CodeComment
                    match.value.startsWith('"') || match.value.startsWith('\'') ->
                        StudioTheme.CodeString
                    match.value.firstOrNull()?.isDigit() == true -> StudioTheme.CodeNumber
                    match.value in keywords -> StudioTheme.CodeKeyword
                    else -> StudioTheme.CodeType
                }
                addStyle(SpanStyle(color = color), match.range.first, match.range.last + 1)
            }
            searchMatches.forEach { match ->
                addStyle(
                    SpanStyle(
                        background = if (match == activeSearchMatch) {
                            StudioTheme.SearchHighlightActive
                        } else {
                            StudioTheme.SearchHighlight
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

// Completion logic lives in KotlinIntellisense.kt.
