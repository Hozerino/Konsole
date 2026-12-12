package ide.compose.ui.code

import ide.compose.domain.ApiDocumentation
import ide.compose.domain.ApiMember
import ide.compose.domain.ApiMemberKind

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

internal fun completionInsertion(
    source: String,
    tokenStart: Int,
    cursor: Int,
    completion: KotlinCompletion,
): CompletionInsertion {
    require(tokenStart in 0..cursor && cursor <= source.length) {
        "Completion range is outside the source text."
    }
    val isApiFunction = completion.origin == CompletionOrigin.API &&
        completion.kind == CompletionKind.FUNCTION
    val hasOpeningParenthesis = isApiFunction && source.getOrNull(cursor) == '('
    val suffix = when {
        !isApiFunction || hasOpeningParenthesis -> completion.label
        else -> "${completion.label}()"
    }
    val updated = source.replaceRange(tokenStart, cursor, suffix)
    val cursorAfterName = tokenStart + completion.label.length
    return CompletionInsertion(
        text = updated,
        cursor = cursorAfterName + if (isApiFunction) 1 else 0,
    )
}

internal data class ReceiverTypeInfo(
    val typeName: String,
    val reason: String,
    val alternatives: List<String>,
)

internal data class CompletionAnalysis(
    val items: List<KotlinCompletion>,
    val receiver: ReceiverTypeInfo?,
)

/**
 * Completes the word at [cursor]. Without a dot, only names declared earlier in
 * the file are suggested. After a dot, members of the inferred receiver type
 * and words already used after a dot are suggested.
 */
internal fun kotlinCompletionItems(
    source: String,
    cursor: Int,
    context: CompletionContext = analyzeCompletionContext(source, cursor),
    paletteAliases: List<String> = emptyList(),
): List<KotlinCompletion> =
    analyzeCompletions(source, cursor, context, paletteAliases).items

/**
 * Builds completions and also reports how the receiver type was inferred, so
 * the editor can show which hint (declaration, constructor, cast, usage, ...)
 * won.
 */
internal fun analyzeCompletions(
    source: String,
    cursor: Int,
    context: CompletionContext = analyzeCompletionContext(source, cursor),
    paletteAliases: List<String> = emptyList(),
): CompletionAnalysis {
    if (context.prefix.isEmpty() && !context.afterDot && !context.insideString) {
        return CompletionAnalysis(emptyList(), null)
    }
    if (cursor !in 0..source.length) return CompletionAnalysis(emptyList(), null)

    val model = SourceFileModel.parse(source, cursor)
    val candidates = mutableListOf<KotlinCompletion>()
    var receiverInfo: ReceiverTypeInfo? = null

    if (context.afterDot) {
        val inferences = context.receiverExpression?.let { expression ->
            receiverTypeCandidates(expression, model, cursor)
        }.orEmpty()
        val receiverType = inferences.firstOrNull()?.typeName
        if (receiverType != null) {
            candidates += completionItemsForType(receiverType, model)
            receiverInfo = ReceiverTypeInfo(
                typeName = receiverType,
                reason = inferences.first().reason,
                alternatives = inferences.drop(1).map { "${it.typeName} (${it.reason})" },
            )
        }
        // After a dot we only repeat members that were already used after a
        // dot in this file. Plain-line words are intentionally not mixed in.
        candidates += dotMemberCompletions(model, priority = 4)
    } else {
        if (context.insideString) {
            // Palette aliases are passed as strings, so suggest them while the
            // cursor is inside a quoted color argument.
            paletteAliases.distinct().forEach { alias ->
                candidates += KotlinCompletion(
                    label = alias,
                    signature = "\"$alias\"",
                    description = "Project palette color.",
                    kind = CompletionKind.CONSTANT,
                    origin = CompletionOrigin.FILE,
                    priority = 0,
                )
            }
        } else {
            // On a plain line only names declared earlier in the file are useful.
            // API type names are intentionally not suggested here.
            candidates += plainWordCompletions(model, cursor, priority = 0)
        }
    }

    val suffix = source.substring(cursor)
        .takeWhile { it.isLetterOrDigit() || it == '_' }
    val currentIdentifier = context.prefix + suffix

    val items = candidates.asSequence()
        .filter { completion ->
            context.prefix.isEmpty() ||
                completion.label.startsWith(context.prefix, ignoreCase = true)
        }
        .filterNot { completion ->
            context.prefix.isNotEmpty() && completion.label == context.prefix
        }
        .filterNot { completion ->
            suffix.isNotEmpty() && completion.label == currentIdentifier
        }
        .distinctBy(KotlinCompletion::label)
        .sortedWith(
            compareBy<KotlinCompletion>(
                KotlinCompletion::priority,
                { it.label.lowercase() },
                KotlinCompletion::signature,
            ),
        )
        .take(20)
        .toList()
    return CompletionAnalysis(items, receiverInfo)
}

