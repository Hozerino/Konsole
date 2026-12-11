package ide.compose.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.areAnyPressed
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import ide.compose.application.SpriteEditorState
import ide.compose.application.SpriteSheetEditorModel
import ide.compose.application.SpriteTool
import ide.compose.application.TileMapEditorModel
import ide.compose.application.TileMapEditorState
import ide.compose.application.TileMapTool
import konsole.TileMap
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
    onApplyMapSize: (Int, Int) -> Boolean,
) {
    if (mapEditor == null) {
        Box(
            Modifier.fillMaxSize()
                .clipToBounds()
                .background(StudioTheme.EditorBackground)
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("Could not load tile map: ${error ?: "No editor available"}", color = StudioTheme.Warning)
        }
        return
    }

    val state by mapEditor.state.collectAsState()
    var canvasSize by remember(mapEditor) { mutableStateOf(IntSize.Zero) }
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .background(StudioTheme.EditorBackground)
            .padding(8.dp),
    ) {
        val narrow = maxWidth < 820.dp
        if (narrow) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MapTools(mapEditor, state, spriteEditor, Modifier.fillMaxWidth()) {
                    mapEditor.fit(canvasSize.width.toFloat(), canvasSize.height.toFloat())
                }
                Row(
                    Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MapCanvas(mapEditor, spriteEditor, spriteState, state, Modifier.weight(1f).fillMaxHeight()) {
                        canvasSize = it
                    }
                    TileMapSidePanel(
                        mapEditor,
                        state,
                        spriteEditor,
                        spriteState,
                        Modifier.width(220.dp).fillMaxHeight(),
                        onApplyMapSize,
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MapTools(mapEditor, state, spriteEditor, Modifier.fillMaxWidth()) {
                    mapEditor.fit(canvasSize.width.toFloat(), canvasSize.height.toFloat())
                }
                Row(
                    Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MapCanvas(mapEditor, spriteEditor, spriteState, state, Modifier.weight(1f).fillMaxHeight()) {
                        canvasSize = it
                    }
                    TileMapSidePanel(
                        mapEditor,
                        state,
                        spriteEditor,
                        spriteState,
                        Modifier.width(300.dp).fillMaxHeight(),
                        onApplyMapSize,
                    )
                }
            }
        }
    }
}

