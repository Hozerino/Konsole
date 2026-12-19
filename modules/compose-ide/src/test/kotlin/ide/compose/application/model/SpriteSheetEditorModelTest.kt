package ide.compose.application.model

import org.junit.Test
import java.awt.image.BufferedImage
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SpriteSheetEditorModelTest {
    @Test
    fun pencilStrokeCanBeUndoneAndRedone() {
        val fixture = fixture()
        try {
            val editor = fixture.editor
            editor.selectTool(SpriteTool.PENCIL)
            editor.selectedColor(RED)
            editor.fit(100f, 100f)
            editor.beginStroke(point(1, editor.zoom), point(1, editor.zoom), 100f, 100f)
            editor.endStroke()

            assertEquals(1, editor.pixelCount(RED))
            assertTrue(editor.canUndo())
            assertFalse(editor.canRedo())
            editor.undo()
            assertEquals(0, editor.pixelCount(RED))
            assertFalse(editor.canUndo())
            assertTrue(editor.canRedo())
            editor.redo()
            assertEquals(1, editor.pixelCount(RED))
            assertTrue(editor.canUndo())
            assertFalse(editor.canRedo())
        } finally {
            fixture.close()
        }
    }

    @Test
    fun fillLineAndCircleApplyTheirShapes() {
        val fixture = fixture()
        try {
            val editor = fixture.editor
            editor.fit(100f, 100f)
            editor.selectedColor(RED)

            editor.selectTool(SpriteTool.FILL)
            editor.beginStroke(point(0, editor.zoom), point(0, editor.zoom), 100f, 100f)
            editor.endStroke()
            assertEquals(16, editor.pixelCount(RED))
            assertTrue(editor.state.value.isDirty)

            editor.undo()
            assertEquals(0, editor.pixelCount(RED))
            editor.selectTool(SpriteTool.LINE)
            editor.beginStroke(point(0, editor.zoom), point(0, editor.zoom), 100f, 100f)
            editor.dragTo(point(3, editor.zoom), point(3, editor.zoom), 100f, 100f)
            editor.endStroke()
            assertEquals(4, editor.pixelCount(RED))

            editor.undo()
            editor.selectTool(SpriteTool.CIRCLE)
            editor.beginStroke(point(1, editor.zoom), point(1, editor.zoom), 100f, 100f)
            editor.dragTo(point(2, editor.zoom), point(1, editor.zoom), 100f, 100f)
            editor.endStroke()
            assertTrue(editor.pixelCount(RED) > 1)
        } finally {
            fixture.close()
        }
    }

    @Test
    fun rectangleToolDrawsAnInclusiveOutlineAndCommitsPreview() {
        val fixture = fixture()
        try {
            val editor = fixture.editor
            editor.fit(100f, 100f)
            editor.selectedColor(RED)
            editor.selectTool(SpriteTool.RECTANGLE)
            editor.beginStroke(point(3, editor.zoom), point(2, editor.zoom), 100f, 100f)
            editor.dragTo(point(0, editor.zoom), point(0, editor.zoom), 100f, 100f)

            assertEquals(10, editor.previewPixels().size)
            assertEquals(0, editor.pixelCount(RED))

            editor.endStroke()
            assertEquals(10, editor.pixelCount(RED))
            assertEquals(0, editor.pixelsSnapshot()[1 * 4 + 1])
            assertEquals(RED, editor.pixelsSnapshot()[0])
            assertEquals(RED, editor.pixelsSnapshot()[2 * 4 + 3])
            assertTrue(editor.canUndo())
        } finally {
            fixture.close()
        }
    }

    @Test
    fun selectionCanBeCopiedPastedAndDeleted() {
        val fixture = fixture()
        try {
            val editor = fixture.editor
            editor.fit(100f, 100f)
            editor.selectedColor(RED)
            editor.selectTool(SpriteTool.PENCIL)
            editor.beginStroke(point(0, editor.zoom), point(0, editor.zoom), 100f, 100f)
            editor.endStroke()
            editor.selectTool(SpriteTool.SELECT)
            editor.beginStroke(point(0, editor.zoom), point(0, editor.zoom), 100f, 100f)
            editor.dragTo(point(1, editor.zoom), point(1, editor.zoom), 100f, 100f)
            editor.endStroke()
            editor.copySelection()
            editor.hoverAt(point(2, editor.zoom), point(2, editor.zoom), 100f, 100f)
            editor.startPaste()
            editor.beginStroke(point(2, editor.zoom), point(2, editor.zoom), 100f, 100f)
            editor.endStroke()
            assertEquals(2, editor.pixelCount(RED))

            editor.selectTool(SpriteTool.SELECT)
            editor.beginStroke(point(0, editor.zoom), point(0, editor.zoom), 100f, 100f)
            editor.dragTo(point(1, editor.zoom), point(0, editor.zoom), 100f, 100f)
            editor.endStroke()
            editor.deleteSelection()
            assertEquals(1, editor.pixelCount(RED))
        } finally {
            fixture.close()
        }
    }

    @Test
    fun singlePixelSelectionClearsExistingSelection() {
        val fixture = fixture()
        try {
            val editor = fixture.editor
            editor.fit(100f, 100f)
            editor.selectTool(SpriteTool.SELECT)
            editor.beginStroke(point(0, editor.zoom), point(0, editor.zoom), 100f, 100f)
            editor.dragTo(point(2, editor.zoom), point(2, editor.zoom), 100f, 100f)
            editor.endStroke()
            assertEquals(SpriteSelection(0, 0, 3, 3), editor.state.value.selection)

            editor.beginStroke(point(1, editor.zoom), point(1, editor.zoom), 100f, 100f)
            editor.endStroke()

            assertEquals(null, editor.state.value.selection)
        } finally {
            fixture.close()
        }
    }

    @Test
    fun switchingToolsClearsExistingSelection() {
        val fixture = fixture()
        try {
            val editor = fixture.editor
            editor.fit(100f, 100f)
            editor.selectTool(SpriteTool.SELECT)
            editor.beginStroke(point(0, editor.zoom), point(0, editor.zoom), 100f, 100f)
            editor.dragTo(point(2, editor.zoom), point(2, editor.zoom), 100f, 100f)
            editor.endStroke()
            assertEquals(SpriteSelection(0, 0, 3, 3), editor.state.value.selection)

            editor.selectTool(SpriteTool.PENCIL)

            assertEquals(null, editor.state.value.selection)
        } finally {
            fixture.close()
        }
    }

    @Test
    fun paletteEditsAndPixelsAreSavedToTheirProjectFiles() {
        val fixture = fixture()
        try {
            val editor = fixture.editor
            editor.fit(100f, 100f)
            editor.selectedColor(RED)
            editor.beginStroke(point(2, editor.zoom), point(2, editor.zoom), 100f, 100f)
            editor.endStroke()
            editor.addPaletteColor(BLUE)
            assertTrue(editor.state.value.hasUnsavedChanges)

            editor.saveAssets()

            assertFalse(editor.state.value.hasUnsavedChanges)
            assertEquals(RED, ImageIO.read(fixture.sheet.toFile()).getRGB(2, 2).toRgba())
            assertTrue(Files.readString(fixture.palette).contains("0000FFFF"))
        } finally {
            fixture.close()
        }
    }

    @Test
    fun paletteColorsCanBeNamedAndDuplicateHexValuesStayAsOneSwatch() {
        val fixture = fixture()
        try {
            val editor = fixture.editor
            editor.addPaletteColor(BLUE)
            editor.renameSelectedColor("PLAYER")
            editor.addPaletteColor(RED)
            assertEquals(listOf(RED, BLUE), editor.state.value.palette)

            editor.saveAssets()

            val paletteText = Files.readString(fixture.palette)
            assertTrue(paletteText.contains("PLAYER=0000FFFF"))
        } finally {
            fixture.close()
        }
    }

    @Test
    fun paletteColorsCanBeRenamedAndRemovedByColor() {
        val fixture = fixture()
        try {
            val editor = fixture.editor
            editor.addPaletteColor(BLUE)
            editor.selectedColor(RED)

            editor.renamePaletteColor(BLUE, "PLAYER")

            assertEquals(RED, editor.state.value.selectedColor)
            assertEquals(
                "PLAYER",
                editor.state.value.paletteEntries.first { it.color == BLUE }.alias,
            )

            editor.removePaletteColor(BLUE)

            assertFalse(BLUE in editor.state.value.palette)
            assertTrue(editor.state.value.paletteDirty)
            assertEquals(RED, editor.state.value.selectedColor)
        } finally {
            fixture.close()
        }
    }

    @Test
    fun recoloringAPaletteColorUpdatesItsPixelsAliasAndSavedFiles() {
        val fixture = fixture()
        try {
            val editor = fixture.editor
            editor.fit(100f, 100f)
            editor.renamePaletteColor(RED, "PLAYER")
            editor.beginStroke(point(1, editor.zoom), point(1, editor.zoom), 100f, 100f)
            editor.endStroke()
            val green = 0x00FF00FF

            editor.recolorPaletteColor(RED, green)

            val state = editor.state.value
            assertEquals(listOf(green), state.palette)
            assertEquals(green, state.selectedColor)
            assertEquals(1, state.selectedColorPixelCount)
            assertEquals(0, editor.pixelCount(RED))
            assertEquals(1, editor.pixelCount(green))
            assertEquals("PLAYER", state.paletteEntries.single().alias)
            assertEquals(green, state.paletteEntries.single().color)
            assertTrue(state.paletteDirty)
            assertTrue(state.isDirty)

            editor.recolorPaletteColor(green, 0x00FF0000)
            editor.addPaletteColor(BLUE)
            editor.recolorPaletteColor(green, BLUE)
            assertEquals(listOf(green, BLUE), editor.state.value.palette)

            editor.saveAssets()
            assertFalse(editor.state.value.hasUnsavedChanges)
            assertEquals(green, ImageIO.read(fixture.sheet.toFile()).getRGB(1, 1).toRgba())
            assertTrue(Files.readString(fixture.palette).contains("PLAYER=00FF00FF"))
        } finally {
            fixture.close()
        }
    }

    @Test
    fun usedPaletteColorsReportWhyTheyCannotBeRemoved() {
        val fixture = fixture()
        try {
            val editor = fixture.editor
            editor.addPaletteColor(BLUE)
            editor.fit(100f, 100f)
            editor.selectedColor(RED)
            editor.beginStroke(point(1, editor.zoom), point(1, editor.zoom), 100f, 100f)
            editor.endStroke()

            editor.removePaletteColor(RED)

            assertTrue(RED in editor.state.value.palette)
            assertTrue(editor.state.value.status.contains("Recolor"))
            assertEquals(1, editor.pixelCountsSnapshot()[RED])
        } finally {
            fixture.close()
        }
    }

    @Test
    fun unnamedPaletteEntriesStayUnnamedWhenTheProjectIsOpened() {
        val root = Files.createTempDirectory("compose-spritesheet-unnamed-palette")
        try {
            val sheet = root.resolve("sheet.png")
            val palette = root.resolve("palette.txt")
            ImageIO.write(BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB), "png", sheet.toFile())
            Files.writeString(palette, "=000000FF\n=FF004DFF\n")

            val editor = SpriteSheetEditorModel(sheet, palette)

            assertTrue(editor.state.value.paletteEntries.all { it.alias.isEmpty() })
            val paletteText = Files.readString(palette)
            assertTrue(paletteText.contains("=000000FF"))
            assertTrue(paletteText.contains("=FF004DFF"))
            assertFalse(editor.state.value.hasUnsavedChanges)
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun paletteFileIsUpdatedAsSoonAsTheSpritesheetIsRead() {
        val root = Files.createTempDirectory("compose-spritesheet-palette-sync")
        try {
            val sheet = root.resolve("sheet.png")
            val palette = root.resolve("palette.txt")
            val image = BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB)
            image.setRGB(0, 0, java.awt.Color(0, 255, 0, 255).rgb)
            ImageIO.write(image, "png", sheet.toFile())
            Files.writeString(palette, "RED=FF0000FF\n")

            val editor = SpriteSheetEditorModel(sheet, palette)

            val paletteText = Files.readString(palette)
            assertTrue(paletteText.contains("RED=FF0000FF"))
            assertTrue(paletteText.contains("00FF00FF"))
            assertFalse(editor.state.value.hasUnsavedChanges)
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    private fun fixture(): Fixture {
        val root = Files.createTempDirectory("compose-spritesheet-test")
        val sheet = root.resolve("sheet.png")
        val palette = root.resolve("palette.txt")
        ImageIO.write(BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB), "png", sheet.toFile())
        Files.writeString(palette, "RED=FF0000FF\n")
        return Fixture(
            root,
            sheet,
            palette,
            SpriteSheetEditorModel(sheet, palette),
        )
    }

    private fun point(pixel: Int, zoom: Int): Float =
        12f + (pixel + 0.5f) * zoom

    private data class Fixture(
        val root: java.nio.file.Path,
        val sheet: java.nio.file.Path,
        val palette: java.nio.file.Path,
        val editor: SpriteSheetEditorModel,
    ) {
        fun close() {
            Files.deleteIfExists(sheet)
            Files.deleteIfExists(palette)
            Files.deleteIfExists(root)
        }
    }

    private fun Int.toRgba(): Int =
        ((this ushr 16 and 0xff) shl 24) or
            ((this ushr 8 and 0xff) shl 16) or
            ((this and 0xff) shl 8) or
            (this ushr 24 and 0xff)

    private companion object {
        const val RED = 0xFF0000FF.toInt()
        const val BLUE = 0x0000FFFF
    }
}
