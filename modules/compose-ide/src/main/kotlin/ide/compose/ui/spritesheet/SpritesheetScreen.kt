package ide.compose.ui.spritesheet

import ide.compose.ui.components.*
import ide.compose.ui.palette.PaletteEditor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.runtime.collectAsState
import ide.compose.application.model.SpriteSheetEditorModel
import ide.compose.application.model.SpriteTool
import ide.compose.application.model.SpriteEditorState
import ide.compose.ui.palette.PaletteEditorItem
import ide.compose.ui.palette.studioPaletteStyle
import ide.compose.ui.palette.rgbaToComposeColor
import konsole.Colors

@Composable
fun SpritesheetScreen(editor: SpriteSheetEditorModel?, error: String?) {
    if (editor == null) {
        val colors = studioTheme.colors
        Box(
            Modifier.fillMaxSize()
                .clipToBounds()
                .background(colors.Window)
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "Could not load spritesheet: ${error ?: "No editor available"}",
                Modifier.studioRaisedBevel(colors.Panel, colors)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                color = colors.Error,
                fontSize = 13.sp,
            )
        }
        return
    }

    val state by editor.state.collectAsState()
    var canvasSize by remember(editor) { mutableStateOf(IntSize.Zero) }
    ArtworkEditorLayout(
        toolbar = { modifier ->
            EditorTools(editor, state, modifier) {
                editor.fit(canvasSize.width.toFloat(), canvasSize.height.toFloat())
            }
        },
        canvas = { modifier ->
            SpriteCanvas(editor, state, modifier) { canvasSize = it }
        },
        sidePanel = { modifier -> PalettePanel(editor, state, modifier) },
    )
}

