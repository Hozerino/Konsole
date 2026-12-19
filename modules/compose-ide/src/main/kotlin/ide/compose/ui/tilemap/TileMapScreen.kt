package ide.compose.ui.tilemap

import ide.compose.ui.components.*
import ide.compose.ui.spritesheet.imageBitmap

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import ide.compose.application.model.SpriteEditorState
import ide.compose.application.model.SpriteSheetEditorModel
import ide.compose.application.model.SpriteTool
import ide.compose.application.model.TileMapEditorModel
import ide.compose.application.model.TileMapEditorState
import ide.compose.application.model.TileMapPreviewCell
import ide.compose.application.model.TileMapTool
import ide.compose.ui.spritesheet.SpriteToolIcon
import konsole.TileMap
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun TileMapScreen(
    mapEditor: TileMapEditorModel?,
    spriteEditor: SpriteSheetEditorModel?,
    spriteState: SpriteEditorState?,
    error: String?,
) {
    if (mapEditor == null) {
        val colors = studioTheme.colors
        Box(
            Modifier.fillMaxSize()
                .clipToBounds()
                .background(colors.Window)
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "Could not load tile map: ${error ?: "No editor available"}",
                Modifier.studioRaisedBevel(colors.Panel, colors)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                color = colors.Error,
                fontSize = 13.sp,
            )
        }
        return
    }

    val state by mapEditor.state.collectAsState()
    var canvasSize by remember(mapEditor) { mutableStateOf(IntSize.Zero) }
    ArtworkEditorLayout(
        toolbar = { modifier ->
            MapTools(mapEditor, state, spriteEditor, modifier) {
                mapEditor.fit(canvasSize.width.toFloat(), canvasSize.height.toFloat())
            }
        },
        canvas = { modifier ->
            MapCanvas(mapEditor, spriteEditor, spriteState, state, modifier) { canvasSize = it }
        },
        sidePanel = { modifier ->
            TileMapSidePanel(mapEditor, state, spriteEditor, spriteState, modifier)
        },
    )
}

