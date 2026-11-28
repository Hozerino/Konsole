package ide.sections.api

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener
import com.badlogic.gdx.scenes.scene2d.ui.Cell
import com.badlogic.gdx.scenes.scene2d.ui.SelectBox
import com.badlogic.gdx.scenes.scene2d.utils.Drawable
import com.kotcrab.vis.ui.VisUI
import com.kotcrab.vis.ui.widget.VisLabel
import com.kotcrab.vis.ui.widget.VisScrollPane
import com.kotcrab.vis.ui.widget.VisTable
import com.kotcrab.vis.ui.widget.VisTextArea
import com.kotcrab.vis.ui.widget.VisTextButton
import com.kotcrab.vis.ui.widget.VisTextField

private data class ApiEntry(
    val category: String,
    val name: String,
    val signature: String,
    val description: String,
    val example: String
)

class ApiSection(
    private val onInsertExample: (String) -> Unit,
    panelDrawable: (String, String) -> Drawable,
    applyDarkTextStyle: (VisTextArea) -> Unit
) : VisTable() {
    private lateinit var navigationCell: Cell<VisTable>

    init {
        background(panelDrawable("151B23", "354354"))
        pad(8f)

        val entries = listOf(
            ApiEntry("Game", "Game", "interface Game", "Implement this interface to define the game. Initialize once, update game state at 60 updates per second, then draw each rendered frame.", "class MyGame : Game {\n    override fun initialize(graphics: Graphics) {}\n    override fun update(input: Input) {}\n    override fun draw(graphics: Graphics) {}\n}"),
            ApiEntry("Game", "initialize", "fun initialize(graphics: Graphics)", "Called once before the game loop. Use it to prepare state or keep the Graphics reference if needed.", "override fun initialize(graphics: Graphics) {\n}"),
            ApiEntry("Game", "update", "fun update(input: Input)", "Called at a fixed 60 updates per second. Read buttons and update game state here; draw in draw().", "override fun update(input: Input) {\n    if (input.isPressed(Button.A)) {\n        // Update the game state\n    }\n}"),
            ApiEntry("Game", "draw", "fun draw(graphics: Graphics)", "Called every rendered frame. Draw the current game state through Graphics.", "override fun draw(graphics: Graphics) {\n    graphics.cls(Colors.BLACK)\n}"),
            ApiEntry("Graphics", "cls", "fun cls(color: Int)", "Fill the entire screen with a color. Colors are RGBA8888 integers; use Colors constants or Colors.rgb/rgba.", "graphics.cls(Colors.BLACK)"),
            ApiEntry("Graphics", "dot", "fun dot(x: Int, y: Int, color: Int)", "Draw one pixel. Screen coordinates start at the bottom-left; out-of-bounds pixels are clipped.", "graphics.dot(10, 12, Colors.WHITE)"),
            ApiEntry("Graphics", "line", "fun line(x0: Int, y0: Int, x1: Int, y1: Int, color: Int)", "Draw a one-pixel-wide line between two inclusive endpoints.", "graphics.line(2, 2, 20, 14, Colors.YELLOW)"),
            ApiEntry("Graphics", "circle", "fun circle(x: Int, y: Int, radius: Int, color: Int)", "Draw a filled circle centered at (x, y). Negative radius draws nothing. There is also a Float-radius overload.", "graphics.circle(32, 32, 10, Colors.BLUE)"),
            ApiEntry("Graphics", "rect", "fun rect(x1: Int, y1: Int, x2: Int, y2: Int, color: Int)", "Draw a filled rectangle. Both corners are inclusive, and coordinates can be supplied in either order.", "graphics.rect(4, 4, 20, 14, Colors.GREEN)"),
            ApiEntry("Graphics", "rect outline/fill", "fun rect(x1: Int, y1: Int, x2: Int, y2: Int, outline: Int, fill: Int?)", "Draw a rectangle with an outline and optional fill. Pass null for an outline-only rectangle.", "graphics.rect(4, 4, 20, 14, Colors.WHITE, fill = Colors.BLUE)"),
            ApiEntry("Graphics", "fillRect", "fun fillRect(x1: Int, y1: Int, x2: Int, y2: Int, color: Int)", "Draw a filled rectangle with inclusive corners.", "graphics.fillRect(0, 0, 63, 8, Colors.DARK_GRAY)"),
            ApiEntry("Graphics", "spr", "fun spr(sourceX, sourceY, x, y, width = 8, height = 8, flipX = false, flipY = false)", "Draw a pixel-sized region from the sheet. Source coordinates start at the sheet's top-left; destination coordinates start at the screen's bottom-left. Transparent pixels do not overwrite the screen.", "graphics.spr(sourceX = 0, sourceY = 0, x = 20, y = 20)"),
            ApiEntry("Graphics", "sprTile", "fun sprTile(tileX, tileY, x, y, width = 1, height = 1, flipX = false, flipY = false)", "Draw one or more 8x8 tiles. Tile coordinates start at the sheet's top-left; width and height are tile counts.", "graphics.sprTile(tileX = 1, tileY = 0, x = 20, y = 20, flipX = true)"),
            ApiEntry("Input", "Button", "enum class Button", "Available abstract console buttons: UP, DOWN, LEFT, RIGHT, A, and B.", "if (input.isPressed(Button.LEFT)) {\n    playerX--\n}"),
            ApiEntry("Input", "isPressed", "fun isPressed(button: Button): Boolean", "Returns whether the button is currently held during this update. Check it from update(input).", "if (input.isPressed(Button.A)) {\n    jump()\n}"),
            ApiEntry("Colors", "rgb", "fun rgb(red: Int, green: Int, blue: Int): Int", "Create an opaque RGBA8888 color. Each channel is clamped to 0..255.", "val sky = Colors.rgb(90, 160, 220)"),
            ApiEntry("Colors", "rgba", "fun rgba(red: Int, green: Int, blue: Int, alpha: Int = 255): Int", "Create an RGBA8888 color with optional alpha. Each channel is clamped to 0..255.", "val glass = Colors.rgba(90, 160, 220, 128)"),
            ApiEntry("Colors", "Color constants", "Colors.BLACK, WHITE, RED, GREEN, BLUE, ...", "Common colors plus TRANSPARENT and the 16-color PICO8_PALETTE list are available from Colors.", "graphics.cls(Colors.BLACK)\nval picoColors = Colors.PICO8_PALETTE"),
            ApiEntry("Sprites", "Coordinates", "8x8 tiles; sheet origin top-left", "The starter sheet is 512x512 pixels: 64 columns by 64 rows of 8x8 tiles. Screen coordinates use a bottom-left origin, while sprite-sheet coordinates use top-left.", "graphics.sprTile(tileX = 0, tileY = 0, x = 8, y = 8)")
        )
        val categories = listOf("All") + entries.map { it.category }.distinct()

        val categorySelect = SelectBox<String>(VisUI.getSkin())
        categorySelect.setItems(*categories.toTypedArray())
        val searchField = VisTextField("").apply { messageText = "Search API..." }

        val entryList = VisTable()
        val listScroll = VisScrollPane(entryList).apply {
            setFadeScrollBars(false)
            setScrollbarsVisible(true)
            setScrollingDisabled(true, false)
        }
        val detailTitle = VisLabel("")
        val detailSignature = VisLabel("").apply { color = Color.valueOf("8AB4F8") }
        val detailDescription = VisLabel("").apply { setWrap(true) }
        val exampleArea = VisTextArea("").apply {
            isDisabled = true
            setPrefRows(6f)
        }
        applyDarkTextStyle(exampleArea)
        val insertButton = VisTextButton("Insert example into Code")
        val details = VisTable()
        details.background(panelDrawable("111820", "354354"))
        details.pad(12f)
        details.top().left()
        details.add(detailTitle).left().growX().padBottom(6f).row()
        details.add(detailSignature).left().growX().padBottom(10f).row()
        details.add(detailDescription).left().growX().padBottom(12f).row()
        details.add(VisLabel("Example")).left().padBottom(4f).row()
        details.add(exampleArea).growX().height(150f).padBottom(8f).row()
        details.add(insertButton).left()
        var currentExample = ""
        insertButton.addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) {
                if (currentExample.isNotEmpty()) onInsertExample(currentExample)
            }
        })

        fun showEntry(entry: ApiEntry) {
            detailTitle.setText(entry.name)
            detailSignature.setText(entry.signature)
            detailDescription.setText(entry.description)
            exampleArea.text = entry.example
            currentExample = entry.example
        }

        fun refreshEntries() {
            val query = searchField.text.trim()
            val category = categorySelect.selected
            val filtered = entries.filter { entry ->
                (category == "All" || entry.category == category) &&
                    (query.isEmpty() || listOf(entry.category, entry.name, entry.signature, entry.description)
                        .any { it.contains(query, ignoreCase = true) })
            }
            entryList.clearChildren()
            val sections = filtered.groupBy { it.category }
            sections.forEach { (section, sectionEntries) ->
                if (category == "All") {
                    val sectionHeader = VisTable()
                    val sectionColor = when (section) {
                        "Game" -> Color.valueOf("E6B566")
                        "Graphics" -> Color.valueOf("79B8D1")
                        "Input" -> Color.valueOf("A8C77B")
                        "Colors" -> Color.valueOf("D998C3")
                        else -> Color.valueOf("A9B6C5")
                    }
                    sectionHeader.add(VisLabel(section.uppercase()).apply {
                        color = sectionColor
                    }).left().padRight(6f)
                    entryList.add(sectionHeader).growX().padTop(8f).padBottom(4f).row()
                }
                sectionEntries.forEach { entry ->
                    val button = VisTextButton(entry.name)
                    button.addListener(object : ChangeListener() {
                        override fun changed(event: ChangeEvent?, actor: Actor?) {
                            showEntry(entry)
                        }
                    })
                    entryList.add(button).growX().padBottom(3f).row()
                }
            }
            if (filtered.isEmpty()) {
                entryList.add(VisLabel("No matching API entries")).left().pad(8f)
                detailTitle.setText("No results")
                detailSignature.setText("")
                detailDescription.setText("Try another search or choose a different category.")
                exampleArea.text = ""
                currentExample = ""
            } else {
                showEntry(filtered.first())
            }
        }
        searchField.addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) = refreshEntries()
        })
        categorySelect.addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) = refreshEntries()
        })
        refreshEntries()

        val navigation = VisTable()
        navigation.background(panelDrawable("111820", "354354"))
        navigation.pad(8f)
        navigation.add(categorySelect).growX().padBottom(6f).row()
        navigation.add(searchField).growX().padBottom(8f).row()
        navigation.add(listScroll).grow().minHeight(0f)

        val body = VisTable()
        navigationCell = body.add(navigation).width(navigationWidth(Gdx.graphics.width)).growY().padRight(8f)
        body.add(details).grow().minWidth(0f)
        add(body).grow().minWidth(0f).minHeight(0f)
    }

    fun resizeForWidth(screenWidth: Int) {
        if (!::navigationCell.isInitialized) return
        navigationCell.width(navigationWidth(screenWidth))
        invalidateHierarchy()
    }

    private fun navigationWidth(screenWidth: Int): Float =
        minOf(230f, maxOf(150f, screenWidth * 0.24f))
}
