package ide.compose.ui.code.intellisense

import ide.compose.domain.ApiDocumentation
import ide.compose.domain.ApiMember
import ide.compose.domain.ApiMemberKind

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

internal  fun completionItemsForType(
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

internal  fun plainWordCompletions(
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

internal  fun dotMemberCompletions(model: SourceFileModel, priority: Int): List<KotlinCompletion> =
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

internal  fun SourceSymbol.completionSignature(): String =
    signature.ifBlank { typeName?.let { "$name: $it" } ?: name }

internal  fun ApiMember.toCompletion(priority: Int = 0) = KotlinCompletion(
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
