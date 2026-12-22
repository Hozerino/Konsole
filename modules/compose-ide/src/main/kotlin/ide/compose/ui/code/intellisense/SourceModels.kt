package ide.compose.ui.code.intellisense


internal  data class SourceSymbol(
    val name: String,
    val typeName: String?,
    val kind: CompletionKind,
    val position: Int,
    val signature: String = "",
)

internal  data class SourceMember(
    val name: String,
    val typeName: String?,
    val kind: CompletionKind,
    val signature: String = "",
)

internal  data class SourceType(
    val name: String,
    val members: List<SourceMember>,
)

internal  data class TypeRange(
    val name: String,
    val start: Int,
    val end: Int,
) {
    fun contains(position: Int): Boolean = position in start..end
}

internal  class SourceFileModel(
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