@Composable
private fun EditorTools(
    editor: SpriteSheetEditorModel,
    state: SpriteEditorState,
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
            listOf(SpriteTool.PENCIL, SpriteTool.FILL, SpriteTool.SELECT),
            listOf(SpriteTool.LINE, SpriteTool.CIRCLE, SpriteTool.RECTANGLE),
        )
        toolGroups.forEachIndexed { groupIndex, tools ->
            if (groupIndex > 0) EditorToolbarDivider()
            tools.forEach { tool ->
                val selected = state.tool == tool
                val interactionSource = remember { MutableInteractionSource() }
                val hovered by interactionSource.collectIsHoveredAsState()
                Box {
                    StudioIconButton(
                        onClick = { editor.selectTool(tool) },
                        selected = selected,
                        size = 30.dp,
                    ) { color ->
                        SpriteToolIcon(tool, color)
                    }
                    if (hovered) {
                        Popup(
                            alignment = Alignment.TopCenter,
                            offset = with(LocalDensity.current) {
                                IntOffset(0, 32.dp.roundToPx())
                            },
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
                "PIXEL —  TILE —"
            } else {
                "PIXEL ${state.hoverX}, ${state.hoverY}  TILE ${state.hoverX / 8}, ${state.hoverY / 8}"
            },
            color = colors.TextMuted,
            fontFamily = studioTheme.type.mono,
            fontSize = 12.sp,
            maxLines = 1,
        )
    }
}

@Composable
internal fun SpriteToolIcon(tool: SpriteTool, color: Color) {
    Canvas(Modifier.size(16.dp)) {
        val stroke = 1.8.dp.toPx()
        val start = Offset(size.width * 0.22f, size.height * 0.78f)
        val end = Offset(size.width * 0.76f, size.height * 0.24f)
        when (tool) {
            SpriteTool.PENCIL -> {
                drawLine(color, start, end, strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(
                    color,
                    Offset(start.x - stroke * 0.3f, start.y + stroke * 0.3f),
                    Offset(start.x + stroke * 0.7f, start.y - stroke * 0.7f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color,
                    Offset(end.x - stroke * 0.45f, end.y + stroke * 0.45f),
                    Offset(end.x + stroke * 0.45f, end.y - stroke * 0.45f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
            SpriteTool.FILL -> {
                val bucket = Path().apply {
                    moveTo(size.width * 0.2f, size.height * 0.45f)
                    lineTo(size.width * 0.68f, size.height * 0.45f)
                    lineTo(size.width * 0.58f, size.height * 0.82f)
                    lineTo(size.width * 0.3f, size.height * 0.82f)
                    close()
                    moveTo(size.width * 0.28f, size.height * 0.4f)
                    lineTo(size.width * 0.53f, size.height * 0.16f)
                    lineTo(size.width * 0.78f, size.height * 0.41f)
                }
                drawPath(bucket, color, style = Stroke(width = stroke, cap = StrokeCap.Round))
                drawLine(
                    color,
                    Offset(size.width * 0.74f, size.height * 0.68f),
                    Offset(size.width * 0.84f, size.height * 0.8f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
            SpriteTool.LINE -> {
                drawLine(color, start, end, strokeWidth = stroke, cap = StrokeCap.Round)
                drawCircle(color, radius = stroke * 1.2f, center = start)
                drawCircle(color, radius = stroke * 1.2f, center = end)
            }
            SpriteTool.CIRCLE -> drawCircle(
                color,
                radius = size.minDimension * 0.32f,
                center = Offset(size.width / 2f, size.height / 2f),
                style = Stroke(width = stroke),
            )
            SpriteTool.RECTANGLE -> drawRect(
                color,
                topLeft = Offset(size.width * 0.16f, size.height * 0.24f),
                size = Size(size.width * 0.68f, size.height * 0.52f),
                style = Stroke(width = stroke),
            )
            SpriteTool.SELECT -> drawRect(
                color,
                topLeft = Offset(size.width * 0.2f, size.height * 0.2f),
                size = Size(size.width * 0.6f, size.height * 0.6f),
                style = dottedStroke(stroke),
            )
        }
    }
}

@Composable
private fun SpriteCanvas(
    editor: SpriteSheetEditorModel,
    state: SpriteEditorState,
    modifier: Modifier,
    onCanvasSizeChanged: (IntSize) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    var canvasSize by remember(editor) { mutableStateOf(IntSize.Zero) }
    var spacePressed by remember(editor) { mutableStateOf(false) }
    val isSpacePressed by rememberUpdatedState(spacePressed)
    val bitmap = remember(editor, state.pixelRevision) { editor.imageBitmap() }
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
            .border(1.dp, canvasColors.BorderStrong)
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
                } else if (event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.Delete, Key.Backspace -> { editor.deleteSelection(); true }
                        Key.Escape -> { editor.cancelPaste(); true }
                        else -> false
                    }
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
        val left = (viewWidth - editor.width * state.zoom) / 2f + state.offsetX
        val top = (viewHeight - editor.height * state.zoom) / 2f + state.offsetY
        val sheetWidth = editor.width * state.zoom.toFloat()
        val sheetHeight = editor.height * state.zoom.toFloat()

        drawImage(
            image = bitmap,
            dstOffset = androidx.compose.ui.unit.IntOffset(left.toInt(), top.toInt()),
            dstSize = IntSize(sheetWidth.toInt(), sheetHeight.toInt()),
            filterQuality = FilterQuality.None,
        )

        for (x in 0..editor.width step 8) {
            val gridX = left + x * state.zoom
            drawLine(canvasColors.WorkspaceGrid, Offset(gridX, top), Offset(gridX, top + sheetHeight))
        }
        for (y in 0..editor.height step 8) {
            val gridY = top + y * state.zoom
            drawLine(canvasColors.WorkspaceGrid, Offset(left, gridY), Offset(left + sheetWidth, gridY))
        }

        editor.previewPixels().forEach { (x, y) ->
            drawRect(
                rgbaToComposeColor(state.selectedColor).copy(alpha = 0.65f),
                Offset(left + x * state.zoom, top + y * state.zoom),
                Size(state.zoom.toFloat(), state.zoom.toFloat()),
            )
        }
        editor.pastePreview()?.let { paste ->
            paste.pixels.forEachIndexed { index, color ->
                val px = index % paste.width
                val py = index / paste.width
                drawRect(
                    rgbaToComposeColor(color).copy(alpha = 0.65f),
                    Offset(left + (paste.x + px) * state.zoom, top + (paste.y + py) * state.zoom),
                    Size(state.zoom.toFloat(), state.zoom.toFloat()),
                )
            }
        }
        state.selection?.let { selection ->
            drawRect(
                canvasColors.WorkspaceGuide,
                Offset(left + selection.left * state.zoom, top + selection.top * state.zoom),
                Size(selection.width * state.zoom.toFloat(), selection.height * state.zoom.toFloat()),
                style = dottedStroke(1.5.dp.toPx()),
            )
        }
        if (state.hoverX != null && state.hoverY != null) {
            drawRect(
                canvasColors.WorkspaceGridStrong,
                Offset(left + state.hoverX * state.zoom, top + state.hoverY * state.zoom),
                Size(state.zoom.toFloat(), state.zoom.toFloat()),
                style = Stroke(width = maxOf(1f, state.zoom / 4f)),
            )
        }
    }
}

@Composable
private fun PalettePanel(
    editor: SpriteSheetEditorModel,
    state: SpriteEditorState,
    modifier: Modifier,
) {
    val usage = remember(state.pixelRevision, state.palette) { editor.pixelCountsSnapshot() }
    val colorItems = state.palette.mapIndexed { index, color ->
        val alias = state.paletteEntries.firstOrNull { it.color == color }?.alias.orEmpty()
        val count = usage[color] ?: 0
        val pixels = if (count == 1) "pixel" else "pixels"
        PaletteEditorItem(
            key = paletteKey(index),
            color = color,
            alias = alias,
            usage = if (count > 0) {
                "Used by $count $pixels on this sheet."
            } else {
                "Not used on this sheet yet."
            },
            removable = state.palette.size > 1 && count == 0,
            removeHint = when {
                state.palette.size <= 1 -> "Keep at least one paint color."
                count > 0 -> "Recolor the $count $pixels first, then remove this color."
                else -> null
            },
        )
    }
    val eraser = PaletteEditorItem(
        key = ERASER_KEY,
        color = Colors.TRANSPARENT,
        alias = "",
        usage = "Clears pixels back to transparent.",
        editable = false,
        removable = false,
    )
    val items = listOf(eraser) + colorItems
    val selectedKey = when {
        state.selectedColor == Colors.TRANSPARENT -> ERASER_KEY
        else -> state.palette.indexOf(state.selectedColor)
            .takeIf { it >= 0 }
            ?.let(::paletteKey)
    }

    val colors = studioTheme.colors
    val scrollState = rememberScrollState()
    Box(
        modifier.studioRaisedBevel(colors.Panel, colors),
    ) {
        Column(
            Modifier.fillMaxSize()
                .padding(10.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PaletteEditor(
                items = items,
                selectedKey = selectedKey,
                style = studioPaletteStyle(),
                title = "PALETTE",
                subtitle = "Pick a swatch to paint with it. Named colors can be used in code.",
                addLabel = "Add color",
                allowEmptyAliases = true,
                compact = true,
                onSelect = { key ->
                    if (key == ERASER_KEY) {
                        editor.selectedColor(Colors.TRANSPARENT)
                    } else {
                        paletteIndex(key)?.let { editor.state.value.palette.getOrNull(it) }
                            ?.let(editor::selectedColor)
                    }
                },
                onAddColor = { color -> editor.addPaletteColor(color) },
                onRename = { key, alias ->
                    paletteIndex(key)?.let { editor.state.value.palette.getOrNull(it) }
                        ?.let { color -> editor.renamePaletteColor(color, alias) }
                },
                onChangeColor = { key, color ->
                    paletteIndex(key)?.let { editor.state.value.palette.getOrNull(it) }
                        ?.let { previous -> editor.recolorPaletteColor(previous, color) }
                },
                onRemove = { key ->
                    paletteIndex(key)?.let { editor.state.value.palette.getOrNull(it) }
                        ?.let(editor::removePaletteColor)
                },
                status = state.status.ifBlank { null },
                trailing = {
                    StudioHelpPopover(
                        title = "Canvas shortcuts",
                        shortcuts = listOf(
                            "Wheel" to "Zoom",
                            "Space / middle" to "Pan",
                            "Ctrl+Z / Y" to "Undo / redo",
                            "Ctrl+X / C / V" to "Cut / copy / paste",
                            "Delete" to "Clear selection",
                            "Esc" to "Cancel paste",
                        ),
                    )
                },
            )
        }
        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(scrollState),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
                .padding(vertical = 4.dp, horizontal = 2.dp),
            style = androidx.compose.foundation.ScrollbarStyle(
                minimalHeight = 28.dp,
                thickness = 10.dp,
                shape = androidx.compose.ui.graphics.RectangleShape,
                hoverDurationMillis = 250,
                unhoverColor = colors.Border,
                hoverColor = colors.Accent,
            ),
        )
    }
}

private fun paletteKey(index: Int): String = "color:$index"

private fun paletteIndex(key: String): Int? = key.removePrefix("color:").toIntOrNull()

private const val ERASER_KEY = "eraser"
