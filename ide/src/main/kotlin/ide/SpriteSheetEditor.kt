package ide

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.files.FileHandle
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.PixmapIO
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.Batch
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.scenes.scene2d.utils.ClickListener
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack
import konsole.Colors
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * A PICO-8 style sheet editor: the whole PNG is shown as one enlarged image,
 * with tile boundaries and a handful of pixel-art tools.
 */
class SpriteSheetEditor(
    private val sheetFile: FileHandle,
    private val onZoomChanged: (Int) -> Unit,
    private val onPixelHovered: (Int?, Int?) -> Unit,
    private val onPixelsChanged: () -> Unit
) : Actor() {
    enum class Tool { PENCIL, FILL, LINE, CIRCLE, SELECT }

    private data class Pixel(val x: Int, val y: Int)
    private data class Selection(val left: Int, val bottom: Int, val width: Int, val height: Int)
    private data class Clipboard(val width: Int, val height: Int, val pixels: IntArray)

    val sheetWidth: Int
    val sheetHeight: Int

    var tool: Tool = Tool.PENCIL
    var color: Int = 0xFF000000.toInt()
    private var allowedColors = emptySet<Int>()

    var isDirty = false
        private set

    private val pixmap: Pixmap
    private val texture: Texture
    private val whiteTexture: Texture
    private val checkerboardTexture: Texture

    private var zoom = 1
    private var originX = 0
    private var originY = 0
    private var viewInitialized = false
    private var userAdjustedView = false

    private var painting = false
    private var panning = false
    private var dragStartX = 0
    private var dragStartY = 0
    private var lastX = 0
    private var lastY = 0
    private var lastPointerX = 0f
    private var lastPointerY = 0f

    private val preview = LinkedHashSet<Pixel>()
    private val undoHistory = ArrayDeque<IntArray>()
    private val redoHistory = ArrayDeque<IntArray>()
    private var strokeBefore: IntArray? = null
    private var selectionStart: Pixel? = null
    private var selectionEnd: Pixel? = null
    private var clipboard: Clipboard? = null
    private var clipboardTexture: Texture? = null
    private var pasteMode = false
    private var pasteOrigin: Pixel? = null
    private var hoveredPixel: Pixel? = null
    private val clipArea = Rectangle()
    private val scissors = Rectangle()
    private val corner = Vector2()

    init {
        val loaded = Pixmap(sheetFile)
        pixmap = if (loaded.format == Pixmap.Format.RGBA8888) {
            loaded
        } else {
            val converted = Pixmap(loaded.width, loaded.height, Pixmap.Format.RGBA8888)
            converted.drawPixmap(loaded, 0, 0)
            loaded.dispose()
            converted
        }
        pixmap.setBlending(Pixmap.Blending.None)
        sheetWidth = pixmap.width
        sheetHeight = pixmap.height

        texture = Texture(pixmap).apply {
            setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
        }
        whiteTexture = createWhiteTexture()
        checkerboardTexture = createCheckerboardTexture()

        addListener(object : InputListener() {
            override fun enter(event: InputEvent?, x: Float, y: Float, pointer: Int, fromActor: Actor?) {
                stage?.scrollFocus = this@SpriteSheetEditor
                stage?.keyboardFocus = this@SpriteSheetEditor
                updateHoveredPixel(x, y)
            }

            override fun exit(event: InputEvent?, x: Float, y: Float, pointer: Int, toActor: Actor?) {
                if (stage?.scrollFocus === this@SpriteSheetEditor) stage?.scrollFocus = null
                updateHoveredPixel(null)
            }

            override fun mouseMoved(event: InputEvent?, x: Float, y: Float): Boolean {
                stage?.scrollFocus = this@SpriteSheetEditor
                stage?.keyboardFocus = this@SpriteSheetEditor
                updateHoveredPixel(x, y)
                return false
            }

            override fun keyDown(event: InputEvent?, keycode: Int): Boolean {
                val control = Gdx.input.isKeyPressed(Input.Keys.CONTROL_LEFT) ||
                    Gdx.input.isKeyPressed(Input.Keys.CONTROL_RIGHT)
                if (control) {
                    when (keycode) {
                        Input.Keys.Z -> {
                            undo()
                            return true
                        }
                        Input.Keys.Y -> {
                            redo()
                            return true
                        }
                        Input.Keys.C -> {
                            copySelection()
                            return true
                        }
                        Input.Keys.X -> {
                            cutSelection()
                            return true
                        }
                        Input.Keys.V -> {
                            if (clipboard != null) {
                                pasteMode = true
                                pasteOrigin = hoveredPixel
                            }
                            return true
                        }
                    }
                }
                if (keycode == Input.Keys.DEL || keycode == Input.Keys.FORWARD_DEL) {
                    deleteSelection()
                    return true
                }
                if (keycode == Input.Keys.ESCAPE && pasteMode) {
                    pasteMode = false
                    return true
                }
                return false
            }

            override fun touchDown(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int): Boolean {
                if (button != Input.Buttons.LEFT && button != Input.Buttons.MIDDLE) return false
                stage?.keyboardFocus = this@SpriteSheetEditor
                lastPointerX = x
                lastPointerY = y
                updateHoveredPixel(x, y)

                if (button == Input.Buttons.MIDDLE || Gdx.input.isKeyPressed(Input.Keys.SPACE)) {
                    panning = true
                    userAdjustedView = true
                    return true
                }
                if (button != Input.Buttons.LEFT) return false

                val pixel = pixelAt(x, y) ?: return false
                if (pasteMode) {
                    pasteOrigin = pixel
                    pasteSelection()
                    pasteMode = false
                    return true
                }
                painting = true
                dragStartX = pixel.x
                dragStartY = pixel.y
                lastX = pixel.x
                lastY = pixel.y
                when (tool) {
                    Tool.PENCIL -> {
                        strokeBefore = snapshot()
                        setPixel(pixel.x, pixel.y, color)
                    }
                    Tool.FILL -> floodFill(pixel.x, pixel.y, color)
                    Tool.LINE, Tool.CIRCLE -> updatePreview(pixel.x, pixel.y)
                    Tool.SELECT -> {
                        selectionStart = pixel
                        selectionEnd = pixel
                    }
                }
                return true
            }

            override fun touchDragged(event: InputEvent?, x: Float, y: Float, pointer: Int) {
                if (panning) {
                    originX += (x - lastPointerX).roundToInt()
                    originY += (y - lastPointerY).roundToInt()
                    lastPointerX = x
                    lastPointerY = y
                    updateHoveredPixel(x, y)
                    return
                }
                updateHoveredPixel(x, y)
                if (!painting) return

                when (tool) {
                    Tool.PENCIL -> {
                        val pixel = pixelAt(x, y) ?: return
                        paintLine(lastX, lastY, pixel.x, pixel.y)
                        lastX = pixel.x
                        lastY = pixel.y
                    }
                    Tool.LINE, Tool.CIRCLE -> {
                        val pixel = pixelAtClamped(x, y) ?: return
                        updatePreview(pixel.x, pixel.y)
                    }
                    Tool.FILL -> Unit
                    Tool.SELECT -> selectionEnd = pixelAtClamped(x, y)
                }
            }

            override fun touchUp(event: InputEvent?, x: Float, y: Float, pointer: Int, button: Int) {
                if (panning) {
                    panning = false
                    return
                }
                if (!painting) return
                painting = false
                when (tool) {
                    Tool.PENCIL -> strokeBefore?.let { recordHistory(it) }
                    Tool.LINE, Tool.CIRCLE -> commitPreview()
                    else -> Unit
                }
                strokeBefore = null
                if (tool == Tool.PENCIL) onPixelsChanged()
                preview.clear()
            }

            override fun scrolled(event: InputEvent?, x: Float, y: Float, amountX: Float, amountY: Float): Boolean {
                if (amountY == 0f) return false
                zoomAt(x, y, if (amountY > 0f) -1 else 1)
                updateHoveredPixel(x, y)
                return true
            }
        })
    }

    /** Centres the sheet and picks the largest integer zoom that fits. */
    fun fitToView() {
        if (width <= 0f || height <= 0f) {
            viewInitialized = false
            return
        }
        val fitZoom = min(
            (width - 24f) / sheetWidth,
            (height - 24f) / sheetHeight
        ).toInt()
        zoom = fitZoom.coerceIn(1, MAX_ZOOM)
        originX = ((width - sheetWidth * zoom) / 2f).roundToInt()
        originY = ((height - sheetHeight * zoom) / 2f).roundToInt()
        viewInitialized = true
        userAdjustedView = false
        onZoomChanged(zoom)
    }

    override fun sizeChanged() {
        if (!userAdjustedView) fitToView()
    }

    /** Distinct opaque colours already used by the sheet. */
    fun usedColors(): List<Int> {
        val colors = LinkedHashSet<Int>()
        for (y in 0 until sheetHeight) {
            for (x in 0 until sheetWidth) {
                val pixel = pixmap.getPixel(x, y)
                if (pixel and 0xff != 0) colors.add(pixel)
            }
        }
        return colors.toList()
    }

    fun pixelCount(color: Int): Int {
        var count = 0
        for (y in 0 until sheetHeight) {
            for (x in 0 until sheetWidth) {
                if (pixmap.getPixel(x, y) == color) count++
            }
        }
        return count
    }

    fun setAllowedColors(colors: Collection<Int>) {
        allowedColors = colors.toSet()
    }

    /** Writes the edited sheet without changing the saved/dirty state. */
    fun exportTo(file: FileHandle): Exception? {
        return try {
            PixmapIO.writePNG(file, pixmap)
            null
        } catch (error: Exception) {
            error
        }
    }

    /** Writes the edited sheet back to its project file. Returns null on success. */
    fun save(): Exception? {
        return exportTo(sheetFile).also { error ->
            if (error == null) isDirty = false
        }
    }

    override fun draw(batch: Batch, parentAlpha: Float) {
        if (!isVisible || width <= 0f || height <= 0f) return
        if (!viewInitialized) fitToView()

        val stage = stage ?: return
        batch.flush()
        val bottomLeft = localToStageCoordinates(corner.set(0f, 0f))
        clipArea.set(bottomLeft.x, bottomLeft.y, width, height)
        ScissorStack.calculateScissors(stage.camera, batch.transformMatrix, clipArea, scissors)
        if (!ScissorStack.pushScissors(scissors)) return

        val drawLeft = x + originX
        val drawBottom = y + originY
        drawCheckerboard(batch, parentAlpha, drawLeft, drawBottom)

        batch.setColor(1f, 1f, 1f, parentAlpha)
        batch.draw(
            texture,
            drawLeft,
            drawBottom,
            (sheetWidth * zoom).toFloat(),
            (sheetHeight * zoom).toFloat()
        )

        drawGrid(batch, parentAlpha, drawLeft, drawBottom)
        drawPreview(batch, parentAlpha, drawLeft, drawBottom)
        drawSelection(batch, parentAlpha, drawLeft, drawBottom)
        drawPastePreview(batch, parentAlpha, drawLeft, drawBottom)
        drawHover(batch, parentAlpha, drawLeft, drawBottom)

        batch.setColor(1f, 1f, 1f, 1f)
        batch.flush()
        ScissorStack.popScissors()
    }

    fun dispose() {
        texture.dispose()
        whiteTexture.dispose()
        checkerboardTexture.dispose()
        clipboardTexture?.dispose()
        pixmap.dispose()
    }

    private fun drawCheckerboard(batch: Batch, parentAlpha: Float, left: Float, bottom: Float) {
        batch.setColor(0.13f, 0.14f, 0.17f, parentAlpha)
        batch.draw(
            whiteTexture,
            left,
            bottom,
            (sheetWidth * zoom).toFloat(),
            (sheetHeight * zoom).toFloat()
        )

        batch.setColor(0.19f, 0.20f, 0.24f, parentAlpha)
        batch.draw(
            checkerboardTexture,
            left,
            bottom,
            (sheetWidth * zoom).toFloat(),
            (sheetHeight * zoom).toFloat(),
            0f,
            0f,
            sheetWidth / 2f,
            sheetHeight / 2f
        )
    }

    private fun drawGrid(batch: Batch, parentAlpha: Float, left: Float, bottom: Float) {
        batch.setColor(1f, 1f, 1f, 0.16f * parentAlpha)
        for (x in TILE_SIZE until sheetWidth step TILE_SIZE) {
            batch.draw(
                whiteTexture,
                left + (x * zoom).toFloat(),
                bottom,
                1f,
                (sheetHeight * zoom).toFloat()
            )
        }
        for (y in TILE_SIZE until sheetHeight step TILE_SIZE) {
            batch.draw(
                whiteTexture,
                left,
                bottom + (y * zoom).toFloat(),
                (sheetWidth * zoom).toFloat(),
                1f
            )
        }

        batch.setColor(1f, 1f, 1f, 0.45f * parentAlpha)
        val localRight = left + (sheetWidth * zoom).toFloat()
        val localTop = bottom + (sheetHeight * zoom).toFloat()
        batch.draw(whiteTexture, left, bottom, localRight - left, 1f)
        batch.draw(whiteTexture, left, localTop - 1f, localRight - left, 1f)
        batch.draw(whiteTexture, left, bottom, 1f, localTop - bottom)
        batch.draw(whiteTexture, localRight - 1f, bottom, 1f, localTop - bottom)
    }

    private fun drawPreview(batch: Batch, parentAlpha: Float, left: Float, bottom: Float) {
        if (preview.isEmpty()) return
        val red = (color ushr 24 and 0xff) / 255f
        val green = (color ushr 16 and 0xff) / 255f
        val blue = (color ushr 8 and 0xff) / 255f
        val alpha = (color and 0xff) / 255f
        batch.setColor(red, green, blue, max(alpha, 0.6f) * parentAlpha)
        for (pixel in preview) {
            batch.draw(
                whiteTexture,
                left + (pixel.x * zoom).toFloat(),
                bottom + ((sheetHeight - 1 - pixel.y) * zoom).toFloat(),
                zoom.toFloat(),
                zoom.toFloat()
            )
        }
    }

    private fun drawSelection(batch: Batch, parentAlpha: Float, left: Float, bottom: Float) {
        val selection = currentSelection() ?: return
        val screenLeft = left + (selection.left * zoom).toFloat()
        val screenBottom = bottom + ((sheetHeight - selection.bottom - selection.height) * zoom).toFloat()
        val screenWidth = (selection.width * zoom).toFloat()
        val screenHeight = (selection.height * zoom).toFloat()
        batch.setColor(1f, 0.88f, 0.25f, 0.95f * parentAlpha)
        batch.draw(whiteTexture, screenLeft, screenBottom, screenWidth, 1f)
        batch.draw(whiteTexture, screenLeft, screenBottom + screenHeight - 1f, screenWidth, 1f)
        batch.draw(whiteTexture, screenLeft, screenBottom, 1f, screenHeight)
        batch.draw(whiteTexture, screenLeft + screenWidth - 1f, screenBottom, 1f, screenHeight)
    }

    private fun drawPastePreview(batch: Batch, parentAlpha: Float, left: Float, bottom: Float) {
        if (!pasteMode) return
        val image = clipboardTexture ?: return
        val origin = pasteOrigin ?: return
        batch.setColor(1f, 1f, 1f, 0.72f * parentAlpha)
        batch.draw(
            image,
            left + (origin.x * zoom).toFloat(),
            bottom + ((sheetHeight - origin.y - (clipboard?.height ?: 0)) * zoom).toFloat(),
            ((clipboard?.width ?: 0) * zoom).toFloat(),
            ((clipboard?.height ?: 0) * zoom).toFloat()
        )
    }

    private fun drawHover(batch: Batch, parentAlpha: Float, left: Float, bottom: Float) {
        val pixel = hoveredPixel ?: return
        val pixelLeft = left + (pixel.x * zoom).toFloat()
        val pixelBottom = bottom + ((sheetHeight - 1 - pixel.y) * zoom).toFloat()
        val thickness = min(1f, zoom / 4f)
        val inset = thickness / 2f
        val size = zoom - thickness

        batch.setColor(1f, 1f, 1f, 0.9f * parentAlpha)
        batch.draw(whiteTexture, pixelLeft + inset, pixelBottom + inset, size, thickness)
        batch.draw(whiteTexture, pixelLeft + inset, pixelBottom + zoom - inset - thickness, size, thickness)
        batch.draw(whiteTexture, pixelLeft + inset, pixelBottom + inset, thickness, size)
        batch.draw(whiteTexture, pixelLeft + zoom - inset - thickness, pixelBottom + inset, thickness, size)
    }

    private fun pixelAt(x: Float, y: Float): Pixel? {
        if (x < originX || y < originY) return null
        val pixelX = ((x - originX) / zoom).toInt()
        val pixelYFromBottom = ((y - originY) / zoom).toInt()
        if (pixelX !in 0 until sheetWidth || pixelYFromBottom !in 0 until sheetHeight) return null
        return Pixel(pixelX, sheetHeight - 1 - pixelYFromBottom)
    }

    private fun updateHoveredPixel(x: Float, y: Float) = updateHoveredPixel(pixelAt(x, y))

    private fun updateHoveredPixel(pixel: Pixel?) {
        if (hoveredPixel == pixel) return
        hoveredPixel = pixel
        if (pasteMode) pasteOrigin = pixel
        onPixelHovered(pixel?.x, pixel?.y)
    }

    private fun pixelAtClamped(x: Float, y: Float): Pixel? {
        if (sheetWidth == 0 || sheetHeight == 0) return null
        val pixelX = ((x - originX) / zoom).toInt().coerceIn(0, sheetWidth - 1)
        val pixelYFromBottom = ((y - originY) / zoom).toInt().coerceIn(0, sheetHeight - 1)
        return Pixel(pixelX, sheetHeight - 1 - pixelYFromBottom)
    }

    private fun setPixel(x: Int, y: Int, pixelColor: Int) {
        if (writePixel(x, y, pixelColor)) upload(notifyPalette = false)
    }

    private fun writePixel(x: Int, y: Int, pixelColor: Int): Boolean {
        if (x in 0 until sheetWidth && y in 0 until sheetHeight) {
            require(pixelColor == Colors.TRANSPARENT || pixelColor in allowedColors) {
                "Color is not in the active palette"
            }
            if (pixmap.getPixel(x, y) == pixelColor) return false
            pixmap.drawPixel(x, y, pixelColor)
            return true
        }
        return false
    }

    private fun paintLine(x0: Int, y0: Int, x1: Int, y1: Int) {
        var changed = false
        for (pixel in linePoints(x0, y0, x1, y1)) {
            changed = writePixel(pixel.x, pixel.y, color) || changed
        }
        if (changed) upload(notifyPalette = false)
    }

    private fun floodFill(startX: Int, startY: Int, newColor: Int) {
        require(newColor == Colors.TRANSPARENT || newColor in allowedColors) {
            "Color is not in the active palette"
        }
        val target = pixmap.getPixel(startX, startY)
        if (target == newColor) return

        val before = snapshot()
        val queue = ArrayDeque<Int>()
        queue.addLast(startY * sheetWidth + startX)
        while (queue.isNotEmpty()) {
            val index = queue.removeFirst()
            val x = index % sheetWidth
            val y = index / sheetWidth
            if (pixmap.getPixel(x, y) != target) continue
            pixmap.drawPixel(x, y, newColor)
            if (x > 0) queue.addLast(index - 1)
            if (x < sheetWidth - 1) queue.addLast(index + 1)
            if (y > 0) queue.addLast(index - sheetWidth)
            if (y < sheetHeight - 1) queue.addLast(index + sheetWidth)
        }
        recordHistory(before)
        upload()
    }

    private fun updatePreview(x: Int, y: Int) {
        preview.clear()
        when (tool) {
            Tool.LINE -> linePoints(dragStartX, dragStartY, x, y).forEach(::addPreview)
            Tool.CIRCLE -> {
                val radius = hypot(
                    (x - dragStartX).toDouble(),
                    (y - dragStartY).toDouble()
                ).roundToInt()
                circlePoints(dragStartX, dragStartY, radius).forEach(::addPreview)
            }
            else -> Unit
        }
    }

    private fun addPreview(pixel: Pixel) {
        if (pixel.x in 0 until sheetWidth && pixel.y in 0 until sheetHeight) {
            preview.add(pixel)
        }
    }

    private fun commitPreview() {
        if (preview.isEmpty()) return
        val before = snapshot()
        var changed = false
        for (pixel in preview) {
            changed = writePixel(pixel.x, pixel.y, color) || changed
        }
        if (changed) {
            recordHistory(before)
            upload()
        }
    }

    private fun upload(notifyPalette: Boolean = true) {
        texture.draw(pixmap, 0, 0)
        isDirty = true
        if (notifyPalette) onPixelsChanged()
    }

    private fun currentSelection(): Selection? {
        val start = selectionStart ?: return null
        val end = selectionEnd ?: return null
        val left = min(start.x, end.x)
        val bottom = min(start.y, end.y)
        return Selection(left, bottom, abs(start.x - end.x) + 1, abs(start.y - end.y) + 1)
    }

    private fun copySelection() {
        val selection = currentSelection() ?: return
        val pixels = IntArray(selection.width * selection.height)
        val copiedPixmap = Pixmap(selection.width, selection.height, Pixmap.Format.RGBA8888)
        copiedPixmap.setBlending(Pixmap.Blending.None)
        for (y in 0 until selection.height) {
            for (x in 0 until selection.width) {
                val color = pixmap.getPixel(selection.left + x, selection.bottom + y)
                pixels[y * selection.width + x] = color
                copiedPixmap.drawPixel(x, y, color)
            }
        }
        clipboardTexture?.dispose()
        clipboardTexture = Texture(copiedPixmap).apply {
            setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
        }
        copiedPixmap.dispose()
        clipboard = Clipboard(selection.width, selection.height, pixels)
    }

    private fun cutSelection() {
        val selection = currentSelection() ?: return
        copySelection()
        deleteSelection()
    }

    private fun deleteSelection() {
        val selection = currentSelection() ?: return
        performEdit {
            for (y in 0 until selection.height) {
                for (x in 0 until selection.width) {
                    writePixel(selection.left + x, selection.bottom + y, Colors.TRANSPARENT)
                }
            }
        }
        selectionStart = null
        selectionEnd = null
    }

    private fun pasteSelection() {
        val copied = clipboard ?: return
        val origin = pasteOrigin ?: hoveredPixel ?: return
        performEdit {
            for (y in 0 until copied.height) {
                for (x in 0 until copied.width) {
                    writePixel(origin.x + x, origin.y + y, copied.pixels[y * copied.width + x])
                }
            }
        }
        selectionStart = null
        selectionEnd = null
    }

    private fun performEdit(edit: () -> Unit) {
        val before = snapshot()
        edit()
        if (!before.contentEquals(snapshot())) {
            recordHistory(before)
            upload()
        }
    }

    private fun snapshot(): IntArray {
        val pixels = IntArray(sheetWidth * sheetHeight)
        for (y in 0 until sheetHeight) {
            for (x in 0 until sheetWidth) {
                pixels[y * sheetWidth + x] = pixmap.getPixel(x, y)
            }
        }
        return pixels
    }

    private fun recordHistory(before: IntArray) {
        if (before.contentEquals(snapshot())) return
        undoHistory.addLast(before)
        while (undoHistory.size > MAX_HISTORY) undoHistory.removeFirst()
        redoHistory.clear()
    }

    private fun undo() {
        if (undoHistory.isEmpty()) return
        redoHistory.addLast(snapshot())
        restore(undoHistory.removeLast())
    }

    private fun redo() {
        if (redoHistory.isEmpty()) return
        undoHistory.addLast(snapshot())
        while (undoHistory.size > MAX_HISTORY) undoHistory.removeFirst()
        restore(redoHistory.removeLast())
    }

    private fun restore(pixels: IntArray) {
        for (y in 0 until sheetHeight) {
            for (x in 0 until sheetWidth) {
                pixmap.drawPixel(x, y, pixels[y * sheetWidth + x])
            }
        }
        upload()
    }

    private fun zoomAt(x: Float, y: Float, direction: Int) {
        val oldZoom = zoom
        val newZoom = (zoom + direction).coerceIn(1, MAX_ZOOM)
        if (newZoom == oldZoom) return

        val pixelX = (x - originX) / oldZoom
        val pixelY = (y - originY) / oldZoom
        zoom = newZoom
        originX = (x - pixelX * newZoom).roundToInt()
        originY = (y - pixelY * newZoom).roundToInt()
        userAdjustedView = true
        onZoomChanged(zoom)
    }

    private fun linePoints(x0: Int, y0: Int, x1: Int, y1: Int): List<Pixel> {
        val points = ArrayList<Pixel>()
        var x = x0
        var y = y0
        val dx = abs(x1 - x0)
        val sx = if (x0 < x1) 1 else -1
        val dy = -abs(y1 - y0)
        val sy = if (y0 < y1) 1 else -1
        var error = dx + dy
        while (true) {
            points.add(Pixel(x, y))
            if (x == x1 && y == y1) break
            val doubled = 2 * error
            if (doubled >= dy) {
                error += dy
                x += sx
            }
            if (doubled <= dx) {
                error += dx
                y += sy
            }
        }
        return points
    }

    private fun circlePoints(centerX: Int, centerY: Int, radius: Int): List<Pixel> {
        if (radius <= 0) return listOf(Pixel(centerX, centerY))
        val points = LinkedHashSet<Pixel>()
        var x = radius
        var y = 0
        var error = 0
        while (x >= y) {
            points.add(Pixel(centerX + x, centerY + y))
            points.add(Pixel(centerX + y, centerY + x))
            points.add(Pixel(centerX - y, centerY + x))
            points.add(Pixel(centerX - x, centerY + y))
            points.add(Pixel(centerX - x, centerY - y))
            points.add(Pixel(centerX - y, centerY - x))
            points.add(Pixel(centerX + y, centerY - x))
            points.add(Pixel(centerX + x, centerY - y))
            y++
            if (error <= 0) error += 2 * y + 1
            if (error > 0) {
                x--
                error -= 2 * x + 1
            }
        }
        return points.toList()
    }

    private companion object {
        const val TILE_SIZE = 8
        const val MAX_ZOOM = 64
        const val MAX_HISTORY = 10

        fun createWhiteTexture(): Texture {
            val pixmap = Pixmap(1, 1, Pixmap.Format.RGBA8888)
            pixmap.drawPixel(0, 0, 0xFFFFFFFF.toInt())
            val texture = Texture(pixmap)
            pixmap.dispose()
            return texture
        }

        fun createCheckerboardTexture(): Texture {
            val pixmap = Pixmap(2, 2, Pixmap.Format.RGBA8888)
            pixmap.drawPixel(0, 0, 0xFFFFFFFF.toInt())
            pixmap.drawPixel(1, 1, 0xFFFFFFFF.toInt())
            val texture = Texture(pixmap).apply {
                setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
                setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat)
            }
            pixmap.dispose()
            return texture
        }
    }
}

