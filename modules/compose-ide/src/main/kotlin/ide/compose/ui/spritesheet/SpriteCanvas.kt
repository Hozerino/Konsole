package ide.compose.ui.spritesheet

import ide.compose.application.model.*
import ide.compose.ui.components.*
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
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import ide.compose.application.model.SpriteSheetEditorModel
import ide.compose.application.model.SpriteEditorState
import ide.compose.ui.palette.rgbaToComposeColor

@Composable
internal fun SpriteCanvas(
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
