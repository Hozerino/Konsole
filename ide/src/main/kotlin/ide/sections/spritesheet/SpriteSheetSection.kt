package ide.sections.spritesheet

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.files.FileHandle
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.ui.ButtonGroup
import com.badlogic.gdx.scenes.scene2d.ui.Cell
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener
import com.badlogic.gdx.scenes.scene2d.utils.Drawable
import com.kotcrab.vis.ui.widget.VisLabel
import com.kotcrab.vis.ui.widget.VisScrollPane
import com.kotcrab.vis.ui.widget.VisTable
import com.kotcrab.vis.ui.widget.VisTextButton
import com.kotcrab.vis.ui.widget.VisTextField
import ide.PaletteStore
import ide.SpriteSheetEditor
import konsole.Colors
import java.nio.file.Path
import java.util.Locale

class SpriteSheetSection(
    sheetFile: FileHandle,
    private val palettePath: Path,
    private val panelDrawable: (String, String) -> Drawable,
    private val onStatus: (String) -> Unit,
    private val onOutput: (String) -> Unit
) : VisTable() {
    data class SaveResult(
        val sheetError: Exception?,
        val paletteError: Exception?,
        val sheetSaved: Boolean
    )

    private val zoomLabel = VisLabel("Zoom 1x")
    private val spriteInfoLabel = VisLabel("Pixel X: - Y: - | Tile X: - Y: -").apply { setEllipsis(true) }
    private lateinit var paletteInfoLabel: VisLabel
    private lateinit var removePaletteColorButton: VisTextButton
    private lateinit var paletteGrid: VisTable
    private val swatches = mutableListOf<ColorSwatch>()
    private val paletteColors = mutableListOf<Int>()
    private val palettePixel = createUiPixel()
    private var paletteDirty = false
    private val editor = SpriteSheetEditor(
        sheetFile,
        onZoomChanged = { zoom -> zoomLabel.setText("Zoom ${zoom}x") },
        onPixelHovered = { pixelX, pixelY ->
            spriteInfoLabel.setText(
                if (pixelX == null || pixelY == null) {
                    "Pixel X: - Y: - | Tile X: - Y: -"
                } else {
                    "Pixel X: $pixelX Y: $pixelY | Tile X: ${pixelX / 8} Y: ${pixelY / 8}"
                }
            )
        },
        onPixelsChanged = ::updatePaletteInfo
    )
    private lateinit var palettePanelCell: Cell<VisTable>

    val hasUnsavedChanges: Boolean
        get() = editor.isDirty || paletteDirty

    init {
        val palette = PaletteStore.load(palettePath, editor.usedColors())
        paletteColors.addAll(palette.colors)
        paletteDirty = palette.needsSave
        editor.setAllowedColors(paletteColors)
        editor.color = paletteColors.firstOrNull() ?: Colors.BLACK
        if (palette.addedSheetColors > 0) {
            onOutput("Added ${palette.addedSheetColors} existing spritesheet color(s) to the palette.\n")
        }

        background(panelDrawable("151B23", "354354"))
        pad(8f)
        val tools = buildTools()
        val body = VisTable()
        body.background(panelDrawable("151B23", "354354"))
        body.pad(8f)
        val canvasViewport = VisTable()
        canvasViewport.setClip(true)
        canvasViewport.add(editor).grow().minWidth(0f).minHeight(0f)
        body.add(canvasViewport).grow().padRight(10f).minWidth(0f).minHeight(0f)
        palettePanelCell = body.add(buildPalettePanel()).width(palettePanelWidth(Gdx.graphics.width)).growY()

        add(tools).growX().height(tools.prefHeight).row()
        add(body).grow().padTop(6f).minWidth(0f).minHeight(0f)
        tools.toFront()
    }

    fun resizeForWidth(screenWidth: Int) {
        if (::palettePanelCell.isInitialized) {
            palettePanelCell.width(palettePanelWidth(screenWidth))
            invalidateHierarchy()
        }
    }

    fun saveAssets(): SaveResult {
        val sheetError = editor.save()
        var paletteError: Exception? = null
        if (paletteDirty) {
            try {
                PaletteStore.save(palettePath, paletteColors)
                paletteDirty = false
            } catch (error: Exception) {
                paletteError = error
            }
        }
        return SaveResult(sheetError, paletteError, sheetError == null)
    }

    fun exportTo(file: FileHandle): Exception? = editor.exportTo(file)

    fun dispose() {
        editor.dispose()
        palettePixel.dispose()
    }

    private fun buildTools(): VisTable {
        val tools = VisTable()
        tools.background(panelDrawable("1B2430", "354354"))
        tools.pad(6f)
        tools.left()
        val toolGroup = ButtonGroup<VisTextButton>()
        toolGroup.setMinCheckCount(1)
        toolGroup.setMaxCheckCount(1)

        fun addTool(label: String, tool: SpriteSheetEditor.Tool) {
            val button = VisTextButton(label, "toggle")
            toolGroup.add(button)
            button.addListener(object : ChangeListener() {
                override fun changed(event: ChangeEvent?, actor: Actor?) {
                    if (button.isChecked) editor.tool = tool
                }
            })
            tools.add(button).padRight(4f)
        }

        addTool("Pencil", SpriteSheetEditor.Tool.PENCIL)
        addTool("Fill", SpriteSheetEditor.Tool.FILL)
        addTool("Line", SpriteSheetEditor.Tool.LINE)
        tools.row()
        addTool("Circle", SpriteSheetEditor.Tool.CIRCLE)
        addTool("Select", SpriteSheetEditor.Tool.SELECT)

        val fitButton = VisTextButton("Fit")
        fitButton.addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) {
                editor.fitToView()
            }
        })
        tools.add(fitButton).padLeft(8f)
        tools.row()
        tools.add(zoomLabel).left().padTop(4f)
        tools.add(spriteInfoLabel).left().padLeft(8f).padTop(4f)
        return tools
    }

    private fun buildPalettePanel(): VisTable {
        val panel = VisTable()
        panel.background(panelDrawable("111820", "354354"))
        panel.pad(8f)
        panel.top()
        panel.add(VisLabel("Palette")).left().padBottom(6f).row()

        paletteGrid = VisTable()
        refreshPaletteGrid()

        val scroll = VisScrollPane(paletteGrid).apply {
            setFadeScrollBars(false)
            setScrollbarsVisible(true)
            setScrollingDisabled(true, false)
        }

        val colorInput = VisTextField("")
        val addButton = VisTextButton("Add")
        addButton.addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) {
                val color = PaletteStore.parseColor(colorInput.text)
                if (color == null) {
                    onStatus("Enter a color as RRGGBB or RRGGBBAA")
                    return
                }
                if (paletteColors.contains(color)) {
                    onStatus("That color is already in the palette")
                    return
                }
                paletteColors.add(color)
                paletteDirty = true
                editor.setAllowedColors(paletteColors)
                refreshPaletteGrid()
                selectColor(color)
                colorInput.text = ""
            }
        })
        removePaletteColorButton = VisTextButton("Remove selected")
        removePaletteColorButton.addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) {
                val color = editor.color
                if (paletteColors.size <= 1 || color !in paletteColors) {
                    onStatus("Select a palette color to remove; keep at least one")
                    return
                }
                if (color in editor.usedColors()) {
                    onStatus("Recolor the selected color's pixels before removing it")
                    return
                }
                paletteColors.remove(color)
                paletteDirty = true
                editor.setAllowedColors(paletteColors)
                refreshPaletteGrid()
                selectColor(paletteColors.first())
            }
        })

        panel.add(scroll).grow().row()
        panel.add(colorInput).growX().padTop(6f).row()
        panel.add(addButton).growX().padTop(4f).row()
        panel.add(removePaletteColorButton).growX().padTop(4f).row()
        paletteInfoLabel = VisLabel("").apply { setWrap(true) }
        panel.add(paletteInfoLabel).growX().left().padTop(4f).row()
        panel.add(VisLabel("Add RRGGBB or RRGGBBAA").apply { setWrap(true) }).left().growX().padTop(4f).row()
        panel.add(
            VisLabel("Wheel: zoom\nSpace + drag: pan\nCtrl+Z/Y: undo/redo\nCtrl+X/C/V: cut/copy/paste")
                .apply { setWrap(true) }
        ).left().growX().padTop(8f)

        selectColor(editor.color)
        return panel
    }

    private fun refreshPaletteGrid() {
        swatches.clear()
        paletteGrid.clearChildren()
        paletteColors.forEachIndexed { index, color ->
            val swatch = ColorSwatch(color, palettePixel, ::selectColor)
            swatches.add(swatch)
            paletteGrid.add(swatch).size(28f).pad(2f)
            if ((index + 1) % 4 == 0) paletteGrid.row()
        }
        val eraser = ColorSwatch(Colors.TRANSPARENT, palettePixel, ::selectColor)
        swatches.add(eraser)
        paletteGrid.add(eraser).size(28f).pad(2f)
    }

    private fun selectColor(color: Int) {
        editor.color = color
        swatches.forEach { swatch -> swatch.selected = swatch.color == color }
        updatePaletteInfo()
    }

    private fun updatePaletteInfo() {
        if (!::paletteInfoLabel.isInitialized || !::removePaletteColorButton.isInitialized) return
        val color = editor.color
        val pixelCount = editor.pixelCount(color)
        val colorName = "#${String.format(Locale.ROOT, "%08X", color)}"
        paletteInfoLabel.setText(
            when {
                color == Colors.TRANSPARENT -> "Eraser (not removable)"
                color !in paletteColors -> "Select a palette color to remove"
                pixelCount > 0 -> "$colorName: $pixelCount pixels; recolor them first"
                paletteColors.size <= 1 -> "$colorName: keep at least one paint color"
                else -> "$colorName: unused and removable"
            }
        )
        removePaletteColorButton.isDisabled =
            color == Colors.TRANSPARENT ||
                color !in paletteColors ||
                pixelCount > 0 ||
                paletteColors.size <= 1
    }

    private fun palettePanelWidth(screenWidth: Int): Float =
        minOf(180f, maxOf(120f, screenWidth * 0.26f))

    private fun createUiPixel(): Texture {
        val pixmap = Pixmap(1, 1, Pixmap.Format.RGBA8888)
        pixmap.drawPixel(0, 0, 0xFFFFFFFF.toInt())
        val texture = Texture(pixmap)
        pixmap.dispose()
        return texture
    }
}
