package ide.compose.ui.tilemap

import ide.compose.application.model.*
import ide.compose.ui.components.*
import ide.compose.ui.spritesheet.imageBitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import ide.compose.application.model.SpriteEditorState
import ide.compose.application.model.SpriteSheetEditorModel
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun TilePicker(
    spriteEditor: SpriteSheetEditorModel,
    spriteState: SpriteEditorState,
    selectedTile: Int,
    selectedTileWidth: Int,
    selectedTileHeight: Int,
    onSelectRange: (Int, Int, Int, Int) -> Unit,
) {
    val bitmap = remember(spriteEditor, spriteState.pixelRevision) { spriteEditor.imageBitmap() }
    val columns = spriteEditor.tileColumns
    val pickerBackground = studioTheme.colors.WorkspaceBackground
    val pickerSelection = studioTheme.colors.WorkspaceGuide
    val pickerGrid = studioTheme.colors.WorkspaceGrid
    Canvas(
        Modifier.fillMaxWidth()
            .aspectRatio(spriteEditor.width.toFloat() / spriteEditor.height.toFloat())
            .background(pickerBackground)
            .border(1.dp, studioTheme.colors.Border)
            .pointerInput(spriteEditor, spriteState.pixelRevision) {
                awaitEachGesture {
                    var event = awaitPointerEvent()
                    if (event.type != PointerEventType.Press) return@awaitEachGesture
                    val first = event.changes.firstOrNull() ?: return@awaitEachGesture
                    val anchorX = (first.position.x / size.width * spriteEditor.width).toInt() / 8
                    val anchorY = (first.position.y / size.height * spriteEditor.height).toInt() / 8
                    if (anchorX !in 0 until spriteEditor.tileColumns ||
                        anchorY !in 0 until spriteEditor.tileRows
                    ) return@awaitEachGesture
                    var change = first
                    while (true) {
                        val tileX = (change.position.x / size.width * spriteEditor.width).toInt() / 8
                        val tileY = (change.position.y / size.height * spriteEditor.height).toInt() / 8
                        if (tileX in 0 until spriteEditor.tileColumns &&
                            tileY in 0 until spriteEditor.tileRows
                        ) {
                            val left = minOf(anchorX, tileX)
                            val top = minOf(anchorY, tileY)
                            onSelectRange(
                                left,
                                top,
                                kotlin.math.abs(tileX - anchorX) + 1,
                                kotlin.math.abs(tileY - anchorY) + 1,
                            )
                        }
                        change.consume()
                        if (!change.pressed) break
                        event = awaitPointerEvent()
                        change = event.changes.firstOrNull() ?: break
                    }
                }
            },
    ) {
        drawImage(
            image = bitmap,
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
            filterQuality = FilterQuality.None,
        )
        if (selectedTile >= 0 && selectedTile < columns * spriteEditor.tileRows) {
            val cellWidth = size.width / columns
            val cellHeight = size.height / spriteEditor.tileRows
            drawRect(
                pickerSelection,
                Offset(
                    (selectedTile % columns) * cellWidth,
                    (selectedTile / columns) * cellHeight,
                ),
                Size(cellWidth * selectedTileWidth, cellHeight * selectedTileHeight),
                style = Stroke(width = 2.dp.toPx()),
            )
        }
        val line = pickerGrid
        for (x in 0..columns) {
            drawLine(line, Offset(x * size.width / columns, 0f), Offset(x * size.width / columns, size.height))
        }
        for (y in 0..spriteEditor.tileRows) {
            drawLine(
                line,
                Offset(0f, y * size.height / spriteEditor.tileRows),
                Offset(size.width, y * size.height / spriteEditor.tileRows),
            )
        }
    }
}