internal fun hasCompletionSpaceAfterCursor(source: String, cursor: Int): Boolean =
    cursor in 0..source.length &&
        (cursor == source.length || source[cursor].isWhitespace())

internal fun analyzeCompletionContext(source: String, cursor: Int): CompletionContext {
    if (cursor !in 0..source.length) {
        return CompletionContext("", cursor, false, null)
    }
    val newline = if (cursor == 0) -1 else source.lastIndexOf('\n', cursor - 1)
    val lineStart = if (newline < 0) 0 else newline + 1
    val linePrefix = source.substring(lineStart, cursor)
    var wordStart = linePrefix.length
    while (wordStart > 0 && isIdentifierPart(linePrefix[wordStart - 1])) wordStart--

    val prefix = linePrefix.substring(wordStart)
    val tokenStart = lineStart + wordStart

    var before = wordStart - 1
    while (before >= 0 && linePrefix[before].isWhitespace()) before--
    val afterDot = before >= 0 && linePrefix[before] == '.'
    val receiverExpression = if (afterDot) {
        var expressionEnd = before
        if (expressionEnd > 0 && linePrefix[expressionEnd - 1] == '?') expressionEnd--
        extractReceiverExpression(linePrefix.substring(0, expressionEnd))
    } else {
        null
    }
    val insideString = linePrefix.count { it == '"' } % 2 == 1

    return CompletionContext(
        prefix = prefix,
        tokenStart = tokenStart,
        afterDot = afterDot,
        receiverExpression = receiverExpression,
        insideString = insideString,
    )
}

private fun completionItemsForType(
    typeName: String,
    model: SourceFileModel,
): List<KotlinCompletion> {
    val items = mutableListOf<KotlinCompletion>()
    ApiDocumentation.membersForType(typeName).forEach { member ->
        items += member.toCompletion(priority = if (member.documented) 0 else 1)
    }
    model.types[typeName]?.members?.forEach { member ->
        items += KotlinCompletion(
            label = member.name,
            signature = member.signature,
            kind = member.kind,
            origin = CompletionOrigin.FILE,
            priority = 0,
        )
    }
    return items
}

private fun plainWordCompletions(
    model: SourceFileModel,
    cursor: Int,
    priority: Int,
): List<KotlinCompletion> =
    model.symbols
        .asSequence()
        .filter { it.kind != CompletionKind.TYPE && it.position < cursor }
        .distinctBy(SourceSymbol::name)
        .map { symbol ->
            KotlinCompletion(
                label = symbol.name,
                signature = symbol.completionSignature(),
                kind = symbol.kind,
                origin = CompletionOrigin.FILE,
                priority = priority,
            )
        }
        .toList()

private fun dotMemberCompletions(model: SourceFileModel, priority: Int): List<KotlinCompletion> =
    model.dotMemberNames.map { name ->
        val symbol = model.symbols.firstOrNull { it.name == name }
        KotlinCompletion(
            label = name,
            signature = symbol?.completionSignature() ?: name,
            kind = symbol?.kind ?: CompletionKind.LOCAL,
            origin = CompletionOrigin.FILE,
            priority = priority,
        )
    }

