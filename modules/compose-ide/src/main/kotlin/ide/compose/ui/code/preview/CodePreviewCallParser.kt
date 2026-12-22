package ide.compose.ui.code.preview

import ide.compose.ui.code.intellisense.*

/** A statically verifiable sprite or map region at the caret. */

internal fun findCallAtCaret(text: String, cursor: Int): CallSpan? {
    // 1. Caret immediately after ')'.
    if (cursor > 0 && text[cursor - 1] == ')') {
        val close = cursor - 1
        val open = matchingOpenParen(text, close)
        if (open != null) {
            parseCallSpan(text, open, close)?.let { return it }
        }
    }

    // 2. Caret inside '(...)' (walk outward past inner parenthesized sub-expressions).
    var scan = cursor - 1
    while (scan >= 0) {
        val open = findEnclosingOpenParen(text, scan) ?: break
        val close = matchingCloseParen(text, open) ?: break
        parseCallSpan(text, open, close)?.let { return it }
        scan = open - 1
    }

    // 3. Caret on the method name or whitespace immediately before '('.
    return findCallByMethodNameAtCaret(text, cursor)
}

internal fun findCallByMethodNameAtCaret(text: String, cursor: Int): CallSpan? {
    val anchor = when {
        cursor < text.length && isPreviewNameChar(text[cursor]) -> cursor
        cursor > 0 && isPreviewNameChar(text[cursor - 1]) -> cursor - 1
        else -> {
            var left = cursor - 1
            while (left >= 0 && text[left].isWhitespace()) left--
            if (left >= 0 && isPreviewNameChar(text[left])) left else return null
        }
    }
    var nameStart = anchor
    while (nameStart > 0 && isPreviewNameChar(text[nameStart - 1])) nameStart--
    var nameEnd = anchor + 1
    while (nameEnd < text.length && isPreviewNameChar(text[nameEnd])) nameEnd++
    if (cursor < nameStart) return null

    var open = nameEnd
    while (open < text.length && text[open].isWhitespace()) open++
    if (open >= text.length || text[open] != '(') return null
    if (cursor > open) return null
    val close = matchingCloseParen(text, open) ?: return null
    return parseCallSpan(text, open, close)
}

internal fun parseCallSpan(text: String, openParenIndex: Int, closeParenIndex: Int): CallSpan? {
    var nameEnd = openParenIndex
    while (nameEnd > 0 && text[nameEnd - 1].isWhitespace()) nameEnd--
    var nameStart = nameEnd
    while (nameStart > 0 && isPreviewNameChar(text[nameStart - 1])) nameStart--
    if (nameStart == nameEnd) return null
    val name = text.substring(nameStart, nameEnd)
    if (name !in previewMethods) return null

    var beforeName = nameStart
    while (beforeName > 0 && text[beforeName - 1].isWhitespace()) beforeName--
    if (beforeName <= 0 || text[beforeName - 1] != '.') return null

    var dotSide = beforeName - 1
    if (dotSide > 0 && text[dotSide - 1] == '?') dotSide--
    while (dotSide > 0 && text[dotSide - 1].isWhitespace()) dotSide--
    val receiverEnd = dotSide
    var receiverStart = receiverEnd
    while (receiverStart > 0 && isPreviewNameChar(text[receiverStart - 1])) receiverStart--
    val receiver = text.substring(receiverStart, receiverEnd).takeIf { it.isNotEmpty() } ?: return null

    // Ignore declarations such as `fun graphics.spr(...)`.
    var beforeReceiver = receiverStart
    while (beforeReceiver > 0 && text[beforeReceiver - 1].isWhitespace()) beforeReceiver--
    val prefix = text.substring((beforeReceiver - 24).coerceAtLeast(0), beforeReceiver)
    if (DeclarationPrefix.containsMatchIn(prefix)) return null

    return CallSpan(
        name = name,
        openParenIndex = openParenIndex,
        closeParenIndex = closeParenIndex,
        receiver = receiver,
    )
}

internal fun findEnclosingOpenParen(text: String, startIndex: Int): Int? {
    var depth = 0
    var index = startIndex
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

internal fun matchingOpenParen(text: String, closeIndex: Int): Int? {
    var depth = 0
    for (index in closeIndex downTo 0) {
        when (text[index]) {
            ')' -> depth++
            '(' -> {
                depth--
                if (depth == 0) return index
            }
        }
    }
    return null
}

internal fun matchingCloseParen(text: String, openIndex: Int): Int? {
    var depth = 0
    for (index in openIndex until text.length) {
        when (text[index]) {
            '(' -> depth++
            ')' -> {
                depth--
                if (depth == 0) return index
            }
        }
    }
    return null
}

internal fun splitCallArguments(rawText: String, sanitizedText: String): List<String>? {
    if (rawText.isBlank()) return emptyList()
    val result = mutableListOf<String>()
    var paren = 0
    var bracket = 0
    var brace = 0
    var start = 0
    for (index in sanitizedText.indices) {
        when (sanitizedText[index]) {
            '(' -> paren++
            ')' -> { paren--; if (paren < 0) return null }
            '[' -> bracket++
            ']' -> { bracket--; if (bracket < 0) return null }
            '{' -> brace++
            '}' -> { brace--; if (brace < 0) return null }
            ',' -> if (paren == 0 && bracket == 0 && brace == 0) {
                result += rawText.substring(start, index).trim()
                start = index + 1
            }
        }
    }
    if (paren != 0 || bracket != 0 || brace != 0) return null
    result += rawText.substring(start).trim()
    return result
}

internal fun parseArguments(args: List<String>, parameterNames: List<String>): Map<String, String>? {
    val result = linkedMapOf<String, String>()
    var outOfOrderNamed = false
    args.forEachIndexed { index, raw ->
        val parts = raw.splitTopLevelEquals()
        if (parts.size == 2) {
            val key = parts[0].trim().takeIf { it.matches(IdentifierRegex) } ?: return null
            val value = parts[1].trim()
            if (key !in parameterNames || value.isEmpty() || result.containsKey(key)) return null
            if (parameterNames.indexOf(key) != index) outOfOrderNamed = true
            result[key] = value
        } else {
            if (outOfOrderNamed || index >= parameterNames.size) return null
            val boundName = parameterNames[index]
            if (result.containsKey(boundName)) return null
            val value = raw.trim()
            if (value.isEmpty()) return null
            result[boundName] = value
        }
    }
    return result
}

internal fun String.splitTopLevelEquals(): List<String> {
    val sanitized = sanitizeKotlin(this)
    var paren = 0
    var bracket = 0
    var brace = 0
    for (index in sanitized.indices) {
        when (sanitized[index]) {
            '(' -> paren++
            ')' -> paren--
            '[' -> bracket++
            ']' -> bracket--
            '{' -> brace++
            '}' -> brace--
            '=' -> if (paren == 0 && bracket == 0 && brace == 0 &&
                sanitized.getOrNull(index - 1) !in setOf('=', '!', '<', '>') &&
                sanitized.getOrNull(index + 1) != '='
            ) {
                return listOf(substring(0, index), substring(index + 1))
            }
        }
    }
    return listOf(this)
}

internal fun hasRequired(values: Map<String, String>, vararg names: String): Boolean =
    names.all { it in values }
