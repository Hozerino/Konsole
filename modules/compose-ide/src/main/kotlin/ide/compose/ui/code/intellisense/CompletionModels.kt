package ide.compose.ui.code.intellisense


internal enum class CompletionKind {
    KEYWORD,
    TYPE,
    FUNCTION,
    PROPERTY,
    VARIABLE,
    PARAMETER,
    CONSTANT,
    ENUM_ENTRY,
    LOCAL,
}

internal enum class CompletionOrigin {
    FILE,
    API,
}

internal data class KotlinCompletion(
    val label: String,
    val signature: String = "",
    val description: String = "",
    val example: String = "",
    val kind: CompletionKind = CompletionKind.VARIABLE,
    val origin: CompletionOrigin = CompletionOrigin.FILE,
    val priority: Int = 0,
)

internal data class CompletionInsertion(
    val text: String,
    val cursor: Int,
)

internal data class CompletionContext(
    val prefix: String,
    val tokenStart: Int,
    val afterDot: Boolean,
    val receiverExpression: String?,
    val insideString: Boolean = false,
)


internal  fun isIdentifierPart(char: Char): Boolean = char.isLetterOrDigit() || char == '_'
