package ide.compose.infrastructure

import ide.compose.ui.components.StudioColorToken
import ide.compose.ui.components.StudioFonts
import ide.compose.ui.components.StudioThemeResolver
import ide.compose.ui.components.StudioThemeSettings
import ide.compose.ui.components.StudioThemes
import ide.compose.ui.components.parseStudioHex
import ide.compose.ui.components.toStudioHex
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.Locale

/**
 * Stores IDE theme and font preferences in `ide-theme.json` beside the existing
 * recent-project cache. Loading is read-only and lenient so a partially valid
 * or future file never crashes the launcher and is preserved until the user
 * explicitly applies new settings.
 */
internal class IdeThemeStore(private val file: Path) {
    fun load(): StudioThemeSettings = runCatching {
        if (!Files.isRegularFile(file)) return@runCatching StudioThemeSettings()
        parseThemeSettings(Files.readString(file))
    }.getOrDefault(StudioThemeSettings())

    fun save(settings: StudioThemeSettings): Boolean = runCatching {
        val json = serializeThemeSettings(settings)
        val parent = file.toAbsolutePath().normalize().parent
        if (parent != null) Files.createDirectories(parent)
        val temp = file.resolveSibling("${file.fileName}.tmp")
        Files.writeString(temp, json)
        try {
            Files.move(
                temp,
                file,
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE,
            )
        } catch (_: Exception) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING)
        }
        true
    }.getOrDefault(false)
}

internal fun serializeThemeSettings(settings: StudioThemeSettings): String {
    val clean = settings.sanitized()
    val base = StudioThemes.resolve(clean.baseId)
    val resolvedColors = StudioThemeResolver.resolveColors(base, clean.overrides)
    val effectiveOverrides = clean.overrides.filter { (token, color) ->
        color != token.get(base.colors)
    }
    val overrideEntries = StudioColorToken.entries.mapNotNull { token ->
        effectiveOverrides[token]?.let { color -> token.id to color.toStudioHex() }
    }
    val resolvedEntries = StudioColorToken.entries.map { token ->
        token.id to token.get(resolvedColors).toStudioHex()
    }
    return buildString {
        append("{\n")
        append("  \"schemaVersion\": 1,\n")
        append("  \"selected\": ").append(jsonQuoted(base.id)).append(",\n")
        append("  \"base\": ").append(jsonQuoted(base.id)).append(",\n")
        append("  \"overrides\": ")
        appendJsonMap(overrideEntries)
        append(",\n")
        append("  \"resolvedColors\": ")
        appendJsonMap(resolvedEntries)
        append(",\n")
        append("  \"fonts\": {\n")
        append("    \"ui\": ").append(jsonQuoted(StudioFonts.uiOption(clean.uiFontId).id)).append(",\n")
        append("    \"mono\": ").append(jsonQuoted(StudioFonts.codeOption(clean.monoFontId).id)).append("\n")
        append("  }\n")
        append("}\n")
    }
}

internal fun parseThemeSettings(json: String): StudioThemeSettings {
    val cleaned = json.removePrefix("\uFEFF").trim()
    if (cleaned.isEmpty()) return StudioThemeSettings()
    val root = JsonReader(cleaned).parse() as? JsonValue.Obj ?: return StudioThemeSettings()
    val fields = root.values
    val parsedOverrides = parseColorMap(fields["overrides"])
    val resolvedSnapshot = parseColorMap(fields["resolvedColors"])
    val (uiFontId, monoFontId) = parseFonts(fields["fonts"])
    val baseField = (fields["base"] as? JsonValue.Str)?.value?.takeIf { it.isNotBlank() }
    val selectedField = (fields["selected"] as? JsonValue.Str)?.value?.takeIf { it.isNotBlank() }
    val knownPreset = StudioThemes.byId(baseField)?.id ?: StudioThemes.byId(selectedField)?.id
    return when {
        knownPreset != null -> StudioThemeSettings(
            baseId = knownPreset,
            overrides = parsedOverrides,
            uiFontId = uiFontId,
            monoFontId = monoFontId,
        )
        resolvedSnapshot.isNotEmpty() || parsedOverrides.isNotEmpty() -> StudioThemeSettings(
            baseId = StudioThemes.default.id,
            overrides = resolvedSnapshot + parsedOverrides,
            uiFontId = uiFontId,
            monoFontId = monoFontId,
        )
        else -> StudioThemeSettings(
            uiFontId = uiFontId,
            monoFontId = monoFontId,
        )
    }.sanitized()
}

private fun parseColorMap(value: JsonValue?): Map<StudioColorToken, androidx.compose.ui.graphics.Color> {
    val obj = value as? JsonValue.Obj ?: return emptyMap()
    val result = linkedMapOf<StudioColorToken, androidx.compose.ui.graphics.Color>()
    obj.values.forEach { (key, entry) ->
        val token = StudioColorToken.fromId(key) ?: return@forEach
        val hex = (entry as? JsonValue.Str)?.value ?: return@forEach
        val color = parseStudioHex(hex) ?: return@forEach
        result[token] = color
    }
    return result
}

