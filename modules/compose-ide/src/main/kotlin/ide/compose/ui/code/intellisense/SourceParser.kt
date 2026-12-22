package ide.compose.ui.code.intellisense


internal  class SourceFileParser(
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

internal  data class TypeBody(val start: Int, val endInclusive: Int)

internal  data class ParsedParameter(
    val name: String,
    val typeName: String?,
    val isProperty: Boolean,
    val signature: String,
)

internal  fun findTypeBody(text: String, declarationEnd: Int): TypeBody? {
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

internal  fun findDeclarationEnd(text: String, start: Int): Int {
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

internal  fun findMatching(text: String, openIndex: Int, open: Char, close: Char): Int {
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

internal  fun topLevelText(text: String, start: Int, endInclusive: Int): String {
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

internal  fun splitTopLevel(text: String): List<Pair<Int, String>> {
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

internal  fun parseParameter(raw: String): ParsedParameter? {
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

internal  fun parameterType(text: String): String? {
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

internal  fun inferType(expression: String): String? {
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
