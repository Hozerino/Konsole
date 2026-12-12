package ide.compose.ui.code

import ide.compose.domain.ApiDocumentation
import ide.compose.domain.ApiMemberKind

internal const val PARAMETER_INFO_DELAY_MS = 500L

/** One parameter in a call signature, formatted for the editor tooltip. */
internal data class ParameterHint(
    val name: String,
    val type: String,
    val label: String,
    val defaultValue: String? = null,
)

/**
 * The call the caret currently sits inside. [activeIndex] is the zero-based
 * argument slot at the caret, matching how IntelliJ highlights parameter info.
 */
internal data class ParameterInfo(
    val callableName: String,
    val parameters: List<ParameterHint>,
    val activeIndex: Int,
    val description: String = "",
)

/**
 * Finds the call whose parentheses contain [cursor] and resolves its parameter
 * list from the current file, then the documented API, then a small set of
 * common Kotlin stdlib functions.
 */
internal fun analyzeParameterInfo(source: String, cursor: Int): ParameterInfo? {
    if (cursor !in 0..source.length) return null
    val text = sanitizeKotlin(source)
    val openIndex = findEnclosingCallOpen(text, cursor) ?: return null
    val callable = callableBefore(text, openIndex) ?: return null
    if (callable.name in nonCallableKeywords) return null

    val activeIndex = activeArgumentIndex(text, openIndex, cursor)
    val resolved = resolveParameters(text, callable, activeIndex) ?: return null
    return ParameterInfo(
        callableName = callable.name,
        parameters = resolved.parameters,
        activeIndex = activeIndex.coerceIn(0, resolved.parameters.lastIndex),
        description = resolved.description,
    )
}

private data class CallableRef(
    val name: String,
    val receiver: String?,
)

private data class ResolvedParameters(
    val parameters: List<ParameterHint>,
    val description: String = "",
)

/** Words that look like calls but introduce control flow rather than arguments. */
private val nonCallableKeywords = setOf(
    "if", "for", "while", "when", "catch", "switch", "return", "throw",
)

private val constructorModifiers = setOf(
    "public", "private", "protected", "internal", "constructor", "actual", "expect",
)

private val parameterModifiers = Regex(
    """^(?:(?:private|public|internal|protected|override|final|open|vararg|crossinline|noinline|val|var)\s+)+""",
)

/**
 * Walks backwards from the caret to the innermost unmatched opening bracket.
 * Only a `(` qualifies; being inside `[` or `{` is not a parameter list.
 */
private fun findEnclosingCallOpen(text: String, cursor: Int): Int? {
    var depth = 0
    var index = cursor - 1
    while (index >= 0) {
        when (text[index]) {
            ')', ']', '}' -> depth++
            '(', '[', '{' -> {
                if (depth == 0) return if (text[index] == '(') index else null
                depth--
            }
        }
        index--
    }
    return null
}

/**
 * Reads the callable name in front of [openIndex], including a receiver such
 * as `graphics` in `graphics.cls(...)`. Returns null for declarations like
 * `fun draw(...)` or `class Player(...)`.
 */
private fun callableBefore(text: String, openIndex: Int): CallableRef? {
    var index = openIndex - 1
    while (index >= 0 && text[index].isWhitespace()) index--
    if (index >= 0 && text[index] == '>') {
        index = skipTypeArgumentsBackward(text, index)
        while (index >= 0 && text[index].isWhitespace()) index--
    }
    val nameEnd = index + 1
    while (index >= 0 && isNameChar(text[index])) index--
    val nameStart = index + 1
    if (nameStart >= nameEnd) return null
    val name = text.substring(nameStart, nameEnd)

    var before = index
    while (before >= 0 && text[before].isWhitespace()) before--
    val beforeWordEnd = before + 1
    while (before >= 0 && isNameChar(text[before])) before--
    val beforeWord = text.substring(before + 1, beforeWordEnd)
    if (beforeWord in declarationKeywords || name in declarationKeywords) return null

    var receiver: String? = null
    var dotIndex = nameStart - 1
    while (dotIndex >= 0 && text[dotIndex].isWhitespace()) dotIndex--
    if (dotIndex >= 0 && text[dotIndex] == '.') {
        var receiverIndex = dotIndex - 1
        if (receiverIndex >= 0 && text[receiverIndex] == '?') receiverIndex--
        while (receiverIndex >= 0 && text[receiverIndex].isWhitespace()) receiverIndex--
        val receiverEnd = receiverIndex + 1
        while (receiverIndex >= 0 && isNameChar(text[receiverIndex])) receiverIndex--
        receiver = text.substring(receiverIndex + 1, receiverEnd)
            .takeIf { it.isNotBlank() && it != "this" && it != "super" }
    }
    return CallableRef(name = name, receiver = receiver)
}

