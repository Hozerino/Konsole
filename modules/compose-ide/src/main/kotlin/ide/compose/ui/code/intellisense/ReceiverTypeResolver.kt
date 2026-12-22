package ide.compose.ui.code.intellisense

import ide.compose.domain.ApiDocumentation

internal  fun extractReceiverExpression(text: String): String? {
    val match = ReceiverExpression.find(text) ?: return null
    return match.value.replace(Regex("""\s+"""), "")
}

internal  val ReceiverExpression = Regex(
    """(?:[A-Za-z_]\w*(?:\s*\([^()]*\))?)(?:\s*(?:\.|\?\.)\s*[A-Za-z_]\w*(?:\s*\([^()]*\))?)*$""",
)

internal  data class ReceiverSegment(
    val name: String,
)

internal  data class ReceiverTypeCandidate(
    val typeName: String,
    val reason: String,
    val confidence: Int,
)

/**
 * Tries several inference sources and returns them by confidence. The caller
 * picks the first one, so explicit declarations win over guesses based on how
 * the receiver is used elsewhere in the file.
 */
internal  fun receiverTypeCandidates(
    expression: String,
    model: SourceFileModel,
    cursor: Int,
): List<ReceiverTypeCandidate> {
    val segments = parseReceiverSegments(expression)
    if (segments.isEmpty()) return emptyList()
    return firstSegmentCandidates(segments.first().name, model, cursor)
        .mapNotNull { candidate ->
            var current = candidate.typeName
            for (segment in segments.drop(1)) {
                current = resolveMemberType(current, segment.name, model) ?: return@mapNotNull null
            }
            candidate.copy(typeName = current)
        }
        .distinctBy(ReceiverTypeCandidate::typeName)
        .sortedByDescending(ReceiverTypeCandidate::confidence)
}

internal  fun parseReceiverSegments(expression: String): List<ReceiverSegment> {
    val segments = mutableListOf<ReceiverSegment>()
    var index = 0
    while (index < expression.length) {
        while (index < expression.length &&
            (expression[index].isWhitespace() || expression[index] == '.' || expression[index] == '?')
        ) {
            index++
        }
        val nameStart = index
        while (index < expression.length && isIdentifierPart(expression[index])) index++
        if (nameStart == index) break
        val name = expression.substring(nameStart, index)
        while (index < expression.length && expression[index].isWhitespace()) index++
        if (index < expression.length && expression[index] == '(') {
            val close = findMatching(expression, index, '(', ')')
            if (close > index) index = close + 1
        }
        segments += ReceiverSegment(name)
        while (index < expression.length && expression[index].isWhitespace()) index++
        if (index < expression.length && expression[index] == '.') index++
    }
    return segments
}

internal  fun firstSegmentCandidates(
    name: String,
    model: SourceFileModel,
    cursor: Int,
): List<ReceiverTypeCandidate> {
    if (name == "this") {
        return model.enclosingType(cursor)
            ?.let { listOf(ReceiverTypeCandidate(it, "the enclosing class", 100)) }
            .orEmpty()
    }
    if (name == "super") return emptyList()

    val candidates = mutableListOf<ReceiverTypeCandidate>()
    model.resolveSymbol(name, cursor)?.typeName?.let { declaredType ->
        candidates += ReceiverTypeCandidate(declaredType, "its declared type", 100)
    }
    if (ApiDocumentation.hasType(name)) {
        candidates += ReceiverTypeCandidate(name, "an API class name", 95)
    } else {
        ApiDocumentation.typeNames()
            .firstOrNull { it.equals(name, ignoreCase = true) }
            ?.let { candidates += ReceiverTypeCandidate(it, "an API class name", 70) }
    }
    if (model.types.containsKey(name)) {
        candidates += ReceiverTypeCandidate(name, "a class declared in this file", 90)
    }
    candidates += usageBasedCandidates(name, model)
    return candidates.sortedByDescending(ReceiverTypeCandidate::confidence)
}

internal  fun usageBasedCandidates(
    receiverName: String,
    model: SourceFileModel,
): List<ReceiverTypeCandidate> {
    val usedMembers = model.membersUsedAfter(receiverName)
    if (usedMembers.isEmpty()) return emptyList()

    val knownTypes = mutableListOf<Pair<String, Set<String>>>()
    ApiDocumentation.types().forEach { type ->
        knownTypes += type.name to type.members.map { it.name }.toSet()
    }
    model.types.forEach { (typeName, type) ->
        knownTypes += typeName to type.members.map { it.name }.toSet()
    }

    return knownTypes.mapNotNull { (typeName, members) ->
        val matches = usedMembers.count { it in members }
        if (matches == 0) {
            null
        } else {
            ReceiverTypeCandidate(
                typeName = typeName,
                reason = "the members used after `$receiverName`",
                // Stay below a type that was declared or named outright, no
                // matter how many members happen to match.
                confidence = 40 + matches.coerceAtMost(8) * 5,
            )
        }
    }.sortedByDescending(ReceiverTypeCandidate::confidence)
}

internal  fun resolveMemberType(
    ownerType: String,
    memberName: String,
    model: SourceFileModel,
): String? =
    ApiDocumentation.memberType(ownerType, memberName)
        ?: model.types[ownerType]?.members?.firstOrNull { it.name == memberName }?.typeName
