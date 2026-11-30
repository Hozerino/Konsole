package ide.compose.ui

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

internal class KotlinSyntaxHighlighting : VisualTransformation {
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

internal fun kotlinCompletions(
    prefix: String,
    source: String,
    cursor: Int,
): List<String> {
    if (prefix.isBlank()) return emptyList()
    val identifiers = Regex("""[A-Za-z_][A-Za-z0-9_]*""")
        .findAll(source)
        .toList()
    val currentMatch = identifiers.firstOrNull {
        cursor >= it.range.first && cursor <= it.range.last + 1
    }
    val currentIdentifier = currentMatch?.value
    val sourceIdentifiers = identifiers
        .filterNot { it == currentMatch }
        .map { it.value }
    return (completionCandidates + sourceIdentifiers).asSequence()
        .filter { it.startsWith(prefix) && it != prefix && it != currentIdentifier }
        .distinct()
        .take(6)
        .toList()
}

internal fun hasCompletionSpaceAfterCursor(source: String, cursor: Int): Boolean =
    cursor in 0..source.length &&
        (cursor == source.length || source[cursor].isWhitespace())

private val completionCandidates = listOf(
    "abstract", "as", "break", "Button", "catch", "class", "Colors", "companion",
    "continue", "data", "do", "draw", "else", "enum", "false", "finally", "for",
    "fun", "Game", "Graphics", "if", "import", "initialize", "Input", "interface",
    "internal", "is", "List", "null", "object", "open", "override", "package",
    "private", "protected", "public", "return", "sealed", "spr", "sprTile", "String",
    "isPressed",
    "super", "suspend", "this", "throw", "true", "try", "Unit", "update", "val",
    "var", "when", "while",
    "cls", "dot", "line", "circle", "rect", "fillRect", "framebuffer",
    "TRANSPARENT", "BLACK", "WHITE", "RED", "GREEN", "BLUE", "YELLOW", "CYAN", "MAGENTA", "ORANGE", "GRAY", "DARK_GRAY", "LIGHT_GRAY", "PICO8_PALETTE", "rgb", "rgba",
    "UP", "DOWN", "LEFT", "RIGHT", "A", "B",
    "clear", "setPixel", "getPixel", "width", "height",
)
