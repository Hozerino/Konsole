package ide.compose.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import kotlin.math.min

internal enum class StudioGlyphKind {
    Play,
    Stop,
    Release,
    Save,
    Folder,
    Plus,
    Search,
    Close,
    ChevronRight,
    ChevronDown,
    Check,
    Copy,
    Trash,
    Pencil,
    Help,
    Screen,
    FlipHorizontal,
    FlipVertical,
    Gear,
}

/**
 * Crisp 12x12 pixel glyphs. Each glyph is authored as a tiny bitmask so icons
 * stay sharp and square-ended at any UI zoom instead of turning into rounded
 * vector strokes.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun StudioGlyph(
    kind: StudioGlyphKind,
    color: Color,
    modifier: Modifier = Modifier.size(12.dp),
    strokeWidth: Dp = 1.4.dp,
) {
    val mask = glyphMasks.getValue(kind)
    Canvas(modifier) {
        val side = min(size.width, size.height)
        if (side <= 0f) return@Canvas
        val rawCell = side / 12f
        val cell = if (rawCell >= 2f) floor(rawCell) else rawCell
        val drawn = cell * 12f
        val originX = (size.width - drawn) / 2f
        val originY = (size.height - drawn) / 2f
        mask.forEachIndexed { row, line ->
            var column = 0
            while (column < line.length) {
                if (line[column] != '#') {
                    column++
                    continue
                }
                val start = column
                while (column < line.length && line[column] == '#') column++
                drawRect(
                    color = color,
                    topLeft = Offset(originX + start * cell, originY + row * cell),
                    size = Size((column - start) * cell, cell),
                )
            }
        }
    }
}

private val glyphMasks: Map<StudioGlyphKind, List<String>> = mapOf(
    StudioGlyphKind.Play to listOf(
        "............",
        "............",
        "....##......",
        "....####....",
        "....######..",
        "....########",
        "....########",
        "....######..",
        "....####....",
        "....##......",
        "............",
        "............",
    ),
    StudioGlyphKind.Stop to listOf(
        "............",
        "............",
        "............",
        "...######...",
        "...######...",
        "...######...",
        "...######...",
        "...######...",
        "...######...",
        "............",
        "............",
        "............",
    ),
    StudioGlyphKind.Release to listOf(
        "............",
        ".....##.....",
        "....####....",
        "...######...",
        "..###..###..",
        ".....##.....",
        ".....##.....",
        ".....##.....",
        ".##......##.",
        ".##......##.",
        ".##########.",
        "............",
    ),
    StudioGlyphKind.Save to listOf(
        "............",
        ".##########.",
        ".##......##.",
        ".##.####.##.",
        ".##.####.##.",
        ".##......##.",
        ".##########.",
        ".##########.",
        ".##.#..#.##.",
        ".##.#..#.##.",
        ".##########.",
        "............",
    ),
    StudioGlyphKind.Folder to listOf(
        "............",
        "............",
        ".####.......",
        ".#######....",
        "############",
        "############",
        "############",
        "############",
        "############",
        ".##########.",
        "............",
        "............",
    ),
    StudioGlyphKind.Plus to listOf(
        "............",
        ".....##.....",
        ".....##.....",
        ".....##.....",
        ".....##.....",
        ".##########.",
        ".##########.",
        ".....##.....",
        ".....##.....",
        ".....##.....",
        ".....##.....",
        "............",
    ),
    StudioGlyphKind.Search to listOf(
        "............",
        "...####.....",
        "..#....#....",
        ".#......#...",
        ".#......#...",
        "..#....##...",
        "...####.##..",
        "........##..",
        ".........##.",
        "..........##",
        "............",
        "............",
    ),
    StudioGlyphKind.Close to listOf(
        "............",
        "............",
        "..##....##..",
        "...##..##...",
        "....####....",
        ".....##.....",
        ".....##.....",
        "....####....",
        "...##..##...",
        "..##....##..",
        "............",
        "............",
    ),
    StudioGlyphKind.ChevronRight to listOf(
        "............",
        "............",
        "....##......",
        ".....##.....",
        "......##....",
        ".......##...",
        ".......##...",
        "......##....",
        ".....##.....",
        "....##......",
        "............",
        "............",
    ),
    StudioGlyphKind.ChevronDown to listOf(
        "............",
        "............",
        "............",
        ".##......##.",
        "..##....##..",
        "...##..##...",
        "....####....",
        ".....##.....",
        "............",
        "............",
        "............",
        "............",
    ),
    StudioGlyphKind.Check to listOf(
        "............",
        "............",
        "..........##",
        ".........##.",
        "........##..",
        ".##....##...",
        "..##..##....",
        "...####.....",
        "....##......",
        "............",
        "............",
        "............",
    ),
    StudioGlyphKind.Copy to listOf(
        "............",
        ".#######....",
        ".#.....#....",
        ".#.....#....",
        ".#..#######.",
        ".#..#.....#.",
        ".#..#.....#.",
        ".#######..#.",
        "....#.....#.",
        "....#.....#.",
        "....#######.",
        "............",
    ),
    StudioGlyphKind.Trash to listOf(
        "............",
        "....####....",
        ".##########.",
        "............",
        "..########..",
        "..#..#.#.#..",
        "..#..#.#.#..",
        "..#..#.#.#..",
        "..#..#.#.#..",
        "..########..",
        "............",
        "............",
    ),
    StudioGlyphKind.Pencil to listOf(
        "............",
        ".........##.",
        "........##..",
        ".......##...",
        "......##....",
        ".....##.....",
        "....##......",
        "...##.......",
        "..##........",
        ".##.........",
        "#...........",
        "............",
    ),
    StudioGlyphKind.Help to listOf(
        "............",
        "............",
        "...#####....",
        "..#.....#...",
        "........#...",
        ".......##...",
        "......##....",
        ".....##.....",
        ".....##.....",
        "............",
        ".....##.....",
        "............",
    ),
    StudioGlyphKind.Screen to listOf(
        "............",
        "............",
        ".##########.",
        ".#........#.",
        ".#........#.",
        ".#........#.",
        ".#........#.",
        ".##########.",
        ".....##.....",
        ".....##.....",
        "...######...",
        "..########..",
    ),
    StudioGlyphKind.FlipHorizontal to listOf(
        "............",
        ".....##.....",
        ".#...##...#.",
        ".##..##..##.",
        ".###.##.###.",
        ".##########.",
        ".##########.",
        ".###.##.###.",
        ".##..##..##.",
        ".#...##...#.",
        ".....##.....",
        "............",
    ),
    StudioGlyphKind.FlipVertical to listOf(
        "............",
        "..########..",
        "...######...",
        "....####....",
        ".....##.....",
        ".##########.",
        ".##########.",
        ".....##.....",
        "....####....",
        "...######...",
        "..########..",
        "............",
    ),
    StudioGlyphKind.Gear to listOf(
        "............",
        "....####....",
        "....####....",
        "...######...",
        ".##########.",
        ".####..####.",
        ".####..####.",
        ".##########.",
        "...######...",
        "....####....",
        "....####....",
        "............",
    ),
)