/** A small colour button used by the sheet palette. */
class ColorSwatch(
    val color: Int,
    private val pixel: Texture,
    private val onSelect: (Int) -> Unit
) : Actor() {
    var selected = false

    init {
        addListener(object : ClickListener(Input.Buttons.LEFT) {
            override fun clicked(event: InputEvent?, x: Float, y: Float) {
                onSelect(color)
            }
        })
    }

    override fun draw(batch: Batch, parentAlpha: Float) {
        val red = (color ushr 24 and 0xff) / 255f
        val green = (color ushr 16 and 0xff) / 255f
        val blue = (color ushr 8 and 0xff) / 255f
        val alpha = (color and 0xff) / 255f

        if (alpha <= 0f) {
            batch.setColor(0.28f, 0.29f, 0.33f, parentAlpha)
            batch.draw(pixel, x, y, width, height)
            batch.setColor(0.42f, 0.43f, 0.48f, parentAlpha)
            val cell = width / 2f
            batch.draw(pixel, x, y, cell, cell)
            batch.draw(pixel, x + cell, y + cell, cell, cell)
        } else {
            batch.setColor(red, green, blue, alpha * parentAlpha)
            batch.draw(pixel, x, y, width, height)
        }

        if (selected) {
            batch.setColor(1f, 1f, 1f, parentAlpha)
            val thickness = 2f
            batch.draw(pixel, x, y, width, thickness)
            batch.draw(pixel, x, y + height - thickness, width, thickness)
            batch.draw(pixel, x, y, thickness, height)
            batch.draw(pixel, x + width - thickness, y, thickness, height)
        }
        batch.setColor(1f, 1f, 1f, 1f)
    }
}