private fun SourceSymbol.completionSignature(): String =
    signature.ifBlank { typeName?.let { "$name: $it" } ?: name }

private fun ApiMember.toCompletion(priority: Int = 0) = KotlinCompletion(
    label = name,
    signature = signature,
    description = description,
    example = example,
    kind = when (kind) {
        ApiMemberKind.FUNCTION -> CompletionKind.FUNCTION
        ApiMemberKind.PROPERTY -> CompletionKind.PROPERTY
        ApiMemberKind.CONSTANT -> CompletionKind.CONSTANT
        ApiMemberKind.ENUM_ENTRY -> CompletionKind.ENUM_ENTRY
    },
    origin = CompletionOrigin.API,
    priority = priority,
)

private fun isIdentifierPart(char: Char): Boolean = char.isLetterOrDigit() || char == '_'

private fun extractReceiverExpression(text: String): String? {
    val match = ReceiverExpression.find(text) ?: return null
    return match.value.replace(Regex("""\s+"""), "")
}

private val ReceiverExpression = Regex(
    """(?:[A-Za-z_]\w*(?:\s*\([^()]*\))?)(?:\s*(?:\.|\?\.)\s*[A-Za-z_]\w*(?:\s*\([^()]*\))?)*$""",
)

private data class ReceiverSegment(
    val name: String,
)

private data class ReceiverTypeCandidate(
    val typeName: String,
    val reason: String,
    val confidence: Int,
)

/**
 * Tries several inference sources and returns them by confidence. The caller
 * picks the first one, so explicit declarations win over guesses based on how
 * the receiver is used elsewhere in the file.
 */
