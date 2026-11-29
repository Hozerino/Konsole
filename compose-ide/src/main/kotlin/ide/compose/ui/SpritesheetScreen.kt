package ide.compose.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.ImageBitmap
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
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.runtime.collectAsState
import ide.compose.application.SpriteSheetEditorModel
import ide.compose.application.SpriteTool
import ide.compose.application.SpriteEditorState
import konsole.Colors
import java.awt.Color as AwtColor
import javax.swing.JColorChooser

@Composable
fun SpritesheetScreen(editor: SpriteSheetEditorModel?, error: String?) {
    if (editor == null) {
        Box(
            Modifier.fillMaxSize()
                .clipToBounds()
                .background(StudioTheme.Panel, RoundedCornerShape(8.dp))
                .border(1.dp, StudioTheme.Border, RoundedCornerShape(8.dp))
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("Could not load spritesheet: ${error ?: "No editor available"}", color = StudioTheme.Warning)
        }
        return
    }

    val state by editor.state.collectAsState()
    var canvasSize by remember(editor) { mutableStateOf(IntSize.Zero) }
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .background(StudioTheme.Panel, RoundedCornerShape(8.dp))
            .border(1.dp, StudioTheme.Border, RoundedCornerShape(8.dp))
            .padding(8.dp),
    ) {
        val narrow = maxWidth < 720.dp
        if (narrow) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EditorTools(editor, state, Modifier.fillMaxWidth()) {
                    editor.fit(canvasSize.width.toFloat(), canvasSize.height.toFloat())
                }
                Row(
                    Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SpriteCanvas(editor, state, Modifier.weight(1f).fillMaxHeight()) { canvasSize = it }
                    PalettePanel(editor, state, Modifier.width(150.dp).fillMaxHeight())
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EditorTools(editor, state, Modifier.fillMaxWidth()) {
                    editor.fit(canvasSize.width.toFloat(), canvasSize.height.toFloat())
                }
                Row(
                    Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SpriteCanvas(editor, state, Modifier.weight(1f).fillMaxHeight()) { canvasSize = it }
                    PalettePanel(editor, state, Modifier.width(190.dp).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun EditorTools(
    editor: SpriteSheetEditorModel,
    state: SpriteEditorState,
    modifier: Modifier,
    onFit: () -> Unit,
) {
    Row(
        modifier.background(StudioTheme.InputBackground, RoundedCornerShape(6.dp))
            .horizontalScroll(rememberScrollState())
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SpriteTool.entries.forEach { tool ->
            val selected = state.tool == tool
            val interactionSource = remember { MutableInteractionSource() }
            val hovered by interactionSource.collectIsHoveredAsState()
            Box {
                OutlinedButton(
                    onClick = { editor.selectTool(tool) },
                    modifier = Modifier.size(40.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                    interactionSource = interactionSource,
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (selected) StudioTheme.Selection else Color.Transparent,
                        contentColor = if (selected) StudioTheme.TextBright else StudioTheme.Text,
                    ),
                ) {
                    SpriteToolIcon(tool, selected)
                }
                if (hovered) {
                    Popup(
                        alignment = Alignment.TopCenter,
                        offset = with(LocalDensity.current) {
                            IntOffset(0, 40.dp.roundToPx())
                        },
                        properties = PopupProperties(focusable = false),
                    ) {
                    Surface(
                        color = StudioTheme.PanelRaised,
                        contentColor = StudioTheme.TextBright,
                        shape = RoundedCornerShape(5.dp),
                        shadowElevation = 4.dp,
                    ) {
                        Text(
                            tool.label,
                            Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            fontSize = 12.sp,
                        )
                    }
                    }
                }
            }
        }
        OutlinedButton(onClick = onFit) { Text("Fit") }
        Text("Zoom ${state.zoom}×", color = StudioTheme.Text, fontSize = 12.sp)
        Text(
            if (state.hoverX == null || state.hoverY == null) {
                "Pixel: —  Tile: —"
            } else {
                "Pixel: ${state.hoverX}, ${state.hoverY}  Tile: ${state.hoverX / 8}, ${state.hoverY / 8}"
            },
            color = StudioTheme.TextMuted,
            fontSize = 11.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun SpriteToolIcon(tool: SpriteTool, selected: Boolean) {
    val color = if (selected) StudioTheme.TextBright else StudioTheme.Text
    Canvas(Modifier.size(20.dp)) {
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
            SpriteTool.SELECT -> drawRect(
                color,
                topLeft = Offset(size.width * 0.2f, size.height * 0.2f),
                size = Size(size.width * 0.6f, size.height * 0.6f),
                style = Stroke(width = stroke),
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

    Canvas(
        modifier.clipToBounds()
            .background(StudioTheme.EditorBackground, RoundedCornerShape(6.dp))
            .border(1.dp, StudioTheme.Border, RoundedCornerShape(6.dp))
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
                            PointerEventType.Scroll -> {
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

        for (x in 8 until editor.width step 8) {
            val gridX = left + x * state.zoom
            drawLine(Color.White.copy(alpha = 0.16f), Offset(gridX, top), Offset(gridX, top + sheetHeight))
        }
        for (y in 8 until editor.height step 8) {
            val gridY = top + y * state.zoom
            drawLine(Color.White.copy(alpha = 0.16f), Offset(left, gridY), Offset(left + sheetWidth, gridY))
        }

        editor.previewPixels().forEach { (x, y) ->
            drawRect(
                colorFromRgba(state.selectedColor).copy(alpha = 0.65f),
                Offset(left + x * state.zoom, top + y * state.zoom),
                Size(state.zoom.toFloat(), state.zoom.toFloat()),
            )
        }
        editor.pastePreview()?.let { paste ->
            paste.pixels.forEachIndexed { index, color ->
                val px = index % paste.width
                val py = index / paste.width
                drawRect(
                    colorFromRgba(color).copy(alpha = 0.65f),
                    Offset(left + (paste.x + px) * state.zoom, top + (paste.y + py) * state.zoom),
                    Size(state.zoom.toFloat(), state.zoom.toFloat()),
                )
            }
        }
        state.selection?.let { selection ->
            drawRect(
                Color(0xFFFFE066),
                Offset(left + selection.left * state.zoom, top + selection.top * state.zoom),
                Size(selection.width * state.zoom.toFloat(), selection.height * state.zoom.toFloat()),
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }
        if (state.hoverX != null && state.hoverY != null) {
            drawRect(
                Color.White.copy(alpha = 0.9f),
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
    Column(
        modifier.background(StudioTheme.EditorBackground, RoundedCornerShape(6.dp)).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Text("PALETTE", color = StudioTheme.TextMuted, fontSize = 11.sp)
        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
            columns = androidx.compose.foundation.lazy.grid.GridCells.Fixed(4),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(state.palette.size + 1) { index ->
                val color = if (index == state.palette.size) Colors.TRANSPARENT else state.palette[index]
                PaletteSwatch(
                    color = color,
                    selected = state.selectedColor == color,
                    onClick = { editor.selectedColor(color) },
                )
            }
        }
        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val initialColor = state.selectedColor.toAwtColor()
                val selectedColor = JColorChooser.showDialog(
                    null,
                    "Choose palette color",
                    initialColor,
                )
                if (selectedColor != null) {
                    editor.addPaletteColor(selectedColor.toRgba8888())
                }
            },
        ) { Text("Add color", fontSize = 11.sp) }
        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = editor::removeSelectedPaletteColor,
            enabled = state.selectedColor != Colors.TRANSPARENT &&
                state.selectedColor in state.palette &&
                state.palette.size > 1 &&
            state.selectedColorPixelCount == 0,
        ) { Text("Remove selected", fontSize = 10.sp) }
        val selected = state.selectedColor
        val paletteInfo = when {
            selected == Colors.TRANSPARENT -> "Eraser"
            selected !in state.palette -> "Select a palette color to remove"
            state.selectedColorPixelCount > 0 ->
                "#${String.format("%08X", selected)}: ${state.selectedColorPixelCount} pixels; recolor first"
            state.palette.size <= 1 -> "Keep at least one paint color"
            else -> "#${String.format("%08X", selected)} is unused"
        }
        Text(paletteInfo, color = StudioTheme.Text, fontSize = 10.sp, lineHeight = 14.sp)
        if (state.status.isNotEmpty()) {
            Text(state.status, color = StudioTheme.Warning, fontSize = 10.sp, lineHeight = 14.sp)
        }
        Text(
            "Wheel: zoom\nSpace/middle drag: pan\nCtrl+Z/Y: undo/redo\nCtrl+X/C/V: cut/copy/paste\nDelete: clear selection\nEsc: cancel paste",
            color = StudioTheme.TextMuted,
            fontSize = 9.sp,
            lineHeight = 13.sp,
        )
    }
}

@Composable
private fun PaletteSwatch(color: Int, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(30.dp)
            .background(
                if (color == Colors.TRANSPARENT) Color(0xFF41464E) else colorFromRgba(color),
                RoundedCornerShape(4.dp),
            )
            .then(
                if (selected) Modifier.border(2.dp, Color.White, RoundedCornerShape(4.dp))
                else Modifier.border(1.dp, Color(0xFF596270), RoundedCornerShape(4.dp)),
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (color == Colors.TRANSPARENT) Text("×", color = Color.White, fontSize = 19.sp)
    }
}

private fun colorFromRgba(value: Int): Color = Color(
    red = (value ushr 24 and 0xff) / 255f,
    green = (value ushr 16 and 0xff) / 255f,
    blue = (value ushr 8 and 0xff) / 255f,
    alpha = (value and 0xff) / 255f,
)

private fun Int.toAwtColor(): AwtColor =
    AwtColor(this ushr 24 and 0xff, this ushr 16 and 0xff, this ushr 8 and 0xff)

private fun AwtColor.toRgba8888(): Int =
    (red shl 24) or (green shl 16) or (blue shl 8) or 0xff
