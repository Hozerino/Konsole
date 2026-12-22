package ide.compose.ui.workspace

import ide.compose.ui.components.*
import androidx.compose.foundation.layout.size
import konsole.PaletteEntry
import konsole.PaletteFormat

internal fun projectNameError(name: String): String? {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return "Enter a project name."
    if (trimmed.any { it in "<>:\"/\\|?*" }) return "Project names cannot contain : / \\ or reserved characters."
    if (trimmed == "." || trimmed == "..") return "Choose a different project name."
    return null
}

internal fun dimensionError(
    label: String,
    value: String,
    multipleOfEight: Boolean = false,
    maxValue: Int = Int.MAX_VALUE,
): String? {
    val number = value.toIntOrNull() ?: return "$label must be a number."
    if (number <= 0) return "$label must be greater than zero."
    if (number > maxValue) return "$label must be no greater than $maxValue."
    if (multipleOfEight && number % 8 != 0) return "$label must be a multiple of 8."
    return null
}

internal fun validatePalette(entries: List<PaletteEntry>): String? {
    if (entries.isEmpty()) return "Add at least one color to the starter palette."
    if (entries.size > 256) return "A palette can contain at most 256 colors."
    entries.forEachIndexed { index, entry ->
        if (entry.color and 0xff == 0) {
            return "Palette color ${index + 1} is transparent. Choose an opaque color."
        }
        if (entry.alias.isBlank()) {
            return "Name every starter color so game code can reference it."
        }
        PaletteFormat.aliasError(entry.alias)?.let { error ->
            return "Palette name '${entry.alias}': $error"
        }
    }
    val duplicate = entries.groupBy { it.alias }.entries.firstOrNull { it.value.size > 1 }
    if (duplicate != null) {
        return "Palette name '${duplicate.key}' is used more than once."
    }
    return null
}