private val declarationKeywords = setOf(
    "fun", "class", "interface", "object", "constructor", "typealias",
)

/** Returns the index of the `<` that opens the type arguments ending at [close]. */
private fun skipTypeArgumentsBackward(text: String, close: Int): Int {
    var depth = 0
    var index = close
    while (index >= 0) {
        when (text[index]) {
            '>' -> depth++
            '<' -> {
                depth--
                if (depth == 0) return index
            }
        }
        index--
    }
    return close
}

/** Number of top-level commas between the opening parenthesis and the caret. */
private fun activeArgumentIndex(text: String, openIndex: Int, cursor: Int): Int {
    var parentheses = 0
    var brackets = 0
    var braces = 0
    var commas = 0
    var index = openIndex + 1
    while (index < cursor && index < text.length) {
        when (text[index]) {
            '(' -> parentheses++
            ')' -> if (parentheses > 0) parentheses--
            '[' -> brackets++
            ']' -> if (brackets > 0) brackets--
            '{' -> braces++
            '}' -> if (braces > 0) braces--
            ',' -> if (parentheses == 0 && brackets == 0 && braces == 0) {
                commas++
            }
        }
        index++
    }
    return commas
}

private fun resolveParameters(
    text: String,
    callable: CallableRef,
    activeIndex: Int,
): ResolvedParameters? {
    val sourceResult = chooseSourceParameters(
        sourceFunctionParameters(text, callable.name),
        activeIndex,
    ) ?: sourceClassParameters(text, callable.name)?.let { ResolvedParameters(it) }
    val apiResult = apiParameters(text, callable, activeIndex)

    val receiverType = callable.receiver?.let { declaredReceiverType(text, it) }
    val receiverIsApi = receiverType != null && ApiDocumentation.hasType(receiverType)
    return when {
        apiResult != null && (receiverIsApi || sourceResult == null) -> apiResult
        sourceResult != null -> sourceResult
        apiResult != null -> apiResult
        else -> builtInParameters(callable.name)?.let { ResolvedParameters(it) }
    }
}

private fun chooseSourceParameters(
    candidates: List<List<ParameterHint>>,
    activeIndex: Int,
): ResolvedParameters? {
    if (candidates.isEmpty()) return null
    val chosen = candidates.firstOrNull { it.size > activeIndex } ?: candidates.first()
    return ResolvedParameters(chosen)
}

/** Reads `fun name(...)` parameter lists declared in the current file. */
private fun sourceFunctionParameters(text: String, name: String): List<List<ParameterHint>> {
    val results = mutableListOf<List<ParameterHint>>()
    var searchIndex = 0
    while (true) {
        val funIndex = text.indexOf("fun", searchIndex)
        if (funIndex < 0) break
        searchIndex = funIndex + 3
        if (funIndex > 0 && isNameChar(text[funIndex - 1])) continue
        if (funIndex + 3 < text.length && isNameChar(text[funIndex + 3])) continue

        var index = skipWhitespace(text, funIndex + 3)
        index = skipTypeParameters(text, index)
        var callableName: String? = null
        while (index < text.length) {
            val start = index
            while (index < text.length && isNameChar(text[index])) index++
            if (start == index) break
            val segment = text.substring(start, index)
            val lookahead = skipWhitespace(text, index)
            if (lookahead < text.length && text[lookahead] == '.') {
                index = skipWhitespace(text, lookahead + 1)
                continue
            }
            val parametersIndex = skipTypeParameters(text, lookahead)
            if (parametersIndex < text.length && text[parametersIndex] == '(') {
                callableName = segment
                index = parametersIndex
            }
            break
        }
        if (callableName != name || index >= text.length || text[index] != '(') continue
        val close = matchingParen(text, index)
        if (close < 0) continue
        val parameters = parseParameterList(text.substring(index + 1, close))
        if (parameters.isNotEmpty()) results += parameters
    }
    return results
}