private fun receiverTypeCandidates(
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

private fun parseReceiverSegments(expression: String): List<ReceiverSegment> {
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

private fun firstSegmentCandidates(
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

private fun usageBasedCandidates(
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

private fun resolveMemberType(
    ownerType: String,
    memberName: String,
    model: SourceFileModel,
): String? =
    ApiDocumentation.memberType(ownerType, memberName)
        ?: model.types[ownerType]?.members?.firstOrNull { it.name == memberName }?.typeName

private data class SourceSymbol(
    val name: String,
    val typeName: String?,
    val kind: CompletionKind,
    val position: Int,
    val signature: String = "",
)

private data class SourceMember(
    val name: String,
    val typeName: String?,
    val kind: CompletionKind,
    val signature: String = "",
)

private data class SourceType(
    val name: String,
    val members: List<SourceMember>,
)

private data class TypeRange(
    val name: String,
    val start: Int,
    val end: Int,
) {
    fun contains(position: Int): Boolean = position in start..end
}

private class SourceFileModel(
    val symbols: List<SourceSymbol>,
    val dotMemberNames: List<String>,
    val types: Map<String, SourceType>,
    private val receiverMembers: Map<String, Set<String>>,
    private val typeRanges: List<TypeRange>,
) {
    fun resolveSymbol(name: String, cursor: Int): SourceSymbol? =
        symbols.filter { it.name == name && it.position <= cursor }
            .maxByOrNull(SourceSymbol::position)
            ?: symbols.firstOrNull { it.name == name }

    fun enclosingType(cursor: Int): String? =
        typeRanges.filter { it.contains(cursor) }
            .minByOrNull { it.end - it.start }
            ?.name

    fun membersUsedAfter(receiver: String): Set<String> =
        receiverMembers[receiver].orEmpty()

    companion object {
        fun parse(source: String, cursor: Int): SourceFileModel =
            SourceFileParser(source, cursor).parse()
    }
}

private class SourceFileParser(
    private val source: String,
    private val cursor: Int,
) {
    private val text = sanitizeKotlin(source)
    private val symbols = mutableListOf<SourceSymbol>()
    private val types = linkedMapOf<String, SourceType>()
    private val typeRanges = mutableListOf<TypeRange>()

    fun parse(): SourceFileModel {
        val dotMemberNames = linkedSetOf<String>()
        val receiverMembers = linkedMapOf<String, MutableSet<String>>()

        Identifier.findAll(text).forEach { match ->
            // Only words that were already said before the cursor are useful.
            if (match.range.first >= cursor) return@forEach
            var previous = match.range.first - 1
            while (previous >= 0 && text[previous].isWhitespace()) previous--
            if (previous >= 0 && text[previous] == '.') {
                dotMemberNames += match.value
            }
        }
        ReceiverMember.findAll(text).forEach { match ->
            if (match.range.first >= cursor) return@forEach
            val receiver = match.groupValues[1]
            val member = match.groupValues[2]
            receiverMembers.getOrPut(receiver) { linkedSetOf() } += member
        }

        parseTypes()
        parseDeclarations()
        parseFunctions()

        return SourceFileModel(
            symbols = symbols.distinctBy { Triple(it.name, it.position, it.kind) },
            dotMemberNames = dotMemberNames.toList(),
            types = types,
            receiverMembers = receiverMembers,
            typeRanges = typeRanges,
        )
    }

    private fun parseTypes() {
        TypeDeclaration.findAll(text).forEach { match ->
            val name = match.groupValues[2]
            val body = findTypeBody(text, match.range.last + 1)
            if (body != null) {
                typeRanges += TypeRange(name, match.range.first, body.endInclusive + 1)
            }
            val members = mutableListOf<SourceMember>()
            val headerEnd = body?.start?.minus(1)
                ?: findDeclarationEnd(text, match.range.last + 1)
            parseConstructorParameters(
                text.substring(match.range.last + 1, headerEnd),
                match.range.last + 1,
                members,
            )
            if (body != null) {
                members += parseTypeMembers(name, body)
            }
            types[name] = SourceType(name, members.distinctBy { it.name to it.kind })
            symbols += SourceSymbol(name, name, CompletionKind.TYPE, match.range.first, "class $name")
        }
    }

    private fun parseConstructorParameters(
        header: String,
        offset: Int,
        members: MutableList<SourceMember>,
    ) {
        val open = header.indexOf('(')
        if (open < 0) return
        val close = findMatching(header, open, '(', ')')
        if (close <= open) return
        val parameters = header.substring(open + 1, close)
        splitTopLevel(parameters).forEach { (start, raw) ->
            val parsed = parseParameter(raw) ?: return@forEach
            val position = offset + open + 1 + start + raw.indexOf(parsed.name).coerceAtLeast(0)
            symbols += SourceSymbol(
                parsed.name,
                parsed.typeName,
                CompletionKind.PARAMETER,
                position,
                parsed.signature,
            )
            if (parsed.isProperty) {
                members += SourceMember(
                    parsed.name,
                    parsed.typeName,
                    CompletionKind.PROPERTY,
                    parsed.signature,
                )
            }
        }
    }

    private fun parseTypeMembers(typeName: String, body: TypeBody): List<SourceMember> {
        val members = mutableListOf<SourceMember>()
        val topLevel = topLevelText(text, body.start, body.endInclusive)

        FunctionDeclaration.findAll(topLevel).forEach { match ->
            val name = match.groupValues[1]
            val parameters = match.groupValues[2]
            val returnType = match.groupValues[3].trim().takeIf { it.isNotEmpty() }
            val parameterSignature = parameters.trim()
            members += SourceMember(
                name = name,
                typeName = returnType,
                kind = CompletionKind.FUNCTION,
                signature = "fun $name($parameterSignature)${returnType?.let { ": $it" }.orEmpty()}",
            )
        }

        PropertyDeclaration.findAll(topLevel).forEach { match ->
            val name = match.groupValues[1]
            val explicitType = match.groupValues[2].trim().takeIf { it.isNotEmpty() }
            val initializer = match.groupValues[3]
            members += SourceMember(
                name = name,
                typeName = explicitType ?: inferType(initializer),
                kind = CompletionKind.PROPERTY,
                signature = "${if (match.value.trimStart().startsWith("var")) "var" else "val"} " +
                    "$name: ${explicitType ?: inferType(initializer) ?: "Any"}",
            )
        }

        val enumBody = TypeDeclaration.findAll(text)
            .firstOrNull { it.groupValues[2] == typeName }
            ?.let { it.groupValues[1].contains("enum") }
            ?: false
        if (enumBody) {
            topLevel.split(',').forEach { entry ->
                val name = entry.trim().substringBefore('(').trim()
                if (name.matches(Regex("""[A-Za-z_]\w*"""))) {
                    members += SourceMember(
                        name = name,
                        typeName = typeName,
                        kind = CompletionKind.ENUM_ENTRY,
                        signature = "$typeName.$name",
                    )
                }
            }
        }

        return members
    }

    private fun parseDeclarations() {
        PropertyDeclaration.findAll(text).forEach { match ->
            val name = match.groupValues[1]
            val explicitType = match.groupValues[2].trim().takeIf { it.isNotEmpty() }
            val initializer = match.groupValues[3]
            symbols += SourceSymbol(
                name = name,
                typeName = explicitType ?: inferType(initializer),
                kind = CompletionKind.VARIABLE,
                position = match.range.first,
                signature = "${if (match.value.trimStart().startsWith("var")) "var" else "val"} " +
                    "$name: ${explicitType ?: inferType(initializer) ?: "Any"}",
            )
        }
    }

    private fun parseFunctions() {
        FunctionDeclaration.findAll(text).forEach { match ->
            val name = match.groupValues[1]
            val parameters = match.groupValues[2]
            val returnType = match.groupValues[3].trim().takeIf { it.isNotEmpty() }
            if (name == "interface") return@forEach
            symbols += SourceSymbol(
                name = name,
                typeName = returnType,
                kind = CompletionKind.FUNCTION,
                position = match.range.first,
                signature = "fun $name(${parameters.trim()})${returnType?.let { ": $it" }.orEmpty()}",
            )
            splitTopLevel(parameters).forEach { (start, raw) ->
                val parsed = parseParameter(raw) ?: return@forEach
                val position = match.range.first + match.value.indexOf('(') + 1 + start +
                    raw.indexOf(parsed.name).coerceAtLeast(0)
                symbols += SourceSymbol(
                    parsed.name,
                    parsed.typeName,
                    CompletionKind.PARAMETER,
                    position,
                    parsed.signature,
                )
            }
        }
    }
}

private data class TypeBody(val start: Int, val endInclusive: Int)

private data class ParsedParameter(
    val name: String,
    val typeName: String?,
    val isProperty: Boolean,
    val signature: String,
)

private fun findTypeBody(text: String, declarationEnd: Int): TypeBody? {
    var parentheses = 0
    var index = declarationEnd + 1
    while (index < text.length) {
        when (text[index]) {
            '(' -> parentheses++
            ')' -> if (parentheses > 0) parentheses--
            '{' -> if (parentheses == 0) {
                val close = findMatching(text, index, '{', '}')
                if (close < 0) return null
                return TypeBody(index + 1, close - 1)
            }
            '\n' -> if (parentheses == 0) {
                var previous = index - 1
                while (previous > declarationEnd && text[previous].isWhitespace()) previous--
                var next = index + 1
                while (next < text.length && text[next].isWhitespace()) next++
                if (text[previous] != ':' && text[previous] != ',' &&
                    (next >= text.length || text[next] !in setOf('{', ':', ','))
                ) {
                    return null
                }
            }
            ';' -> if (parentheses == 0) return null
        }
        index++
    }
    return null
}

private fun findDeclarationEnd(text: String, start: Int): Int {
    var parentheses = 0
    var index = start
    while (index < text.length) {
        when (text[index]) {
            '(' -> parentheses++
            ')' -> if (parentheses > 0) parentheses--
            '\n', ';' -> if (parentheses == 0) return index
        }
        index++
    }
    return text.length
}

private fun findMatching(text: String, openIndex: Int, open: Char, close: Char): Int {
    var depth = 0
    var index = openIndex
    while (index < text.length) {
        when (text[index]) {
            open -> depth++
            close -> {
                depth--
                if (depth == 0) return index
            }
        }
        index++
    }
    return -1
}

private fun topLevelText(text: String, start: Int, endInclusive: Int): String {
    if (start > endInclusive) return ""
    val chars = text.toCharArray()
    var depth = 0
    for (index in start..endInclusive) {
        when (chars[index]) {
            '{' -> {
                depth++
                chars[index] = ' '
            }
            '}' -> {
                if (depth > 0) depth--
                chars[index] = ' '
            }
            else -> if (depth > 0 && chars[index] != '\n') {
                chars[index] = ' '
            }
        }
    }
    return String(chars, start, endInclusive - start + 1)
}

private fun splitTopLevel(text: String): List<Pair<Int, String>> {
    val parts = mutableListOf<Pair<Int, String>>()
    var start = 0
    var parentheses = 0
    var angles = 0
    var braces = 0
    for (index in text.indices) {
        when (text[index]) {
            '(' -> parentheses++
            ')' -> if (parentheses > 0) parentheses--
            '<' -> angles++
            '>' -> if (angles > 0) angles--
            '{' -> braces++
            '}' -> if (braces > 0) braces--
            ',' -> if (parentheses == 0 && angles == 0 && braces == 0) {
                parts += start to text.substring(start, index)
                start = index + 1
            }
        }
    }
    parts += start to text.substring(start)
    return parts.filter { it.second.isNotBlank() }
}

private fun parseParameter(raw: String): ParsedParameter? {
    var parameter = raw.trim()
    if (parameter.isEmpty()) return null
    parameter = parameter.replace(
        Regex("""^(?:(?:private|public|internal|protected|override|final|open|vararg|crossinline|noinline)\s+)+"""),
        "",
    )
    val isProperty = parameter.startsWith("val ") || parameter.startsWith("var ")
    if (isProperty) parameter = parameter.substringAfter(' ')
    val colon = parameter.indexOf(':')
    if (colon < 0) return null
    val name = parameter.substring(0, colon).trim().substringBefore(' ')
    if (!name.matches(Regex("""[A-Za-z_]\w*"""))) return null
    val typeName = parameterType(parameter.substring(colon + 1))
    return ParsedParameter(
        name = name,
        typeName = typeName,
        isProperty = isProperty,
        signature = "$name: ${typeName ?: "Any"}",
    )
}

private fun parameterType(text: String): String? {
    var parentheses = 0
    var angles = 0
    for (index in text.indices) {
        when (text[index]) {
            '(' -> parentheses++
            ')' -> if (parentheses > 0) parentheses--
            '<' -> angles++
            '>' -> if (angles > 0) angles--
            '=' -> if (parentheses == 0 && angles == 0) {
                return text.substring(0, index).trim().takeIf { it.isNotEmpty() }
            }
        }
    }
    return text.trim().takeIf { it.isNotEmpty() }
}

private fun inferType(expression: String): String? {
    val value = expression.trim().substringBefore('\n').trim()
        .removeSuffix(";")
        .trim()
    if (value.isEmpty()) return null
    val castType = Regex("""\bas\s+([A-Z][A-Za-z0-9_]*)""")
        .find(value)
        ?.groupValues
        ?.get(1)
    if (castType != null) return castType
    return when {
        value.startsWith("\"\"\"") || value.startsWith('"') -> "String"
        value.startsWith('\'') -> "Char"
        value == "true" || value == "false" -> "Boolean"
        Regex("""^-?\d+[lL]$""").matches(value) -> "Long"
        Regex("""^-?\d+(?:\.\d+)?[fF]$""").matches(value) -> "Float"
        Regex("""^-?\d+\.\d+[dD]?$""").matches(value) -> "Double"
        Regex("""^-?\d+$""").matches(value) -> "Int"
        value.startsWith("listOf(") || value.startsWith("mutableListOf(") ||
            value.startsWith("arrayListOf(") -> "List"
        value.startsWith("mapOf(") || value.startsWith("mutableMapOf(") -> "Map"
        value.startsWith("setOf(") || value.startsWith("mutableSetOf(") -> "Set"
        value.startsWith("Array(") || value.startsWith("arrayOf(") -> "Array"
        else -> Regex("""^([A-Z][A-Za-z0-9_]*)\s*(?:<[^>]*>)?\s*\(""")
            .find(value)
            ?.groupValues
            ?.get(1)
    }
}

internal fun sanitizeKotlin(source: String): String {
    val output = StringBuilder(source.length)
    var index = 0
    var state = SanitizeState.NORMAL
    while (index < source.length) {
        when (state) {
            SanitizeState.NORMAL -> when {
                source.startsWith("//", index) -> {
                    output.append("  ")
                    index += 2
                    state = SanitizeState.LINE_COMMENT
                }
                source.startsWith("/*", index) -> {
                    output.append("  ")
                    index += 2
                    state = SanitizeState.BLOCK_COMMENT
                }
                source.startsWith("\"\"\"", index) -> {
                    output.append("   ")
                    index += 3
                    state = SanitizeState.TRIPLE_STRING
                }
                source[index] == '"' -> {
                    output.append(' ')
                    index++
                    state = SanitizeState.STRING
                }
                source[index] == '\'' -> {
                    output.append(' ')
                    index++
                    state = SanitizeState.CHAR
                }
                else -> {
                    output.append(source[index])
                    index++
                }
            }
            SanitizeState.LINE_COMMENT -> {
                if (source[index] == '\n') {
                    output.append('\n')
                    state = SanitizeState.NORMAL
                } else {
                    output.append(' ')
                }
                index++
            }
            SanitizeState.BLOCK_COMMENT -> {
                if (source.startsWith("*/", index)) {
                    output.append("  ")
                    index += 2
                    state = SanitizeState.NORMAL
                } else {
                    output.append(if (source[index] == '\n') '\n' else ' ')
                    index++
                }
            }
            SanitizeState.STRING -> {
                when {
                    source[index] == '\\' -> {
                        output.append("  ")
                        index += 2
                    }
                    source[index] == '"' -> {
                        output.append(' ')
                        index++
                        state = SanitizeState.NORMAL
                    }
                    else -> {
                        output.append(if (source[index] == '\n') '\n' else ' ')
                        index++
                    }
                }
            }
            SanitizeState.TRIPLE_STRING -> {
                if (source.startsWith("\"\"\"", index)) {
                    output.append("   ")
                    index += 3
                    state = SanitizeState.NORMAL
                } else {
                    output.append(if (source[index] == '\n') '\n' else ' ')
                    index++
                }
            }
            SanitizeState.CHAR -> {
                when {
                    source[index] == '\\' -> {
                        output.append("  ")
                        index += 2
                    }
                    source[index] == '\'' -> {
                        output.append(' ')
                        index++
                        state = SanitizeState.NORMAL
                    }
                    else -> {
                        output.append(if (source[index] == '\n') '\n' else ' ')
                        index++
                    }
                }
            }
        }
    }
    return output.toString()
}

private enum class SanitizeState {
    NORMAL,
    LINE_COMMENT,
    BLOCK_COMMENT,
    STRING,
    TRIPLE_STRING,
    CHAR,
}

private val Identifier = Regex("""[A-Za-z_][A-Za-z0-9_]*""")
private val ReceiverMember = Regex(
    """(?=([A-Za-z_]\w*)\s*(?:\?\.|\.)\s*([A-Za-z_]\w*))""",
)
private val TypeDeclaration = Regex(
    """\b((?:enum\s+)?class|interface|object)\s+([A-Za-z_]\w*)""",
)
private val FunctionDeclaration = Regex(
    """\bfun\s+(?!interface\b)(?:<[^>]*>\s*)?([A-Za-z_]\w*)\s*\(([^)]*)\)\s*(?::\s*([^={\n]+))?""",
)
private val PropertyDeclaration = Regex(
    """\b(?:val|var)\s+([A-Za-z_]\w*)\s*(?::\s*([^=\n]+?))?\s*(?:=\s*([^\n]+))?""",
)

