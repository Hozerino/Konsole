package ide.compose.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
import ide.compose.application.SpriteSheetEditorModel
import ide.compose.application.SpriteTool
import ide.compose.application.SpriteEditorState
import konsole.Colors
import kotlin.math.max

@Composable
fun SpritesheetScreen(editor: SpriteSheetEditorModel?, error: String?) {
    if (editor == null) {
        Box(
            Modifier.fillMaxSize()
                .background(Color(0xFF151B23), RoundedCornerShape(8.dp))
                .border(1.dp, Color(0xFF354354), RoundedCornerShape(8.dp))
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("Could not load spritesheet: ${error ?: "No editor available"}", color = Color(0xFFE6B566))
        }
        return
    }

    val state by editor.state.collectAsState()
    var canvasSize by remember(editor) { mutableStateOf(IntSize.Zero) }
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .background(Color(0xFF151B23), RoundedCornerShape(8.dp))
            .border(1.dp, Color(0xFF354354), RoundedCornerShape(8.dp))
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
        modifier.background(Color(0xFF1B2430), RoundedCornerShape(6.dp))
            .horizontalScroll(rememberScrollState())
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SpriteTool.entries.forEach { tool ->
            val selected = state.tool == tool
            OutlinedButton(
                onClick = { editor.selectTool(tool) },
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (selected) Color(0xFF27384A) else Color.Transparent,
                    contentColor = if (selected) Color(0xFF8AB4F8) else Color(0xFFD8DEE9),
                ),
            ) {
                Text(tool.label)
            }
        }
        OutlinedButton(onClick = onFit) { Text("Fit") }
        Text("Zoom ${state.zoom}×", color = Color(0xFFB5C0CD), fontSize = 12.sp)
        Text(
            if (state.hoverX == null || state.hoverY == null) {
                "Pixel: —  Tile: —"
            } else {
                "Pixel: ${state.hoverX}, ${state.hoverY}  Tile: ${state.hoverX / 8}, ${state.hoverY / 8}"
            },
            color = Color(0xFF9AA7B7),
            fontSize = 11.sp,
            maxLines = 1,
        )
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
        modifier.background(Color(0xFF111820), RoundedCornerShape(6.dp))
            .border(1.dp, Color(0xFF354354), RoundedCornerShape(6.dp))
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
        val checkerCell = max(8f, state.zoom * 4f)
        var checkerY = top
        var row = 0
        while (checkerY < top + sheetHeight) {
            var checkerX = left
            var column = 0
            while (checkerX < left + sheetWidth) {
                if ((row + column) % 2 == 0) {
                    drawRect(
                        Color(0xFF353941),
                        Offset(checkerX, checkerY),
                        Size(minOf(checkerCell, left + sheetWidth - checkerX), minOf(checkerCell, top + sheetHeight - checkerY)),
                    )
                }
                checkerX += checkerCell
                column++
            }
            checkerY += checkerCell
            row++
        }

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
                style = Stroke(width = max(1f, state.zoom / 4f)),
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
    var colorInput by remember(editor) { mutableStateOf("") }
    Column(
        modifier.background(Color(0xFF111820), RoundedCornerShape(6.dp)).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Text("PALETTE", color = Color(0xFF9AA7B7), fontSize = 11.sp)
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
        BasicTextField(
            value = colorInput,
            onValueChange = { colorInput = it },
            modifier = Modifier.fillMaxWidth()
                .background(Color(0xFF1B2430), RoundedCornerShape(5.dp))
                .padding(8.dp),
            singleLine = true,
            textStyle = TextStyle(color = Color(0xFFD8DEE9), fontSize = 11.sp),
            decorationBox = { inner ->
                Box {
                    if (colorInput.isEmpty()) Text("RRGGBB[AA]", color = Color(0xFF8492A3), fontSize = 11.sp)
                    inner()
                }
            },
        )
        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val parsed = parseColorInput(colorInput)
                if (parsed == null) editor.showStatus("Enter a color as RRGGBB or RRGGBBAA")
                else {
                    editor.addPaletteColor(parsed)
                    colorInput = ""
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
        Text(paletteInfo, color = Color(0xFFB5C0CD), fontSize = 10.sp, lineHeight = 14.sp)
        if (state.status.isNotEmpty()) {
            Text(state.status, color = Color(0xFFE6B566), fontSize = 10.sp, lineHeight = 14.sp)
        }
        Text(
            "Wheel: zoom\nSpace/middle drag: pan\nCtrl+Z/Y: undo/redo\nCtrl+X/C/V: cut/copy/paste\nDelete: clear selection\nEsc: cancel paste",
            color = Color(0xFF8492A3),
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

private fun parseColorInput(input: String): Int? {
    val value = input.trim().removePrefix("#").removePrefix("0x")
    if ((value.length != 6 && value.length != 8) || value.any { it.digitToIntOrNull(16) == null }) return null
    return (if (value.length == 6) "${value}FF" else value)
        .toLongOrNull(16)?.toInt()?.takeIf { it and 0xff != 0 }
}

private fun colorFromRgba(value: Int): Color = Color(
    red = (value ushr 24 and 0xff) / 255f,
    green = (value ushr 16 and 0xff) / 255f,
    blue = (value ushr 8 and 0xff) / 255f,
    alpha = (value and 0xff) / 255f,
)
