package ide.compose.ui.code.preview

import ide.compose.ui.code.intellisense.*

/** A statically verifiable sprite or map region at the caret. */

internal fun parseIntLiteral(source: String): Int? {
    val trimmed = source.trim()
    if (trimmed.isEmpty()) return null
    val negative = trimmed.startsWith('-')
    val positive = trimmed.startsWith('+')
    val unsigned = if (negative || positive) trimmed.drop(1).trimStart() else trimmed
    if (unsigned.isEmpty() || unsigned.startsWith('_') || unsigned.endsWith('_')) return null
    val cleaned = unsigned.replace("_", "")
    val radix = when {
        cleaned.startsWith("0x", ignoreCase = true) -> 16
        cleaned.startsWith("0b", ignoreCase = true) -> 2
        else -> 10
    }
    val body = if (radix == 10) cleaned else cleaned.drop(2)
    if (body.isEmpty()) return null
    val parsed = body.toLongOrNull(radix) ?: return null
    val signed = if (negative) -parsed else parsed
    return signed.takeIf { it in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong() }?.toInt()
}

internal fun isPlausibleIntExpression(raw: String): Boolean {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return false
    if (trimmed.startsWith('"') || trimmed.startsWith('\'') ||
        trimmed.endsWith('"') || trimmed.endsWith('\'')
    ) return false
    if (trimmed in setOf("true", "false", "null")) return false
    if (FloatOrLongLiteral.matches(trimmed)) return false
    return hasBalancedExpressionStructure(trimmed)
}

internal fun isPlausibleObjectExpression(raw: String): Boolean {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return false
    if (trimmed.startsWith('"') || trimmed.startsWith('\'') ||
        trimmed in setOf("true", "false", "null")
    ) return false
    if (parseIntLiteral(trimmed) != null || FloatOrLongLiteral.matches(trimmed)) return false
    return hasBalancedExpressionStructure(trimmed)
}

internal fun hasBalancedExpressionStructure(raw: String): Boolean {
    val sanitized = sanitizeKotlin(raw).trim()
    if (sanitized.isEmpty()) return false
    if (sanitized.first() in LeadingInvalidChars || sanitized.last() in TrailingInvalidChars) return false
    var paren = 0
    var bracket = 0
    var brace = 0
    for (char in sanitized) {
        when (char) {
            '(' -> paren++
            ')' -> if (--paren < 0) return false
            '[' -> bracket++
            ']' -> if (--bracket < 0) return false
            '{' -> brace++
            '}' -> if (--brace < 0) return false
        }
    }
    if (paren != 0 || bracket != 0 || brace != 0) return false
    return !AdjacentTokensWithoutOperator.containsMatchIn(sanitized)
}

internal fun isPreviewNameChar(char: Char): Boolean = char.isLetterOrDigit() || char == '_'

internal val IdentifierRegex = Regex("""[A-Za-z_][A-Za-z0-9_]*""")
internal val DeclarationPrefix = Regex("""\b(?:fun|class|interface|object|typealias)\s*$""")
internal val FloatOrLongLiteral = Regex("""^[+-]?(?:\d[\d_]*\.\d[\d_]*|\.\d[\d_]*|\d[\d_]*[fFdDlL])(?:[eE][+-]?\d+)?[fFdDlL]?$""")
internal val AdjacentTokensWithoutOperator = Regex(
    """[A-Za-z0-9_)\]]\s+(?!(?:in|as|is|shl|shr|ushr|and|or|xor|to|until|step|downTo)\b)[A-Za-z0-9_(]""",
)
internal val LeadingInvalidChars = setOf('*', '/', '%', '=', ',', '.', '&', '|', '^', '<', '>', '?', ':')
internal val TrailingInvalidChars = setOf('+', '-', '*', '/', '%', '=', ',', '.', '&', '|', '^', '<', '>', '!', '?', ':')
