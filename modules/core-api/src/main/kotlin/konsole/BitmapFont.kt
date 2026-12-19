package konsole

import javax.imageio.ImageIO
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Text sizes accepted by [Graphics.print].
 *
 * Sizes scale with the shorter screen edge so text stays usable across the
 * console's dynamic resolutions. [AUTO] picks an adaptive body size, while
 * [SMALL], [MEDIUM], and [LARGE] choose relative tiers.
 */
@ApiDoc(
    category = "Graphics",
    description = "Text sizes for graphics.print. AUTO picks a readable default for the screen resolution; SMALL, MEDIUM, and LARGE scale relative to the shorter screen edge.",
    example = "graphics.print(4, 4, \"HELLO\", \"WHITE\", TextSize.LARGE)",
)
enum class TextSize {
    AUTO,
    SMALL,
    MEDIUM,
    LARGE,
}

/**
 * Built-in 5x7 pixel font used by [Graphics.print].
 *
 * Glyphs live in `konsole/font.png` as a 16x6 grid of 6x8 cells covering
 * printable ASCII (`' '` through `'~'`) in row-major order. Each glyph is the
 * top-left 5x7 pixels of its cell; pixels with at least 50% alpha are tinted
 * with the requested palette color. Keeping the font as a PNG makes glyphs
 * easy to edit in a pixel-art editor.
 */
internal object BitmapFont {
    const val GLYPH_WIDTH = 5
    const val GLYPH_HEIGHT = 7
    const val GLYPH_SPACING = 1
    const val LINE_SPACING = 1
    const val TAB_COLUMNS = 4

    private const val ATLAS_COLUMNS = 16
    private const val ATLAS_ROWS = 6
    private const val FIRST_CHAR_CODE = 32
    private const val LAST_CHAR_CODE = 126
    private const val FONT_RESOURCE = "/konsole/font.png"
    private const val ALPHA_THRESHOLD = 128

    fun scaleFor(size: TextSize, screenWidth: Int, screenHeight: Int): Int {
        val shortSide = min(screenWidth, screenHeight)
        return when (size) {
            TextSize.AUTO -> maxOf(1, (shortSide / 128.0).roundToInt())
            TextSize.SMALL -> tierUnit(shortSide)
            TextSize.MEDIUM -> tierUnit(shortSide) * 2
            TextSize.LARGE -> tierUnit(shortSide) * 3
        }
    }

    private fun tierUnit(shortSide: Int): Int =
        maxOf(1, (shortSide / 192.0).roundToInt())

    fun textWidth(text: String, scale: Int): Int {
        var widest = 0
        var columns = 0

        fun measureLine() {
            if (columns > 0) {
                widest = maxOf(
                    widest,
                    (columns * (GLYPH_WIDTH + GLYPH_SPACING) - GLYPH_SPACING) * scale,
                )
            }
            columns = 0
        }

        for (ch in text) {
            when (ch) {
                '\r' -> Unit
                '\n' -> measureLine()
                '\t' -> columns += TAB_COLUMNS
                else -> columns++
            }
        }
        measureLine()
        return widest
    }

    fun textHeight(text: String, scale: Int): Int {
        var lines = 1
        for (ch in text) {
            if (ch == '\n') lines++
        }
        return (lines * (GLYPH_HEIGHT + LINE_SPACING) - LINE_SPACING) * scale
    }

    fun draw(
        framebuffer: Framebuffer,
        text: String,
        x: Int,
        y: Int,
        scale: Int,
        color: Int,
    ) {
        val advance = (GLYPH_WIDTH + GLYPH_SPACING) * scale
        val lineAdvance = (GLYPH_HEIGHT + LINE_SPACING) * scale
        var penX = x
        var penY = y

        for (ch in text) {
            when (ch) {
                '\r' -> continue
                '\n' -> {
                    penX = x
                    penY += lineAdvance
                    continue
                }
                '\t' -> {
                    penX += TAB_COLUMNS * advance
                    continue
                }
            }
            drawGlyph(framebuffer, glyphFor(ch), penX, penY, scale, color)
            penX += advance
        }
    }

    private fun drawGlyph(
        framebuffer: Framebuffer,
        glyph: IntArray,
        x: Int,
        y: Int,
        scale: Int,
        color: Int,
    ) {
        for (row in 0 until GLYPH_HEIGHT) {
            val bits = glyph[row]
            if (bits == 0) continue
            var column = 0
            while (column < GLYPH_WIDTH) {
                if (bits and (1 shl (GLYPH_WIDTH - 1 - column)) == 0) {
                    column++
                    continue
                }
                val start = column
                while (
                    column < GLYPH_WIDTH &&
                    bits and (1 shl (GLYPH_WIDTH - 1 - column)) != 0
                ) {
                    column++
                }
                val left = x + start * scale
                val top = y + row * scale
                val width = (column - start) * scale
                for (dy in 0 until scale) {
                    for (dx in 0 until width) {
                        framebuffer.setPixelRgba(left + dx, top + dy, color)
                    }
                }
            }
        }
    }

    private fun glyphFor(ch: Char): IntArray = GLYPHS[ch] ?: GLYPHS.getValue('?')

    private val GLYPHS: Map<Char, IntArray> by lazy { loadGlyphs() }

    private fun loadGlyphs(): Map<Char, IntArray> {
        val stream = BitmapFont::class.java.getResourceAsStream(FONT_RESOURCE)
            ?: throw IllegalStateException(
                "Built-in font '$FONT_RESOURCE' was not found on the classpath.",
            )
        val image = stream.use { ImageIO.read(it) }
            ?: throw IllegalStateException(
                "Built-in font '$FONT_RESOURCE' could not be decoded as an image.",
            )

        val cellWidth = GLYPH_WIDTH + GLYPH_SPACING
        val cellHeight = GLYPH_HEIGHT + LINE_SPACING
        val requiredWidth = ATLAS_COLUMNS * cellWidth
        val requiredHeight = ATLAS_ROWS * cellHeight
        check(image.width >= requiredWidth && image.height >= requiredHeight) {
            "Built-in font '$FONT_RESOURCE' is ${image.width}x${image.height}; " +
                "expected at least ${requiredWidth}x${requiredHeight}."
        }

        val glyphs = HashMap<Char, IntArray>()
        for (code in FIRST_CHAR_CODE..LAST_CHAR_CODE) {
            val index = code - FIRST_CHAR_CODE
            val originX = (index % ATLAS_COLUMNS) * cellWidth
            val originY = (index / ATLAS_COLUMNS) * cellHeight
            val rows = IntArray(GLYPH_HEIGHT)
            for (row in 0 until GLYPH_HEIGHT) {
                var bits = 0
                for (column in 0 until GLYPH_WIDTH) {
                    val argb = image.getRGB(originX + column, originY + row)
                    if ((argb ushr 24) >= ALPHA_THRESHOLD) {
                        bits = bits or (1 shl (GLYPH_WIDTH - 1 - column))
                    }
                }
                rows[row] = bits
            }
            glyphs[code.toChar()] = rows
        }
        return glyphs
    }
}
