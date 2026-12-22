package ide.compose.ui.code.intellisense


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

internal  enum class SanitizeState {
    NORMAL,
    LINE_COMMENT,
    BLOCK_COMMENT,
    STRING,
    TRIPLE_STRING,
    CHAR,
}

internal  val Identifier = Regex("""[A-Za-z_][A-Za-z0-9_]*""")
internal  val ReceiverMember = Regex(
    """(?=([A-Za-z_]\w*)\s*(?:\?\.|\.)\s*([A-Za-z_]\w*))""",
)
internal  val TypeDeclaration = Regex(
    """\b((?:enum\s+)?class|interface|object)\s+([A-Za-z_]\w*)""",
)
internal  val FunctionDeclaration = Regex(
    """\bfun\s+(?!interface\b)(?:<[^>]*>\s*)?([A-Za-z_]\w*)\s*\(([^)]*)\)\s*(?::\s*([^={\n]+))?""",
)
internal  val PropertyDeclaration = Regex(
    """\b(?:val|var)\s+([A-Za-z_]\w*)\s*(?::\s*([^=\n]+?))?\s*(?:=\s*([^\n]+))?""",
)
