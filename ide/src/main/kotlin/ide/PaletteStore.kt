package ide

import konsole.Colors
import java.nio.file.Files
import java.nio.file.Path
import java.util.Locale

data class PaletteLoadResult(
    val colors: List<Int>,
    val addedSheetColors: Int,
    val needsSave: Boolean
)

object PaletteStore {
    fun load(path: Path, sheetColors: Collection<Int>): PaletteLoadResult {
        val colors = LinkedHashSet<Int>()
        val fileExists = Files.isRegularFile(path)
        if (fileExists) {
            Files.readAllLines(path).forEachIndexed { index, line ->
                val value = line.trim()
                if (value.isEmpty() || value.startsWith("//") || value.startsWith(";")) return@forEachIndexed
                val color = parseColor(value)
                    ?: throw IllegalArgumentException("Invalid color on line ${index + 1} of $path")
                if (color and 0xff != 0) colors.add(color)
            }
        } else {
            colors.addAll(Colors.PICO8_PALETTE)
        }

        var addedSheetColors = 0
        sheetColors.forEach { color ->
            if (color and 0xff != 0 && colors.add(color)) addedSheetColors++
        }
        return PaletteLoadResult(colors.toList(), addedSheetColors, !fileExists || addedSheetColors > 0)
    }

    fun save(path: Path, colors: Collection<Int>) {
        val contents = colors.joinToString(separator = System.lineSeparator()) { color ->
            "#${String.format(Locale.ROOT, "%08X", color)}"
        } + System.lineSeparator()
        Files.createDirectories(path.parent)
        Files.writeString(path, contents)
    }

    fun parseColor(input: String): Int? {
        val value = input.trim().removePrefix("#").removePrefix("0x")
        if (value.length != 6 && value.length != 8) return null
        if (value.any { it.digitToIntOrNull(16) == null }) return null
        val rgba = if (value.length == 6) "${value}FF" else value
        val color = rgba.toLongOrNull(16)?.toInt() ?: return null
        return color.takeIf { it and 0xff != 0 }
    }
}