@Composable
private fun MapTools(
    editor: TileMapEditorModel,
    state: TileMapEditorState,
    spriteEditor: SpriteSheetEditorModel?,
    modifier: Modifier,
    onFit: () -> Unit,
) {
    Row(
        modifier.background(StudioTheme.Panel)
            .border(1.dp, StudioTheme.Border)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TileMapTool.entries.forEach { tool ->
            val spriteTool = when (tool) {
                TileMapTool.PENCIL -> SpriteTool.PENCIL
                TileMapTool.FILL -> SpriteTool.FILL
                TileMapTool.LINE -> SpriteTool.LINE
                TileMapTool.CIRCLE -> SpriteTool.CIRCLE
                TileMapTool.SELECT -> SpriteTool.SELECT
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
                            Modifier.background(StudioTheme.PanelRaised)
                                .border(1.dp, StudioTheme.BorderStrong)
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                        ) {
                            Text(tool.label, color = StudioTheme.TextBright, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
        Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(16.dp).background(StudioTheme.Border))
        StudioButton("Undo", onClick = editor::undo, enabled = editor.canUndo(), compact = true)
        StudioButton("Redo", onClick = editor::redo, enabled = editor.canRedo(), compact = true)
        StudioButton("Fit", onClick = onFit, compact = true)
        Text(
            "ZOOM ${state.zoom}×",
            color = StudioTheme.TextMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
        )
        Text(
            if (state.hoverX == null || state.hoverY == null) {
                "CELL —  TILE —"
            } else {
                "CELL ${state.hoverX}, ${state.hoverY}  TILE ${editor.tileAt(state.hoverX, state.hoverY)}"
            },
            color = StudioTheme.TextFaint,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            maxLines = 1,
        )
        Box(Modifier.weight(1f))
        Text(
            if (state.selectedTile == TileMap.EMPTY) {
                "EMPTY CELL"
            } else {
                "TILE ${state.selectedTile} · BRUSH ${state.selectedTileWidth}×${state.selectedTileHeight}"
            },
            color = StudioTheme.Accent,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            maxLines = 1,
        )
        if (spriteEditor == null) {
            Text(
                "NO SPRITESHEET",
                color = StudioTheme.Warning,
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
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

    Canvas(
        modifier.clipToBounds()
            .background(StudioTheme.EditorBackground)
            .border(1.dp, StudioTheme.Border)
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
                        else -> false
                    }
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

                    if (!panning) {
                        editor.beginStroke(
                            down.position.x,
                            down.position.y,
                            canvasSize.width.toFloat(),
                            canvasSize.height.toFloat(),
                        )
                    }

                    var previous = down.position
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.first()
                        if (panning) {
                            val delta = change.position - previous
                            if (delta != Offset.Zero) editor.panBy(delta.x, delta.y)
                        } else if (change.position != previous) {
                            editor.dragTo(
                                change.position.x,
                                change.position.y,
                                canvasSize.width.toFloat(),
                                canvasSize.height.toFloat(),
                            )
                        }
                        previous = change.position
                        change.consume()
                        if (!event.buttons.areAnyPressed) break
                    }
                    if (!panning) editor.endStroke()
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
                        StudioTheme.Window.copy(alpha = 0.45f),
                        Offset(dstLeft.toFloat(), dstTop.toFloat()),
                        Size(cellPx.toFloat(), cellPx.toFloat()),
                    )
                    continue
                }
                if (bitmap != null && columns > 0 && tile in 0 until sheetTiles) {
                    drawImage(
                        image = bitmap,
                        srcOffset = IntOffset((tile % columns) * 8, (tile / columns) * 8),
                        srcSize = IntSize(8, 8),
                        dstOffset = IntOffset(dstLeft, dstTop),
                        dstSize = IntSize(cellPx, cellPx),
                        filterQuality = FilterQuality.None,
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
                    flags.take(3).forEachIndexed { index, name ->
                        drawRect(
                            flagColor(name),
                            Offset(dstLeft + zoom - dot - index * (dot + 1f), dstTop.toFloat()),
                            Size(dot, dot),
                        )
                    }
                }
            }
        }

        if (zoom >= 5f) {
            val line = Color.White.copy(alpha = 0.12f)
            for (x in startX..endX) {
                val gridX = left + x * zoom
                drawLine(line, Offset(gridX, 0f), Offset(gridX, viewHeight))
            }
            for (y in startY..endY) {
                val gridY = top + y * zoom
                drawLine(line, Offset(0f, gridY), Offset(viewWidth, gridY))
            }
        }

        state.preview.forEach { cell ->
            drawRect(
                StudioTheme.Accent.copy(alpha = 0.32f),
                Offset(left + cell.x * zoom, top + cell.y * zoom),
                Size(zoom, zoom),
            )
        }

        state.selection?.let { selection ->
            drawRect(
                StudioTheme.Accent.copy(alpha = 0.18f),
                Offset(left + selection.left * zoom, top + selection.top * zoom),
                Size(selection.width * zoom, selection.height * zoom),
            )
            drawRect(
                StudioTheme.Accent,
                Offset(left + selection.left * zoom, top + selection.top * zoom),
                Size(selection.width * zoom, selection.height * zoom),
                style = Stroke(width = max(1f, 1.5.dp.toPx())),
            )
        }

        if (state.hoverX != null && state.hoverY != null) {
            drawRect(
                Color.White.copy(alpha = 0.9f),
                Offset(left + state.hoverX * zoom, top + state.hoverY * zoom),
                Size(zoom, zoom),
                style = Stroke(width = max(1f, zoom / 8f)),
            )
        }
    }
}

