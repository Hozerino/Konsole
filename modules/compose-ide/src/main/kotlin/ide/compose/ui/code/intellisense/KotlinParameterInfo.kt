package ide.compose.ui.code.intellisense

import ide.compose.domain.ApiDocumentation
import ide.compose.domain.ApiMemberKind

internal const val PARAMETER_INFO_DELAY_MS = 500L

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

internal  data class CallableRef(
    val name: String,
    val receiver: String?,
)

internal  data class ResolvedParameters(
    val parameters: List<ParameterHint>,
    val description: String = "",
)

/** Words that look like calls but introduce control flow rather than arguments. */
internal  val nonCallableKeywords = setOf(
    "if", "for", "while", "when", "catch", "switch", "return", "throw",
)

internal  val constructorModifiers = setOf(
    "public", "private", "protected", "internal", "constructor", "actual", "expect",
)

internal  val parameterModifiers = Regex(
    """^(?:(?:private|public|internal|protected|override|final|open|vararg|crossinline|noinline|val|var)\s+)+""",
)

/**
 * Walks backwards from the caret to the innermost unmatched opening bracket.
 * Only a `(` qualifies; being inside `[` or `{` is not a parameter list.
 */
internal  fun findEnclosingCallOpen(text: String, cursor: Int): Int? {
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
internal  fun callableBefore(text: String, openIndex: Int): CallableRef? {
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

internal  val declarationKeywords = setOf(
    "fun", "class", "interface", "object", "constructor", "typealias",
)

/** Returns the index of the `<` that opens the type arguments ending at [close]. */
internal  fun skipTypeArgumentsBackward(text: String, close: Int): Int {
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
internal  fun activeArgumentIndex(text: String, openIndex: Int, cursor: Int): Int {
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

internal  fun resolveParameters(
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

internal  fun chooseSourceParameters(
    candidates: List<List<ParameterHint>>,
    activeIndex: Int,
): ResolvedParameters? {
    if (candidates.isEmpty()) return null
    val chosen = candidates.firstOrNull { it.size > activeIndex } ?: candidates.first()
    return ResolvedParameters(chosen)
}

/** Reads `fun name(...)` parameter lists declared in the current file. */
internal  fun sourceFunctionParameters(text: String, name: String): List<List<ParameterHint>> {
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
internal  fun sourceClassParameters(text: String, name: String): List<ParameterHint>? {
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

internal  fun apiParameters(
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
