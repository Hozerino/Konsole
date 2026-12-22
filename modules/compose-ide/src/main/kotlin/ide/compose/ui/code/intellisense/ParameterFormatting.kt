package ide.compose.ui.code.intellisense

internal  fun builtInParameters(name: String): List<ParameterHint>? =
    builtInFunctions[name]
        ?.mapNotNull(::formatParameter)
        ?.takeIf { it.isNotEmpty() }

internal  fun parametersFromSignature(signature: String): List<ParameterHint> {
    val open = signature.indexOf('(')
    if (open < 0) return emptyList()
    val close = matchingParen(signature, open)
    val raw = if (close < 0) signature.substring(open + 1) else signature.substring(open + 1, close)
    return parseParameterList(raw)
}

internal  fun parseParameterList(raw: String): List<ParameterHint> =
    splitTopLevelCommas(raw).mapNotNull(::formatParameter)

internal  fun formatParameter(raw: String): ParameterHint? {
    var parameter = stripAnnotations(raw).trim()
    if (parameter.isEmpty()) return null
    parameter = parameter.replace(parameterModifiers, "")
    if (parameter.isEmpty()) return null

    val colon = topLevelIndexOf(parameter, ':')
    if (colon < 0) {
        return ParameterHint(name = parameter, type = "", label = parameter)
    }
    val name = parameter.substring(0, colon).trim()
    val remainder = parameter.substring(colon + 1).trim()
    val equals = topLevelIndexOf(remainder, '=')
    val type = (if (equals < 0) remainder else remainder.substring(0, equals)).trim()
    val rawDefault = if (equals < 0) null else remainder.substring(equals + 1).trim()
    val default = rawDefault?.takeIf { it.isNotEmpty() }
    val label = if (rawDefault != null && default == null) {
        parameter.substring(0, parameter.lastIndexOf('=')).trimEnd()
    } else {
        parameter
    }
    return ParameterHint(
        name = name,
        type = type,
        label = label,
        defaultValue = default,
    )
}

internal  fun stripAnnotations(text: String): String {
    var value = text.trimStart()
    while (value.startsWith('@')) {
        var index = 1
        while (index < value.length &&
            (value[index].isLetterOrDigit() || value[index] == '_' ||
                value[index] == '.' || value[index] == ':')
        ) {
            index++
        }
        if (index < value.length && value[index] == '(') {
            val close = matchingParen(value, index)
            index = if (close < 0) value.length else close + 1
        }
        value = value.substring(index).trimStart()
    }
    return value
}

internal  fun splitTopLevelCommas(text: String): List<String> {
    val parts = mutableListOf<String>()
    var start = 0
    var parentheses = 0
    var brackets = 0
    var braces = 0
    var angles = 0
    var index = 0
    while (index < text.length) {
        when (text[index]) {
            '(' -> parentheses++
            ')' -> if (parentheses > 0) parentheses--
            '[' -> brackets++
            ']' -> if (brackets > 0) brackets--
            '{' -> braces++
            '}' -> if (braces > 0) braces--
            '<' -> angles++
            '>' -> if (angles > 0) angles--
            ',' -> if (parentheses == 0 && brackets == 0 && braces == 0 && angles == 0) {
                parts += text.substring(start, index)
                start = index + 1
            }
        }
        index++
    }
    parts += text.substring(start)
    return parts.filter { it.isNotBlank() }
}

internal  fun topLevelIndexOf(text: String, target: Char): Int {
    var parentheses = 0
    var brackets = 0
    var braces = 0
    var angles = 0
    for (index in text.indices) {
        val char = text[index]
        if (char == target && parentheses == 0 && brackets == 0 && braces == 0 && angles == 0) {
            return index
        }
        when (char) {
            '(' -> parentheses++
            ')' -> if (parentheses > 0) parentheses--
            '[' -> brackets++
            ']' -> if (brackets > 0) brackets--
            '{' -> braces++
            '}' -> if (braces > 0) braces--
            '<' -> angles++
            '>' -> if (angles > 0) angles--
        }
    }
    return -1
}

internal  fun matchingParen(text: String, openIndex: Int): Int {
    var depth = 0
    var index = openIndex
    while (index < text.length) {
        when (text[index]) {
            '(' -> depth++
            ')' -> {
                depth--
                if (depth == 0) return index
            }
        }
        index++
    }
    return -1
}

internal  fun skipWhitespace(text: String, start: Int): Int {
    var index = start
    while (index < text.length && text[index].isWhitespace()) index++
    return index
}

internal  fun skipTypeParameters(text: String, start: Int): Int {
    if (start >= text.length || text[start] != '<') return start
    var depth = 0
    var index = start
    while (index < text.length) {
        when (text[index]) {
            '<' -> depth++
            '>' -> {
                depth--
                if (depth == 0) return index + 1
            }
        }
        index++
    }
    return start
}

internal  fun isNameChar(char: Char): Boolean = char.isLetterOrDigit() || char == '_'

internal  val ClassDeclaration = Regex("""\bclass\s+([A-Za-z_]\w*)""")

/**
 * Common stdlib calls that have no documented engine entry. Kept short on
 * purpose: the tooltip is most useful for the console API and project code.
 */
internal  val builtInFunctions: Map<String, List<String>> = mapOf(
    "println" to listOf("message: Any?"),
    "print" to listOf("message: Any?"),
    "listOf" to listOf("vararg elements: T"),
    "mutableListOf" to listOf("vararg elements: T"),
    "setOf" to listOf("vararg elements: T"),
    "mutableSetOf" to listOf("vararg elements: T"),
    "arrayOf" to listOf("vararg elements: T"),
    "mapOf" to listOf("vararg pairs: Pair<K, V>"),
    "mutableMapOf" to listOf("vararg pairs: Pair<K, V>"),
    "require" to listOf("value: Boolean", "lazyMessage: () -> Any"),
    "requireNotNull" to listOf("value: T?", "lazyMessage: () -> Any"),
    "check" to listOf("value: Boolean", "lazyMessage: () -> Any"),
    "checkNotNull" to listOf("value: T?", "lazyMessage: () -> Any"),
    "error" to listOf("message: Any"),
)