@Composable
private fun TileMapSidePanel(
    editor: TileMapEditorModel,
    state: TileMapEditorState,
    spriteEditor: SpriteSheetEditorModel?,
    spriteState: SpriteEditorState?,
    modifier: Modifier,
    onApplyMapSize: (Int, Int) -> Boolean,
) {
    var widthText by remember(editor, state.width) { mutableStateOf(state.width.toString()) }
    var heightText by remember(editor, state.height) { mutableStateOf(state.height.toString()) }
    val width = widthText.trim().toIntOrNull()
    val height = heightText.trim().toIntOrNull()
    val sizeError = when {
        width == null || height == null -> "Enter whole numbers."
        width !in 1..4096 || height !in 1..4096 -> "Map size must be between 1 and 4096 tiles."
        else -> null
    }
    val canApply = sizeError == null
    val scrollState = rememberScrollState()

    Box(
        modifier.background(StudioTheme.EditorBackground)
            .border(1.dp, StudioTheme.Border),
    ) {
        Column(
            Modifier.fillMaxSize()
                .padding(9.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            StudioSectionLabel("MAP SIZE")
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StudioTextField(
                    value = widthText,
                    onValueChange = { widthText = it.filter(Char::isDigit).take(4) },
                    modifier = Modifier.weight(1f),
                    label = "Width",
                    monospace = true,
                    isError = sizeError != null,
                    minHeight = StudioMetric.ControlSmall,
                )
                StudioTextField(
                    value = heightText,
                    onValueChange = { heightText = it.filter(Char::isDigit).take(4) },
                    modifier = Modifier.weight(1f),
                    label = "Height",
                    monospace = true,
                    isError = sizeError != null,
                    minHeight = StudioMetric.ControlSmall,
                )
            }
            StudioButton(
                "Apply size",
                onClick = { if (canApply) onApplyMapSize(width!!, height!!) },
                enabled = canApply && (width != state.width || height != state.height),
                compact = true,
                variant = StudioButtonVariant.Secondary,
            )
            Text(
                sizeError ?: "Stored in konsole.properties. Resizing keeps overlapping cells.",
                color = if (sizeError != null) StudioTheme.Error else StudioTheme.TextMuted,
                fontSize = 9.sp,
                lineHeight = 13.sp,
            )

            StudioDivider()

            StudioSectionLabel("TILES")
            if (spriteEditor != null && spriteState != null) {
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
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (state.selectedTile == TileMap.EMPTY) {
                            "Empty cell"
                        } else {
                            "Tile ${state.selectedTile} · " +
                                "column ${state.selectedTile % spriteEditor.tileColumns}, " +
                                "row ${state.selectedTile / spriteEditor.tileColumns}"
                        },
                        Modifier.weight(1f),
                        color = StudioTheme.TextFaint,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                    )
                    StudioButton(
                        "Empty",
                        onClick = { editor.selectTile(TileMap.EMPTY) },
                        compact = true,
                        variant = StudioButtonVariant.Ghost,
                    )
                }

                StudioDivider()

                TileFlagsContent(
                    editor = editor,
                    state = state,
                    tileIndex = state.selectedTile,
                )
            } else {
                Text(
                    "Load a spritesheet to choose paint tiles.",
                    color = StudioTheme.TextMuted,
                    fontSize = 10.sp,
                )
            }

            StudioDivider()

            Text(
                if (state.status.isBlank()) statusLine(state) else state.status,
                color = if (state.hasUnsavedChanges) StudioTheme.Warning else StudioTheme.TextMuted,
                fontSize = 9.sp,
                lineHeight = 13.sp,
            )
            Text(
                "Left drag: paint/select\nMiddle/Space drag: pan\nWheel: zoom\nCtrl+Z/Y: undo/redo\nDelete: clear selection",
                color = StudioTheme.TextFaint,
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp,
                lineHeight = 12.sp,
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
                unhoverColor = StudioTheme.Border.copy(alpha = 0.55f),
                hoverColor = StudioTheme.Accent.copy(alpha = 0.8f),
            ),
        )
    }
}

private fun statusLine(state: TileMapEditorState): String {
    val dirty = if (state.hasUnsavedChanges) " · unsaved changes" else ""
    return "${state.width} × ${state.height} tiles$dirty"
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
    Canvas(
        Modifier.fillMaxWidth()
            .aspectRatio(spriteEditor.width.toFloat() / spriteEditor.height.toFloat())
            .background(StudioTheme.Window)
            .border(1.dp, StudioTheme.Border)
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
                StudioTheme.Accent,
                Offset(
                    (selectedTile % columns) * cellWidth,
                    (selectedTile / columns) * cellHeight,
                ),
                Size(cellWidth * selectedTileWidth, cellHeight * selectedTileHeight),
                style = Stroke(width = 2.dp.toPx()),
            )
        }
        val line = Color.White.copy(alpha = 0.12f)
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