@Composable
private fun MapTools(
    editor: TileMapEditorModel,
    state: TileMapEditorState,
    spriteEditor: SpriteSheetEditorModel?,
    modifier: Modifier,
    onFit: () -> Unit,
) {
    val colors = studioTheme.colors
    Row(
        modifier.studioRaisedBevel(colors.Panel, colors)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 7.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val toolGroups = listOf(
            listOf(TileMapTool.PENCIL, TileMapTool.FILL, TileMapTool.SELECT),
            listOf(TileMapTool.LINE, TileMapTool.CIRCLE, TileMapTool.RECTANGLE),
        )
        toolGroups.forEachIndexed { groupIndex, tools ->
            if (groupIndex > 0) EditorToolbarDivider()
            tools.forEach { tool ->
                val spriteTool = when (tool) {
                    TileMapTool.PENCIL -> SpriteTool.PENCIL
                    TileMapTool.FILL -> SpriteTool.FILL
                    TileMapTool.SELECT -> SpriteTool.SELECT
                    TileMapTool.LINE -> SpriteTool.LINE
                    TileMapTool.CIRCLE -> SpriteTool.CIRCLE
                    TileMapTool.RECTANGLE -> SpriteTool.RECTANGLE
                }
                val interaction = remember(tool) { MutableInteractionSource() }
                val hovered by interaction.collectIsHoveredAsState()
                Box(Modifier.hoverable(interaction)) {
                    StudioIconButton(
                        onClick = { editor.selectTool(tool) },
                        selected = state.tool == tool,
                        size = 30.dp,
                    ) { color -> SpriteToolIcon(spriteTool, color) }
                    if (hovered) {
                        Popup(
                            alignment = Alignment.TopCenter,
                            offset = with(LocalDensity.current) { IntOffset(0, 32.dp.roundToPx()) },
                            properties = PopupProperties(focusable = false),
                        ) {
                            Box(
                                Modifier.studioRaisedBevel(
                                    background = colors.Panel,
                                    colors = colors,
                                    outline = colors.BorderStrong,
                                ).padding(horizontal = 8.dp, vertical = 5.dp),
                            ) {
                                Text(tool.label, color = colors.Text, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
        EditorToolbarDivider()
        BrushFlipControls(
            flipX = state.brushFlipX,
            flipY = state.brushFlipY,
            onToggleFlipX = editor::toggleBrushFlipX,
            onToggleFlipY = editor::toggleBrushFlipY,
        )
        EditorToolbarDivider()
        val screenInteraction = remember { MutableInteractionSource() }
        val screenHovered by screenInteraction.collectIsHoveredAsState()
        Box(Modifier.hoverable(screenInteraction)) {
            StudioIconButton(
                onClick = { editor.setScreenOverlayVisible(!state.screenOverlayVisible) },
                selected = state.screenOverlayVisible,
                size = 30.dp,
            ) { color -> StudioGlyph(StudioGlyphKind.Screen, color, Modifier.size(14.dp)) }
            if (screenHovered) {
                Popup(
                    alignment = Alignment.TopCenter,
                    offset = with(LocalDensity.current) { IntOffset(0, 32.dp.roundToPx()) },
                    properties = PopupProperties(focusable = false),
                ) {
                    Box(
                        Modifier.studioRaisedBevel(
                            background = colors.Panel,
                            colors = colors,
                            outline = colors.BorderStrong,
                        ).padding(horizontal = 8.dp, vertical = 5.dp),
                    ) {
                        Text(
                            if (state.screenOverlayVisible) {
                                "Hide screen frame"
                            } else {
                                "Show screen frame"
                            },
                            color = colors.Text,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }
        if (state.screenOverlayVisible) {
            Text(
                "SCREEN ${state.screenWidth}×${state.screenHeight}  " +
                    "AT ${state.overlayX}, ${state.overlayY}",
                color = colors.Info,
                fontFamily = studioTheme.type.mono,
                fontSize = 12.sp,
                maxLines = 1,
            )
        }
        EditorHistoryControls(
            canUndo = editor.canUndo(),
            onUndo = editor::undo,
            canRedo = editor.canRedo(),
            onRedo = editor::redo,
            onFit = onFit,
        )
        Text(
            "ZOOM ${state.zoom}×",
            color = colors.TextMuted,
            fontFamily = studioTheme.type.mono,
            fontSize = 12.sp,
        )
        Text(
            if (state.hoverX == null || state.hoverY == null) {
                "CELL —  TILE —"
            } else {
                "CELL ${state.hoverX}, ${state.hoverY}  TILE ${editor.tileAt(state.hoverX, state.hoverY)}"
            },
            color = colors.TextMuted,
            fontFamily = studioTheme.type.mono,
            fontSize = 12.sp,
            maxLines = 1,
        )
        Box(Modifier.weight(1f))
        val flipLabel = buildString {
            if (state.brushFlipX) append(" · FLIP X")
            if (state.brushFlipY) append(" · FLIP Y")
        }
        Text(
            if (state.selectedTile == TileMap.EMPTY) {
                "EMPTY CELL$flipLabel"
            } else {
                "TILE ${state.selectedTile} · BRUSH " +
                    "${state.selectedTileWidth}×${state.selectedTileHeight}$flipLabel"
            },
            color = colors.Accent,
            fontFamily = studioTheme.type.mono,
            fontSize = 12.sp,
            maxLines = 1,
        )
        if (spriteEditor == null) {
            Text(
                "NO SPRITESHEET",
                color = colors.Error,
                fontFamily = studioTheme.type.mono,
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun MapCanvas(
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

private enum class MapSidePanelTab(val label: String) {
    TILES("Tiles"),
    FLAGS("Flags"),
}

@Composable
private fun TileMapSidePanel(
    editor: TileMapEditorModel,
    state: TileMapEditorState,
    spriteEditor: SpriteSheetEditorModel?,
    spriteState: SpriteEditorState?,
    modifier: Modifier,
) {
    val scrollState = rememberScrollState()
    var tab by remember(editor) { mutableStateOf(MapSidePanelTab.TILES) }
    LaunchedEffect(tab) { scrollState.scrollTo(0) }
    val selectedFlags = if (state.selectedTile >= 0) {
        state.tileFlags[state.selectedTile].orEmpty()
    } else {
        emptySet()
    }

    val colors = studioTheme.colors
    Box(
        modifier.studioRaisedBevel(colors.Panel, colors),
    ) {
        Column(
            Modifier.fillMaxSize().padding(10.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StudioSegmentedControl(
                    labels = MapSidePanelTab.entries.map { it.label },
                    selectedIndex = tab.ordinal,
                    onSelect = { tab = MapSidePanelTab.entries[it] },
                    modifier = Modifier.weight(1f),
                )
                StudioHelpPopover(
                    title = "Map shortcuts",
                    shortcuts = listOf(
                        "Left drag" to "Paint or select",
                        "Middle / Space" to "Pan",
                        "Wheel" to "Zoom",
                        "Ctrl+Z / Y" to "Undo / redo",
                        "Ctrl+C / X / V" to "Copy / cut / paste selection",
                        "Esc" to "Cancel paste",
                        "Delete" to "Clear selection",
                        "Flip X / Y" to "Mirror the brush before painting",
                        "Screen button" to "Show/hide screen frame",
                        "Drag frame edge" to "Move frame (Alt+drag inside)",
                        "Arrow keys" to "Nudge frame (Shift: 4 cells)",
                    ),
                )
            }

            Column(
                Modifier.weight(1f)
                    .fillMaxWidth()
                    .padding(top = 9.dp)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (tab) {
                    MapSidePanelTab.TILES -> {
                        if (spriteEditor != null && spriteState != null) {
                            StudioSectionLabel("Tile type")
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                EmptyTileChoice(
                                    selected = state.selectedTile == TileMap.EMPTY,
                                    onClick = { editor.selectTile(TileMap.EMPTY) },
                                )
                                Column(
                                    Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        if (state.selectedTile == TileMap.EMPTY) {
                                            "Empty cell selected"
                                        } else {
                                            "Empty cell"
                                        },
                                        color = if (state.selectedTile == TileMap.EMPTY) {
                                            colors.Accent
                                        } else {
                                            colors.Text
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        "Paint to clear cells; stored as -1.",
                                        color = colors.TextMuted,
                                        fontSize = 10.sp,
                                        lineHeight = 13.sp,
                                    )
                                }
                            }
                            StudioSectionLabel("Spritesheet", Modifier.padding(top = 2.dp))
                            TilePicker(
                                spriteEditor = spriteEditor,
                                spriteState = spriteState,
                                selectedTile = state.selectedTile,
                                selectedTileWidth = state.selectedTileWidth,
                                selectedTileHeight = state.selectedTileHeight,
                                onSelectRange = { left, top, width, height ->
                                    editor.selectTileRange(left, top, width, height, spriteEditor.tileColumns)
                                },
                            )
                            Text(
                                if (state.selectedTile == TileMap.EMPTY) {
                                    "No sprite tile selected"
                                } else {
                                    "Tile ${state.selectedTile} · " +
                                        "column ${state.selectedTile % spriteEditor.tileColumns}, " +
                                        "row ${state.selectedTile / spriteEditor.tileColumns}"
                                },
                                Modifier.fillMaxWidth(),
                                color = colors.TextMuted,
                                fontFamily = studioTheme.type.mono,
                                fontSize = 12.sp,
                            )
                            if (state.selectedTile >= 0) {
                                val manageInteraction = remember { MutableInteractionSource() }
                                val manageHovered by manageInteraction.collectIsHoveredAsState()
                                val managePress = rememberStudioPressLevel(manageInteraction)
                                val manageHoverFace = androidx.compose.ui.graphics.lerp(
                                    colors.Panel,
                                    colors.BevelLight,
                                    0.22f,
                                )
                                val managing = managePress > 0.001f
                                val manageSurface = when {
                                    managing -> Modifier.studioSunkenBevel(colors.Pressed, colors)
                                    manageHovered -> Modifier.studioRaisedBevel(manageHoverFace, colors)
                                    else -> Modifier.studioRaisedBevel(colors.Panel, colors)
                                }
                                Row(
                                    Modifier.fillMaxWidth()
                                        .then(manageSurface)
                                        .studioPressedInset(managePress, colors.BevelDark, colors.BevelLight)
                                        .hoverable(manageInteraction)
                                        .clickable(
                                            interactionSource = manageInteraction,
                                            indication = null,
                                            onClick = { tab = MapSidePanelTab.FLAGS },
                                        )
                                        .padding(horizontal = 7.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        if (selectedFlags.isEmpty()) {
                                            "No flags on this tile"
                                        } else {
                                            "${selectedFlags.size} flags on this tile"
                                        },
                                        Modifier.weight(1f),
                                        color = colors.Text,
                                        fontSize = 11.sp,
                                    )
                                    Text(
                                        "Manage",
                                        color = colors.Accent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    StudioGlyph(
                                        StudioGlyphKind.ChevronRight,
                                        colors.Accent,
                                        Modifier.size(10.dp),
                                    )
                                }
                            }
                        } else {
                            Text(
                                "Load a spritesheet to choose paint tiles.",
                                color = colors.TextMuted,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    MapSidePanelTab.FLAGS -> {
                        SelectedTileSummary(
                            state = state,
                            spriteEditor = spriteEditor,
                            spriteState = spriteState,
                            onChooseTile = { tab = MapSidePanelTab.TILES },
                        )
                        TileFlagsContent(
                            editor = editor,
                            state = state,
                            tileIndex = state.selectedTile,
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                if (state.status.isBlank()) statusLine(state) else state.status,
                color = if (state.hasUnsavedChanges) colors.Warning else colors.TextMuted,
                fontSize = 10.sp,
                lineHeight = 14.sp,
            )
        }
        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(scrollState),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
                .padding(vertical = 4.dp, horizontal = 2.dp),
            style = androidx.compose.foundation.ScrollbarStyle(
                minimalHeight = 28.dp,
                thickness = 6.dp,
                shape = androidx.compose.ui.graphics.RectangleShape,
                hoverDurationMillis = 250,
                unhoverColor = studioTheme.colors.Border.copy(alpha = 0.55f),
                hoverColor = studioTheme.colors.Accent.copy(alpha = 0.8f),
            ),
        )
    }
}

@Composable
private fun SelectedTileSummary(
    state: TileMapEditorState,
    spriteEditor: SpriteSheetEditorModel?,
    spriteState: SpriteEditorState?,
    onChooseTile: () -> Unit,
) {
    val tile = state.selectedTile
    val columns = spriteEditor?.tileColumns ?: 1
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SelectedTilePreview(
            tile = tile,
            flipX = state.brushFlipX,
            flipY = state.brushFlipY,
            spriteEditor = spriteEditor,
            spriteState = spriteState,
            side = 32.dp,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                if (tile == TileMap.EMPTY) "No tile selected" else "Tile $tile",
                color = studioTheme.colors.Text,
                fontFamily = studioTheme.type.mono,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (tile == TileMap.EMPTY) {
                    "Flags attach to sprite tiles."
                } else {
                    "Column ${tile % columns} · Row ${tile / columns}"
                },
                color = studioTheme.colors.TextMuted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        StudioButton(
            if (tile == TileMap.EMPTY) "Choose" else "Change",
            onClick = onChooseTile,
            compact = true,
            variant = StudioButtonVariant.Ghost,
        )
    }
}

@Composable
private fun SelectedTilePreview(
    tile: Int,
    flipX: Boolean,
    flipY: Boolean,
    spriteEditor: SpriteSheetEditorModel?,
    spriteState: SpriteEditorState?,
    side: Dp,
) {
    val bitmap = if (spriteEditor != null && spriteState != null) {
        remember(spriteEditor, spriteState.pixelRevision) { spriteEditor.imageBitmap() }
    } else {
        null
    }
    val swatchBackground = studioTheme.colors.WorkspaceBackground
    val swatchBorder = studioTheme.colors.WorkspaceGridStrong
    Canvas(
        Modifier.size(side)
            .background(swatchBackground)
            .border(1.dp, studioTheme.colors.Border),
    ) {
        val columns = spriteEditor?.tileColumns ?: 0
        val tileCount = spriteEditor?.let { it.tileColumns * it.tileRows } ?: 0
        if (bitmap != null && columns > 0 && tile in 0 until tileCount &&
            tile != TileMap.EMPTY
        ) {
            drawTileBitmap(
                bitmap = bitmap,
                columns = columns,
                tile = tile,
                dstLeft = 0,
                dstTop = 0,
                cellPx = size.width.roundToInt(),
                flipX = flipX,
                flipY = flipY,
            )
        } else {
            drawLine(
                swatchBorder,
                Offset(size.width * 0.22f, size.height * 0.78f),
                Offset(size.width * 0.78f, size.height * 0.22f),
                strokeWidth = 1.dp.toPx(),
            )
        }
    }
}

private fun statusLine(state: TileMapEditorState): String {
    val dirty = if (state.hasUnsavedChanges) " · unsaved changes" else ""
    return "${state.width} × ${state.height} tiles$dirty"
}

/**
 * The "no tile" paint choice. It deliberately reuses the tile-card shape, so an
 * empty cell reads as a tile type instead of a command button.
 */
@Composable
private fun EmptyTileChoice(
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = studioTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction)
    val down = press > 0.001f
    val hoverFace = androidx.compose.ui.graphics.lerp(colors.Panel, colors.BevelLight, 0.22f)
    val surface = when {
        selected && down -> Modifier.studioSunkenBevel(colors.PressedStrong, colors)
        selected -> Modifier.studioRaisedBevel(
            background = colors.Selection,
            colors = colors,
            outline = colors.SelectionBorder,
        )
        down -> Modifier.studioSunkenBevel(colors.Pressed, colors)
        hovered -> Modifier.studioRaisedBevel(hoverFace, colors)
        else -> Modifier.studioRaisedBevel(colors.Panel, colors)
    }
    Column(
        Modifier.width(68.dp)
            .then(surface)
            .studioPressedInset(press, colors.BevelDark, colors.BevelLight)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        EmptyTileSwatch(Modifier.fillMaxWidth().aspectRatio(1f))
        Text(
            "Empty",
            color = if (selected) colors.OnSelection else colors.Text,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

/**
 * Checkerboard plus a slash, the standard "nothing here" pattern. Drawn as a
 * preview so the empty paint choice matches the spritesheet tiles it sits beside.
 */
@Composable
private fun EmptyTileSwatch(modifier: Modifier) {
    val first = studioTheme.colors.WorkspaceCheckerLight
    val second = studioTheme.colors.WorkspaceCheckerDark
    val slash = studioTheme.colors.WorkspaceGridStrong
    Canvas(modifier.background(studioTheme.colors.WorkspaceBackground).border(1.dp, studioTheme.colors.Border)) {
        val cell = 6.dp.toPx()
        var y = 0f
        var row = 0
        while (y < size.height) {
            var x = 0f
            var column = row
            while (x < size.width) {
                drawRect(
                    color = if (column % 2 == 0) first else second,
                    topLeft = Offset(x, y),
                    size = Size(cell, cell),
                )
                x += cell
                column++
            }
            y += cell
            row++
        }
        drawLine(
            slash,
            Offset(size.width * 0.22f, size.height * 0.78f),
            Offset(size.width * 0.78f, size.height * 0.22f),
            strokeWidth = max(1f, 1.dp.toPx()),
        )
    }
}

@Composable
private fun TilePicker(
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

/**
 * Draws one 8x8 spritesheet tile into [dstLeft], [dstTop]. Mirroring reuses the
 * same source tile and flips the destination about its own center, matching
 * the game runtime's `drawTile` flip behavior.
 */
private fun DrawScope.drawTileBitmap(
    bitmap: ImageBitmap,
    columns: Int,
    tile: Int,
    dstLeft: Int,
    dstTop: Int,
    cellPx: Int,
    flipX: Boolean,
    flipY: Boolean,
    alpha: Float = 1f,
) {
    val pivot = Offset(dstLeft + cellPx / 2f, dstTop + cellPx / 2f)
    withTransform({
        if (flipX || flipY) {
            scale(
                scaleX = if (flipX) -1f else 1f,
                scaleY = if (flipY) -1f else 1f,
                pivot = pivot,
            )
        }
    }) {
        drawImage(
            image = bitmap,
            srcOffset = IntOffset((tile % columns) * 8, (tile / columns) * 8),
            srcSize = IntSize(8, 8),
            dstOffset = IntOffset(dstLeft, dstTop),
            dstSize = IntSize(cellPx, cellPx),
            alpha = alpha,
            filterQuality = FilterQuality.None,
        )
    }
}

/** Translucent preview of the cells a pencil click or a paste would write. */
private fun DrawScope.drawBrushGhost(
    bitmap: ImageBitmap?,
    columns: Int,
    sheetTiles: Int,
    cells: List<TileMapPreviewCell>,
    left: Float,
    top: Float,
    zoom: Float,
    colors: StudioColors,
) {
    if (cells.isEmpty()) return
    cells.forEach { cell ->
        val dstLeft = (left + cell.x * zoom).roundToInt()
        val dstTop = (top + cell.y * zoom).roundToInt()
        val cellPx = zoom.roundToInt().coerceAtLeast(1)
        if (cell.tile != TileMap.EMPTY &&
            bitmap != null &&
            columns > 0 &&
            cell.tile in 0 until sheetTiles
        ) {
            drawTileBitmap(
                bitmap = bitmap,
                columns = columns,
                tile = cell.tile,
                dstLeft = dstLeft,
                dstTop = dstTop,
                cellPx = cellPx,
                flipX = cell.flipX,
                flipY = cell.flipY,
                alpha = 0.62f,
            )
        } else {
            drawEmptyGhost(dstLeft, dstTop, cellPx, colors)
        }
    }
    val minX = cells.minOf { it.x }
    val minY = cells.minOf { it.y }
    val maxX = cells.maxOf { it.x }
    val maxY = cells.maxOf { it.y }
    drawRect(
        colors.WorkspaceGuide.copy(alpha = 0.9f),
        Offset(left + minX * zoom, top + minY * zoom),
        Size((maxX - minX + 1) * zoom, (maxY - minY + 1) * zoom),
        style = Stroke(width = max(1f, 1.5f * zoom / 8f)),
    )
}

private fun DrawScope.drawEmptyGhost(
    dstLeft: Int,
    dstTop: Int,
    cellPx: Int,
    colors: StudioColors,
) {
    val side = cellPx.toFloat()
    drawRect(
        colors.Warning.copy(alpha = 0.14f),
        Offset(dstLeft.toFloat(), dstTop.toFloat()),
        Size(side, side),
    )
    val inset = side * 0.22f
    val line = colors.Warning.copy(alpha = 0.55f)
    val stroke = max(1f, side / 10f)
    drawLine(
        line,
        Offset(dstLeft + inset, dstTop + inset),
        Offset(dstLeft + side - inset, dstTop + side - inset),
        strokeWidth = stroke,
    )
    drawLine(
        line,
        Offset(dstLeft + side - inset, dstTop + inset),
        Offset(dstLeft + inset, dstTop + side - inset),
        strokeWidth = stroke,
    )
}