private fun parseFonts(value: JsonValue?): Pair<String, String> {
    val obj = value as? JsonValue.Obj ?: return StudioFonts.DefaultUiId to StudioFonts.DefaultCodeId
    val uiRaw = (obj.values["ui"] as? JsonValue.Str)?.value
    val monoRaw = (obj.values["mono"] as? JsonValue.Str)?.value
    val ui = if (StudioFonts.isUiId(uiRaw)) uiRaw!! else StudioFonts.DefaultUiId
    val mono = if (StudioFonts.isCodeId(monoRaw)) monoRaw!! else StudioFonts.DefaultCodeId
    return ui to mono
}

private fun StringBuilder.appendJsonMap(entries: List<Pair<String, String>>) {
    if (entries.isEmpty()) {
        append("{}")
        return
    }
    append("{\n")
    entries.forEachIndexed { index, (key, value) ->
        append("    ").append(jsonQuoted(key)).append(": ").append(jsonQuoted(value))
        if (index != entries.lastIndex) append(',')
        append('\n')
    }
    append("  }")
}

private fun jsonQuoted(value: String): String = buildString {
    append('"')
    value.forEach { character ->
        when (character) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (character < ' ') {
                append(String.format(Locale.ROOT, "\\u%04x", character.code))
            } else {
                append(character)
            }
        }
    }
    append('"')
}

private sealed class JsonValue {
    data class Obj(val values: Map<String, JsonValue>) : JsonValue()
    data class Arr(val values: List<JsonValue>) : JsonValue()
    data class Str(val value: String) : JsonValue()
    data class Num(val raw: String) : JsonValue()
    data class Bool(val value: Boolean) : JsonValue()
    data object Null : JsonValue()
}

private class JsonReader(private val text: String) {
    private var index = 0

    fun parse(): JsonValue? {
        val value = readValue(0) ?: return null
        skipWhitespace()
        return if (index == text.length) value else null
    }

    private fun readValue(depth: Int): JsonValue? {
        if (depth > 64) return null
        skipWhitespace()
        if (index >= text.length) return null
        return when (val current = text[index]) {
            '{' -> readObject(depth)
            '[' -> readArray(depth)
            '"' -> readString()?.let(JsonValue::Str)
            't' -> if (consumeLiteral("true")) JsonValue.Bool(true) else null
            'f' -> if (consumeLiteral("false")) JsonValue.Bool(false) else null
            'n' -> if (consumeLiteral("null")) JsonValue.Null else null
            else -> if (current == '-' || current.isDigit()) readNumber() else null
        }
    }

    private fun readObject(depth: Int): JsonValue? {
        index++
        val values = linkedMapOf<String, JsonValue>()
        skipWhitespace()
        if (index < text.length && text[index] == '}') {
            index++
            return JsonValue.Obj(values)
        }
        while (true) {
            skipWhitespace()
            val key = readString() ?: return null
            skipWhitespace()
            if (index >= text.length || text[index] != ':') return null
            index++
            val value = readValue(depth + 1) ?: return null
            values[key] = value
            skipWhitespace()
            if (index >= text.length) return null
            when (text[index]) {
                ',' -> index++
                '}' -> {
                    index++
                    return JsonValue.Obj(values)
                }
                else -> return null
            }
        }
    }

    private fun readArray(depth: Int): JsonValue? {
        index++
        val values = mutableListOf<JsonValue>()
        skipWhitespace()
        if (index < text.length && text[index] == ']') {
            index++
            return JsonValue.Arr(values)
        }
        while (true) {
            val value = readValue(depth + 1) ?: return null
            values += value
            skipWhitespace()
            if (index >= text.length) return null
            when (text[index]) {
                ',' -> index++
                ']' -> {
                    index++
                    return JsonValue.Arr(values)
                }
                else -> return null
            }
        }
    }

    private fun readString(): String? {
        if (index >= text.length || text[index] != '"') return null
        index++
        val result = StringBuilder()
        while (index < text.length) {
            val current = text[index++]
            when (current) {
                '"' -> return result.toString()
                '\\' -> {
                    if (index >= text.length) return null
                    when (val escaped = text[index++]) {
                        '"' -> result.append('"')
                        '\\' -> result.append('\\')
                        '/' -> result.append('/')
                        'b' -> result.append('\b')
                        'f' -> result.append('\u000C')
                        'n' -> result.append('\n')
                        'r' -> result.append('\r')
                        't' -> result.append('\t')
                        'u' -> {
                            if (index + 4 > text.length) return null
                            val code = text.substring(index, index + 4).toIntOrNull(16) ?: return null
                            result.append(code.toChar())
                            index += 4
                        }
                        else -> return null
                    }
                }
                else -> result.append(current)
            }
        }
        return null
    }

    private fun readNumber(): JsonValue? {
        val start = index
        while (index < text.length && (text[index].isDigit() || text[index] in "-+.eE")) {
            index++
        }
        if (index == start) return null
        return JsonValue.Num(text.substring(start, index))
    }

    private fun consumeLiteral(literal: String): Boolean {
        if (!text.startsWith(literal, index)) return false
        index += literal.length
        return true
    }

    private fun skipWhitespace() {
        while (index < text.length && text[index].isWhitespace()) index++
    }
}
