package ide.compose.ui.tilemap

import ide.compose.application.model.*
import ide.compose.ui.components.*
import ide.compose.ui.spritesheet.imageBitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.areAnyPressed
import androidx.compose.ui.input.pointer.isAltPressed
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import ide.compose.application.model.SpriteEditorState
import ide.compose.application.model.SpriteSheetEditorModel
import ide.compose.application.model.TileMapEditorModel
import ide.compose.application.model.TileMapEditorState
import ide.compose.application.model.TileMapPreviewCell
import konsole.TileMap
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
internal fun MapCanvas(
    editor: TileMapEditorModel,
    spriteEditor: SpriteSheetEditorModel?,
    spriteState: SpriteEditorState?,
    state: TileMapEditorState,
    modifier: Modifier,
    onCanvasSizeChanged: (IntSize) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    var canvasSize by remember(editor) { mutableStateOf(IntSize.Zero) }
    var spacePressed by remember(editor) { mutableStateOf(false) }
    val isSpacePressed by rememberUpdatedState(spacePressed)
    val currentState by rememberUpdatedState(state)
    val overlayGrabDistance = with(LocalDensity.current) { 8.dp.toPx() }
    val bitmap = if (spriteEditor != null && spriteState != null) {
        remember(spriteEditor, spriteState.pixelRevision) { spriteEditor.imageBitmap() }
    } else {
        null
    }
    val columns = spriteEditor?.tileColumns ?: 0
    val sheetTiles = spriteEditor?.let { it.tileColumns * it.tileRows } ?: 0
    var fitted by remember(editor) {
        mutableStateOf(editor.state.value.zoom > 1 || editor.state.value.viewAdjusted)
    }

    LaunchedEffect(canvasSize) {
        if (canvasSize.width > 0 && canvasSize.height > 0 &&
            (!fitted || !editor.state.value.viewAdjusted)
        ) {
            editor.fit(canvasSize.width.toFloat(), canvasSize.height.toFloat())
            fitted = true
        }
    }

    val canvasColors = studioTheme.colors
    Canvas(
        modifier.clipToBounds()
            .background(canvasColors.WorkspaceBackground)
            .border(1.dp, canvasColors.Border)
            .focusRequester(focusRequester)
            .onFocusChanged { if (!it.isFocused) spacePressed = false }
            .onPreviewKeyEvent { event ->
                if (event.key == Key.Spacebar) {
                    spacePressed = event.type == KeyEventType.KeyDown
                    true
                } else if (event.type == KeyEventType.KeyDown && event.isCtrlPressed) {
                    when (event.key) {
                        Key.Z -> { editor.undo(); true }
                        Key.Y -> { editor.redo(); true }
                        Key.C -> { editor.copySelection(); true }
                        Key.X -> { editor.cutSelection(); true }
                        Key.V -> { editor.startPaste(); true }
                        else -> false
                    }
                } else if (
                    event.type == KeyEventType.KeyDown &&
                    state.screenOverlayVisible &&
                    event.key in setOf(
                        Key.DirectionLeft,
                        Key.DirectionRight,
                        Key.DirectionUp,
                        Key.DirectionDown,
                    )
                ) {
                    val step = if (event.isShiftPressed) 4 else 1
                    when (event.key) {
                        Key.DirectionLeft -> editor.moveScreenOverlay(
                            state.overlayX - step,
                            state.overlayY,
                        )
                        Key.DirectionRight -> editor.moveScreenOverlay(
                            state.overlayX + step,
                            state.overlayY,
                        )
                        Key.DirectionUp -> editor.moveScreenOverlay(
                            state.overlayX,
                            state.overlayY - step,
                        )
                        Key.DirectionDown -> editor.moveScreenOverlay(
                            state.overlayX,
                            state.overlayY + step,
                        )
                    }
                    true
                } else if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                    editor.cancelPaste()
                    true
                } else if (event.type == KeyEventType.KeyDown &&
                    (event.key == Key.Delete || event.key == Key.Backspace)
                ) {
                    editor.deleteSelection()
                    true
                } else {
                    false
                }
            }
            .focusable()
            .onSizeChanged {
                canvasSize = it
                onCanvasSizeChanged(it)
            }
            .pointerInput(editor, canvasSize) {
                awaitEachGesture {
                    var downEvent = awaitPointerEvent()
                    while (!downEvent.buttons.areAnyPressed) downEvent = awaitPointerEvent()
                    val down = downEvent.changes.first()
                    focusRequester.requestFocus()
                    val panning = downEvent.buttons.isTertiaryPressed || isSpacePressed
                    val primary = downEvent.buttons.isPrimaryPressed
                    if (!panning && !primary) return@awaitEachGesture

                    val viewWidth = canvasSize.width.toFloat()
                    val viewHeight = canvasSize.height.toFloat()
                    val pressState = currentState
                    val pressZoom = pressState.zoom.toFloat()
                    val originLeft =
                        (viewWidth - pressState.width * pressZoom) / 2f + pressState.offsetX
                    val originTop =
                        (viewHeight - pressState.height * pressZoom) / 2f + pressState.offsetY
                    val frameLeft = originLeft + pressState.overlayX * pressZoom
                    val frameTop = originTop + pressState.overlayY * pressZoom
                    val frameRight = frameLeft + pressState.overlayWidth * pressZoom
                    val frameBottom = frameTop + pressState.overlayHeight * pressZoom
                    val insideFrame = down.position.x in frameLeft..frameRight &&
                        down.position.y in frameTop..frameBottom
                    val grabBand = minOf(overlayGrabDistance, pressZoom * 0.4f)
                    val nearFrameBorder = insideFrame && minOf(
                        abs(down.position.x - frameLeft),
                        abs(down.position.x - frameRight),
                        abs(down.position.y - frameTop),
                        abs(down.position.y - frameBottom),
                    ) <= grabBand
                    val movingFrame = pressState.screenOverlayVisible &&
                        !panning &&
                        !editor.isPasting() &&
                        (nearFrameBorder ||
                            (downEvent.keyboardModifiers.isAltPressed && insideFrame))
                    val frameStartX = pressState.overlayX
                    val frameStartY = pressState.overlayY
                    val frameGrabCellX = floor((down.position.x - originLeft) / pressZoom).toInt()
                    val frameGrabCellY = floor((down.position.y - originTop) / pressZoom).toInt()

                    if (!panning && !movingFrame) {
                        editor.beginStroke(
                            down.position.x,
                            down.position.y,
                            viewWidth,
                            viewHeight,
                        )
                    }

                    var previous = down.position
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.first()
                        if (panning) {
                            val delta = change.position - previous
                            if (delta != Offset.Zero) editor.panBy(delta.x, delta.y)
                        } else if (movingFrame) {
                            val dragState = currentState
                            val dragZoom = dragState.zoom.toFloat()
                            val dragLeft =
                                (viewWidth - dragState.width * dragZoom) / 2f + dragState.offsetX
                            val dragTop =
                                (viewHeight - dragState.height * dragZoom) / 2f + dragState.offsetY
                            val cellX =
                                floor((change.position.x - dragLeft) / dragZoom).toInt()
                            val cellY =
                                floor((change.position.y - dragTop) / dragZoom).toInt()
                            editor.moveScreenOverlay(
                                frameStartX + cellX - frameGrabCellX,
                                frameStartY + cellY - frameGrabCellY,
                            )
                        } else if (change.position != previous) {
                            editor.dragTo(
                                change.position.x,
                                change.position.y,
                                viewWidth,
                                viewHeight,
                            )
                        }
                        previous = change.position
                        change.consume()
                        if (!event.buttons.areAnyPressed) break
                    }
                    if (!panning && !movingFrame) editor.endStroke()
                }
            }
            .pointerInput(editor, canvasSize) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: continue
                        when (event.type) {
                            PointerEventType.Move, PointerEventType.Enter -> editor.hoverAt(
                                change.position.x,
                                change.position.y,
                                canvasSize.width.toFloat(),
                                canvasSize.height.toFloat(),
                            )
                            PointerEventType.Exit -> editor.hoverAt(null, null, 0f, 0f)
                            PointerEventType.Scroll -> if (!event.keyboardModifiers.isCtrlPressed) {
                                val direction = if (change.scrollDelta.y > 0f) -1 else 1
                                editor.zoomAt(
                                    change.position.x,
                                    change.position.y,
                                    direction,
                                    canvasSize.width.toFloat(),
                                    canvasSize.height.toFloat(),
                                )
                            }
                        }
                    }
                }
            },
    ) {
        val viewWidth = size.width
        val viewHeight = size.height
        val zoom = state.zoom.toFloat()
        val left = (viewWidth - state.width * zoom) / 2f + state.offsetX
        val top = (viewHeight - state.height * zoom) / 2f + state.offsetY

        // Only touch cells that can appear on screen. Large maps stay cheap.
        val startX = floor((0f - left) / zoom).toInt().coerceIn(0, state.width - 1)
        val endX = ceil((viewWidth - left) / zoom).toInt().coerceIn(0, state.width)
        val startY = floor((0f - top) / zoom).toInt().coerceIn(0, state.height - 1)
        val endY = ceil((viewHeight - top) / zoom).toInt().coerceIn(0, state.height)

        for (y in startY until endY) {
            for (x in startX until endX) {
                val tile = editor.tileAt(x, y)
                val dstLeft = (left + x * zoom).roundToInt()
                val dstTop = (top + y * zoom).roundToInt()
                val cellPx = zoom.roundToInt()
                if (tile == TileMap.EMPTY) {
                    drawRect(
                        canvasColors.WorkspaceBackground.copy(alpha = 0.45f),
                        Offset(dstLeft.toFloat(), dstTop.toFloat()),
                        Size(cellPx.toFloat(), cellPx.toFloat()),
                    )
                    continue
                }
                if (bitmap != null && columns > 0 && tile in 0 until sheetTiles) {
                    drawTileBitmap(
                        bitmap = bitmap,
                        columns = columns,
                        tile = tile,
                        dstLeft = dstLeft,
                        dstTop = dstTop,
                        cellPx = cellPx,
                        flipX = editor.flipXAt(x, y),
                        flipY = editor.flipYAt(x, y),
                    )
                } else {
                    drawRect(
                        Color(
                            0xFF000000.toInt() or
                                ((tile * 0x9E3779B1.toInt()).let { it xor (it ushr 16) } and 0x00FFFFFF),
                        ),
                        Offset(dstLeft.toFloat(), dstTop.toFloat()),
                        Size(cellPx.toFloat(), cellPx.toFloat()),
                    )
                }
                val flags = state.tileFlags[tile].orEmpty()
                if (flags.isNotEmpty() && zoom >= 4f) {
                    val dot = max(1.5f, zoom * 0.18f)
                    val flagPalette = canvasColors.FlagColors
                    flags.take(3).forEachIndexed { index, name ->
                        drawRect(
                            flagColor(name, flagPalette),
                            Offset(dstLeft + zoom - dot - index * (dot + 1f), dstTop.toFloat()),
                            Size(dot, dot),
                        )
                    }
                }
            }
        }

        if (zoom >= 5f) {
            val line = canvasColors.WorkspaceGrid
            clipRect(left, top, left + state.width * zoom, top + state.height * zoom) {
                for (x in startX..endX) {
                    val gridX = left + x * zoom
                    drawLine(line, Offset(gridX, top), Offset(gridX, top + state.height * zoom))
                }
                for (y in startY..endY) {
                    val gridY = top + y * zoom
                    drawLine(line, Offset(left, gridY), Offset(left + state.width * zoom, gridY))
                }
            }
        }

        val pastePreview = editor.pastePreview()
        if (pastePreview != null) {
            val ghostCells = pastePreview.tiles.indices.mapNotNull { index ->
                val x = pastePreview.x + index % pastePreview.width
                val y = pastePreview.y + index / pastePreview.width
                if (x !in 0 until state.width || y !in 0 until state.height) return@mapNotNull null
                val flips = pastePreview.flips[index].toInt()
                TileMapPreviewCell(
                    x = x,
                    y = y,
                    tile = pastePreview.tiles[index],
                    flipX = flips and TileMap.FLIP_X != 0,
                    flipY = flips and TileMap.FLIP_Y != 0,
                )
            }
            drawBrushGhost(bitmap, columns, sheetTiles, ghostCells, left, top, zoom, canvasColors)
        } else {
            drawBrushGhost(
                bitmap,
                columns,
                sheetTiles,
                editor.brushPreview(),
                left,
                top,
                zoom,
                canvasColors,
            )
        }

        state.preview.forEach { cell ->
            drawRect(
                canvasColors.WorkspaceGuide.copy(alpha = 0.32f),
                Offset(left + cell.x * zoom, top + cell.y * zoom),
                Size(zoom, zoom),
            )
        }

        state.selection?.let { selection ->
            drawRect(
                canvasColors.WorkspaceGuide.copy(alpha = 0.18f),
                Offset(left + selection.left * zoom, top + selection.top * zoom),
                Size(selection.width * zoom, selection.height * zoom),
            )
            drawRect(
                canvasColors.WorkspaceGuide,
                Offset(left + selection.left * zoom, top + selection.top * zoom),
                Size(selection.width * zoom, selection.height * zoom),
                style = dottedStroke(max(1f, 1.5.dp.toPx())),
            )
        }

        if (state.hoverX != null && state.hoverY != null) {
            drawRect(
                canvasColors.WorkspaceGridStrong,
                Offset(left + state.hoverX * zoom, top + state.hoverY * zoom),
                Size(zoom, zoom),
                style = Stroke(width = max(1f, zoom / 8f)),
            )
        }

        if (state.screenOverlayVisible) {
            val frameLeft = left + state.overlayX * zoom
            val frameTop = top + state.overlayY * zoom
            val frameRight = frameLeft + state.overlayWidth * zoom
            val frameBottom = frameTop + state.overlayHeight * zoom
            val dimLeft = frameLeft.coerceIn(0f, viewWidth)
            val dimTop = frameTop.coerceIn(0f, viewHeight)
            val dimRight = frameRight.coerceIn(0f, viewWidth)
            val dimBottom = frameBottom.coerceIn(0f, viewHeight)
            val scrim = canvasColors.Scrim
            if (dimTop > 0f) {
                drawRect(scrim, Offset.Zero, Size(viewWidth, dimTop))
            }
            if (dimBottom < viewHeight) {
                drawRect(
                    scrim,
                    Offset(0f, dimBottom),
                    Size(viewWidth, viewHeight - dimBottom),
                )
            }
            if (dimLeft > 0f && dimBottom > dimTop) {
                drawRect(
                    scrim,
                    Offset(0f, dimTop),
                    Size(dimLeft, dimBottom - dimTop),
                )
            }
            if (dimRight < viewWidth && dimBottom > dimTop) {
                drawRect(
                    scrim,
                    Offset(dimRight, dimTop),
                    Size(viewWidth - dimRight, dimBottom - dimTop),
                )
            }

            val frameColor = canvasColors.WorkspaceGuide
            drawRect(
                frameColor,
                Offset(frameLeft, frameTop),
                Size(state.overlayWidth * zoom, state.overlayHeight * zoom),
                style = Stroke(width = max(1.5f, 1.5.dp.toPx())),
            )
            val handle = max(3f, 4.dp.toPx())
            listOf(
                Offset(frameLeft, frameTop),
                Offset(frameRight, frameTop),
                Offset(frameLeft, frameBottom),
                Offset(frameRight, frameBottom),
            ).forEach { corner ->
                drawRect(
                    frameColor,
                    Offset(corner.x - handle / 2f, corner.y - handle / 2f),
                    Size(handle, handle),
                )
            }
        }
    }
}