/** Reads the primary constructor of `class Name(...)` in the current file. */
private fun sourceClassParameters(text: String, name: String): List<ParameterHint>? {
    var searchIndex = 0
    while (true) {
        val match = ClassDeclaration.find(text, searchIndex) ?: return null
        searchIndex = match.range.last + 1
        if (match.groupValues[1] != name) continue

        var index = skipWhitespace(text, match.range.last + 1)
        index = skipTypeParameters(text, index)
        while (true) {
            index = skipWhitespace(text, index)
            if (index >= text.length) return null
            if (text[index] == '(') {
                val close = matchingParen(text, index)
                if (close <= index) return null
                return parseParameterList(text.substring(index + 1, close))
                    .takeIf { it.isNotEmpty() }
            }
            val start = index
            while (index < text.length && isNameChar(text[index])) index++
            if (start == index) return null
            if (text.substring(start, index) !in constructorModifiers) return null
        }
    }
}

private fun apiParameters(
    text: String,
    callable: CallableRef,
    activeIndex: Int,
): ResolvedParameters? {
    if (callable.receiver == null && callable.name.firstOrNull()?.isUpperCase() == true) {
        val type = ApiDocumentation.type(callable.name) ?: return null
        val parameters = parametersFromSignature(type.signature)
        if (parameters.isNotEmpty()) {
            return ResolvedParameters(parameters, type.description)
        }
    }

    val candidates = ApiDocumentation.types().flatMap { type ->
        type.members
            .filter { it.kind == ApiMemberKind.FUNCTION && it.name == callable.name }
            .map { type.name to it }
    }
    if (candidates.isEmpty()) return null

    val receiverType = callable.receiver?.let { declaredReceiverType(text, it) }
    val preferred = if (receiverType != null) {
        candidates.filter { it.first == receiverType }
    } else {
        emptyList()
    }
    val pool = preferred.ifEmpty { candidates }
    val chosen = pool.firstOrNull { (_, member) ->
        parametersFromSignature(member.signature).size > activeIndex
    } ?: pool.first()
    val parameters = parametersFromSignature(chosen.second.signature)
    if (parameters.isEmpty()) return null
    return ResolvedParameters(parameters, chosen.second.description)
}

/** Best-effort lookup of a receiver variable's declared or constructed type. */
internal fun declaredReceiverType(text: String, receiver: String): String? {
    val first = receiver.substringBefore('.').substringBefore('(').trim()
    if (first.isEmpty()) return null
    if (first.firstOrNull()?.isUpperCase() == true && ApiDocumentation.hasType(first)) {
        return first
    }
    val escaped = Regex.escape(first)
    val patterns = listOf(
        Regex("""\b(?:val|var)\s+$escaped\s*:\s*([A-Za-z_]\w*)"""),
        Regex("""\b(?:val|var)\s+$escaped\s*=\s*([A-Za-z_]\w*)\s*\("""),
        Regex("""[,(]\s*$escaped\s*:\s*([A-Za-z_]\w*)"""),
    )
    for (pattern in patterns) {
        val match = pattern.find(text) ?: continue
        val typeName = match.groupValues[1]
        if (typeName.isNotEmpty()) return typeName
    }
    return null
}

private fun builtInParameters(name: String): List<ParameterHint>? =
    builtInFunctions[name]
        ?.mapNotNull(::formatParameter)
        ?.takeIf { it.isNotEmpty() }

private fun parametersFromSignature(signature: String): List<ParameterHint> {
    val open = signature.indexOf('(')
    if (open < 0) return emptyList()
    val close = matchingParen(signature, open)
    val raw = if (close < 0) signature.substring(open + 1) else signature.substring(open + 1, close)
    return parseParameterList(raw)
}

private fun parseParameterList(raw: String): List<ParameterHint> =
    splitTopLevelCommas(raw).mapNotNull(::formatParameter)

private fun formatParameter(raw: String): ParameterHint? {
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

private fun stripAnnotations(text: String): String {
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

private fun splitTopLevelCommas(text: String): List<String> {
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

private fun topLevelIndexOf(text: String, target: Char): Int {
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

private fun matchingParen(text: String, openIndex: Int): Int {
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

private fun skipWhitespace(text: String, start: Int): Int {
    var index = start
    while (index < text.length && text[index].isWhitespace()) index++
    return index
}

private fun skipTypeParameters(text: String, start: Int): Int {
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

private fun isNameChar(char: Char): Boolean = char.isLetterOrDigit() || char == '_'

private val ClassDeclaration = Regex("""\bclass\s+([A-Za-z_]\w*)""")

/**
 * Common stdlib calls that have no documented engine entry. Kept short on
 * purpose: the tooltip is most useful for the console API and project code.
 */
private val builtInFunctions: Map<String, List<String>> = mapOf(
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
