package ide.compose.application.model

import konsole.TileFlagsFormat
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TileMapEditorModelTest {
    @Test
    fun createsAProjectMapWithEmptyCells() {
        val root = Files.createTempDirectory("compose-tilemap-create")
        try {
            val path = root.resolve("tilemap.txt")
            val editor = TileMapEditorModel(path, 4, 3)

            assertEquals(4, editor.state.value.width)
            assertEquals(3, editor.state.value.height)
            assertTrue(Files.readString(path).contains("width=4"))
            assertEquals(-1, editor.tileAt(0, 0))
            assertFalse(editor.state.value.isDirty)
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun paintsCellsAndSavesTheMap() {
        val root = Files.createTempDirectory("compose-tilemap-paint")
        try {
            val path = root.resolve("tilemap.txt")
            val editor = TileMapEditorModel(path, 4, 4)
            editor.selectTool(TileMapTool.PENCIL)
            editor.selectTile(3)
            editor.fit(VIEW, VIEW)
            editor.beginStroke(xPoint(editor, 1), yPoint(editor, 1), VIEW, VIEW)
            editor.dragTo(xPoint(editor, 2), yPoint(editor, 1), VIEW, VIEW)
            editor.endStroke()

            assertEquals(3, editor.tileAt(1, 1))
            assertEquals(3, editor.tileAt(2, 1))
            assertTrue(editor.state.value.isDirty)

            editor.save()

            assertFalse(editor.state.value.isDirty)
            val reloaded = TileMapEditorModel(path, 4, 4)
            assertEquals(3, reloaded.tileAt(1, 1))
            assertEquals(3, reloaded.tileAt(2, 1))
            assertEquals(-1, reloaded.tileAt(0, 0))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun undoRedoAndEmptyTileChangeCells() {
        val root = Files.createTempDirectory("compose-tilemap-undo")
        try {
            val editor = TileMapEditorModel(root.resolve("tilemap.txt"), 4, 4)
            editor.selectTile(2)
            editor.fit(VIEW, VIEW)
            editor.beginStroke(xPoint(editor, 0), yPoint(editor, 0), VIEW, VIEW)
            editor.endStroke()
            assertEquals(2, editor.tileAt(0, 0))

            editor.undo()
            assertEquals(-1, editor.tileAt(0, 0))

            editor.redo()
            assertEquals(2, editor.tileAt(0, 0))

            editor.selectTile(konsole.TileMap.EMPTY)
            editor.beginStroke(xPoint(editor, 0), yPoint(editor, 0), VIEW, VIEW)
            editor.endStroke()
            assertEquals(-1, editor.tileAt(0, 0))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun selectedTileRangePaintsAsABrush() {
        val root = Files.createTempDirectory("compose-tilemap-brush")
        try {
            val editor = TileMapEditorModel(root.resolve("tilemap.txt"), 4, 4)
            editor.selectTileRange(left = 1, top = 1, width = 2, height = 2, sheetColumns = 4)
            editor.fit(VIEW, VIEW)
            editor.beginStroke(xPoint(editor, 0), yPoint(editor, 0), VIEW, VIEW)
            editor.endStroke()

            assertEquals(5, editor.tileAt(0, 0))
            assertEquals(6, editor.tileAt(1, 0))
            assertEquals(9, editor.tileAt(0, 1))
            assertEquals(10, editor.tileAt(1, 1))
            assertEquals(2, editor.state.value.selectedTileWidth)
            assertEquals(2, editor.state.value.selectedTileHeight)
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun rectangleToolPaintsAnInclusiveOutlineFromAnyDragDirection() {
        val root = Files.createTempDirectory("compose-tilemap-rectangle")
        try {
            val editor = TileMapEditorModel(root.resolve("tilemap.txt"), 4, 4)
            editor.selectTile(2)
            editor.fit(VIEW, VIEW)
            editor.selectTool(TileMapTool.RECTANGLE)
            editor.beginStroke(xPoint(editor, 3), yPoint(editor, 2), VIEW, VIEW)
            editor.dragTo(xPoint(editor, 0), yPoint(editor, 0), VIEW, VIEW)

            assertEquals(10, editor.state.value.preview.size)

            editor.endStroke()
            assertEquals(2, editor.tileAt(0, 0))
            assertEquals(2, editor.tileAt(0, 2))
            assertEquals(2, editor.tileAt(3, 0))
            assertEquals(2, editor.tileAt(3, 2))
            assertEquals(2, editor.tileAt(1, 0))
            assertEquals(-1, editor.tileAt(1, 1))
            assertTrue(editor.state.value.preview.isEmpty())
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun selectToolAndDeleteClearsSelectedCells() {
        val root = Files.createTempDirectory("compose-tilemap-selection")
        try {
            val editor = TileMapEditorModel(root.resolve("tilemap.txt"), 4, 4)
            editor.selectTile(2)
            editor.fit(VIEW, VIEW)
            editor.beginStroke(xPoint(editor, 1), yPoint(editor, 1), VIEW, VIEW)
            editor.endStroke()
            editor.selectTool(TileMapTool.SELECT)
            editor.beginStroke(xPoint(editor, 1), yPoint(editor, 1), VIEW, VIEW)
            editor.dragTo(xPoint(editor, 2), yPoint(editor, 2), VIEW, VIEW)
            editor.endStroke()
            editor.deleteSelection()

            assertEquals(-1, editor.tileAt(1, 1))
            assertEquals(-1, editor.tileAt(2, 2))
            assertEquals(-1, editor.tileAt(0, 0))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun resizingPreservesOverlappingCellsAndFillsNewCellsEmpty() {
        val root = Files.createTempDirectory("compose-tilemap-resize")
        try {
            val editor = TileMapEditorModel(root.resolve("tilemap.txt"), 2, 2)
            editor.selectTile(5)
            editor.fit(VIEW, VIEW)
            editor.beginStroke(xPoint(editor, 1), yPoint(editor, 0), VIEW, VIEW)
            editor.endStroke()

            editor.resize(3, 1)

            assertEquals(3, editor.state.value.width)
            assertEquals(1, editor.state.value.height)
            assertEquals(5, editor.tileAt(1, 0))
            assertEquals(-1, editor.tileAt(2, 0))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun flagOperationsUpdateTheSelectedTileAndPersist() {
        val root = Files.createTempDirectory("compose-flags")
        try {
            val map = root.resolve("tilemap.txt")
            val flags = root.resolve("tileflags.txt")
            val editor = TileMapEditorModel(
                mapPath = map,
                defaultWidth = 4,
                defaultHeight = 4,
                tileFlagsPath = flags,
            )

            assertTrue(editor.createFlag("SOLID", tileIndex = 1))
            assertTrue("SOLID" in editor.state.value.tileFlags.getValue(1))

            assertFalse("SOLID" in editor.state.value.tileFlags[0].orEmpty())
            editor.toggleFlag("SOLID", true, tileIndex = 0)
            assertEquals(2, editor.flagUsage("SOLID"))

            assertTrue(editor.renameFlag("SOLID", "WALL"))
            assertTrue("WALL" in editor.state.value.tileFlags.getValue(0))
            assertTrue("WALL" in editor.state.value.tileFlags.getValue(1))
            assertFalse("SOLID" in editor.state.value.flagNames)

            editor.saveFlags()
            val parsed = TileFlagsFormat.parse(Files.readString(flags))
            assertEquals(listOf("WALL"), parsed.names)
            assertEquals(setOf("WALL"), parsed.tiles[1])

            assertTrue(editor.deleteFlag("WALL"))
            assertTrue(editor.state.value.flagNames.isEmpty())
            assertTrue(editor.state.value.tileFlags.isEmpty())
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun brushFlipsPaintMirroredTilesAndCanBeUndone() {
        val root = Files.createTempDirectory("compose-tilemap-brush-flip")
        try {
            val editor = TileMapEditorModel(root.resolve("tilemap.txt"), 4, 3)
            editor.fit(VIEW, VIEW)
            editor.selectTile(7)

            editor.toggleBrushFlipX()
            assertTrue(editor.state.value.brushFlipX)
            assertFalse(editor.state.value.brushFlipY)
            paintCell(editor, 1, 1, tile = 7)

            assertEquals(7, editor.tileAt(1, 1))
            assertTrue(editor.flipXAt(1, 1))
            assertFalse(editor.flipYAt(1, 1))
            assertTrue(editor.state.value.isDirty)

            editor.toggleBrushFlipY()
            paintCell(editor, 2, 1, tile = 7)
            assertTrue(editor.flipXAt(2, 1))
            assertTrue(editor.flipYAt(2, 1))

            editor.undo()
            assertEquals(-1, editor.tileAt(2, 1))
            assertEquals(7, editor.tileAt(1, 1))
            assertTrue(editor.flipXAt(1, 1))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun flippingAMultiTileBrushMirrorsTheBlockAndEachTile() {
        val root = Files.createTempDirectory("compose-tilemap-brush-block")
        try {
            val editor = TileMapEditorModel(root.resolve("tilemap.txt"), 4, 4)
            editor.selectTileRange(left = 1, top = 1, width = 2, height = 1, sheetColumns = 4)
            editor.fit(VIEW, VIEW)
            editor.toggleBrushFlipX()
            editor.beginStroke(xPoint(editor, 0), yPoint(editor, 0), VIEW, VIEW)
            editor.endStroke()

            assertEquals(6, editor.tileAt(0, 0))
            assertEquals(5, editor.tileAt(1, 0))
            assertTrue(editor.flipXAt(0, 0))
            assertTrue(editor.flipXAt(1, 0))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun copyPastePreviewAndCutKeepFlips() {
        val root = Files.createTempDirectory("compose-tilemap-clipboard")
        try {
            val editor = TileMapEditorModel(root.resolve("tilemap.txt"), 5, 5)
            editor.fit(VIEW, VIEW)
            editor.selectTile(3)
            editor.toggleBrushFlipX()
            paintCell(editor, 0, 0, tile = 3)
            paintCell(editor, 1, 0, tile = 3)
            editor.toggleBrushFlipX()

            selectCells(editor, 0, 0, 1, 0)
            editor.copySelection()
            assertEquals("Selection copied", editor.state.value.status)

            editor.hoverAt(xPoint(editor, 2), yPoint(editor, 2), VIEW, VIEW)
            editor.startPaste()
            val preview = editor.pastePreview()
            assertTrue(preview != null)
            assertEquals(2, preview?.width)
            assertEquals(1, preview?.height)
            editor.hoverAt(xPoint(editor, 3), yPoint(editor, 3), VIEW, VIEW)
            assertEquals(3, editor.pastePreview()?.x)
            editor.beginStroke(xPoint(editor, 3), yPoint(editor, 3), VIEW, VIEW)
            editor.endStroke()

            assertEquals(3, editor.tileAt(3, 3))
            assertEquals(3, editor.tileAt(4, 3))
            assertTrue(editor.flipXAt(3, 3))
            assertTrue(editor.flipXAt(4, 3))
            assertTrue(editor.state.value.selection == null)
            assertEquals(null, editor.pastePreview())

            editor.undo()
            assertEquals(-1, editor.tileAt(3, 3))
            assertEquals(3, editor.tileAt(0, 0))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun deleteSelectionClearsCellFlips() {
        val root = Files.createTempDirectory("compose-tilemap-delete-flip")
        try {
            val editor = TileMapEditorModel(root.resolve("tilemap.txt"), 4, 4)
            editor.fit(VIEW, VIEW)
            editor.selectTile(2)
            editor.toggleBrushFlipY()
            paintCell(editor, 1, 1, tile = 2)
            assertTrue(editor.flipYAt(1, 1))

            selectCells(editor, 1, 1, 1, 1)
            editor.deleteSelection()

            assertEquals(-1, editor.tileAt(1, 1))
            assertFalse(editor.flipYAt(1, 1))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun screenOverlayMatchesTheGameScreenAndStaysInsideTheMap() {
        val root = Files.createTempDirectory("compose-tilemap-screen-frame")
        try {
            val editor = TileMapEditorModel(
                mapPath = root.resolve("tilemap.txt"),
                defaultWidth = 20,
                defaultHeight = 20,
                screenWidth = 64,
                screenHeight = 96,
            )

            val initial = editor.state.value
            assertEquals(64, initial.screenWidth)
            assertEquals(96, initial.screenHeight)
            assertEquals(8, initial.overlayWidth)
            assertEquals(12, initial.overlayHeight)
            assertFalse(initial.screenOverlayVisible)

            editor.setScreenOverlayVisible(true)
            editor.moveScreenOverlay(-5, -5)
            assertTrue(editor.state.value.screenOverlayVisible)
            assertEquals(0, editor.state.value.overlayX)
            assertEquals(0, editor.state.value.overlayY)

            editor.moveScreenOverlay(999, 999)
            assertEquals(12, editor.state.value.overlayX)
            assertEquals(8, editor.state.value.overlayY)
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    private fun selectCells(
        editor: TileMapEditorModel,
        left: Int,
        top: Int,
        right: Int,
        bottom: Int,
    ) {
        editor.selectTool(TileMapTool.SELECT)
        editor.beginStroke(xPoint(editor, left), yPoint(editor, top), VIEW, VIEW)
        editor.dragTo(xPoint(editor, right), yPoint(editor, bottom), VIEW, VIEW)
        editor.endStroke()
    }

    private fun paintCell(editor: TileMapEditorModel, x: Int, y: Int, tile: Int) {
        editor.selectTile(tile)
        editor.beginStroke(xPoint(editor, x), yPoint(editor, y), VIEW, VIEW)
        editor.endStroke()
    }

    private fun xPoint(editor: TileMapEditorModel, cell: Int): Float {
        val state = editor.state.value
        val left = (VIEW - state.width * state.zoom) / 2f + state.offsetX
        return left + (cell + 0.5f) * state.zoom
    }

    private fun yPoint(editor: TileMapEditorModel, cell: Int): Float {
        val state = editor.state.value
        val top = (VIEW - state.height * state.zoom) / 2f + state.offsetY
        return top + (cell + 0.5f) * state.zoom
    }

    private companion object {
        const val VIEW = 200f
    }
}
