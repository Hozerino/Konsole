package ide.compose.ui.code

import ide.compose.ui.code.preview.*
import ide.compose.application.model.*
import ide.compose.ui.code.intellisense.*
import ide.compose.ui.components.*
import ide.compose.ui.spritesheet.imageBitmap
import konsole.TileMap
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.application.model.SpriteEditorState
import ide.compose.application.model.SpriteSheetEditorModel
import ide.compose.application.model.TileMapEditorModel
import ide.compose.application.model.TileMapEditorState
import ide.compose.domain.ApiDocumentation
import kotlin.math.max
import kotlin.math.roundToInt
import java.awt.Cursor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun SourceEditor(
    source: String,
    onSourceChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    paletteAliases: List<String> = emptyList(),
    onApiSymbolClick: (String, Int) -> Unit,
    onCaretPositionChange: (Int, Int) -> Unit,
    editable: Boolean = true,
    spriteEditor: SpriteSheetEditorModel? = null,
    spriteState: SpriteEditorState? = null,
    mapEditor: TileMapEditorModel? = null,
    mapState: TileMapEditorState? = null,
    spritesheetError: String? = null,
    tileMapError: String? = null,
) {
    val editorColors = studioTheme.colors
    val linkUnderlineColor = editorColors.Accent
    var editorValue by remember {
        mutableStateOf(TextFieldValue(source, selection = TextRange(0)))
    }
    var completionCursor by remember { mutableStateOf<Int?>(null) }
    var parameterInfo by remember { mutableStateOf<ParameterInfo?>(null) }
    var parameterInfoSize by remember { mutableStateOf(IntSize.Zero) }
    var codePreview by remember { mutableStateOf<CodePreview?>(null) }
    val sheetBitmap = remember(spriteEditor, spriteState?.pixelRevision) {
        if (spriteEditor != null && spritesheetError == null) spriteEditor.imageBitmap() else null
    }
    val findState = remember { EditorFindState() }
    val findVisible = findState.visible
    val replaceVisible = findState.replaceVisible
    val findQuery = findState.query
    val replaceQuery = findState.replacement
    val matchCase = findState.matchCase
    val searchFocusRequest = findState.focusRequest
    var editorFocusRequest by remember { mutableStateOf(0) }
    val searchFocusRequester = remember { FocusRequester() }
    val editorFocusRequester = remember { FocusRequester() }
    LaunchedEffect(source) {
        if (source != editorValue.text) {
            editorValue = TextFieldValue(source, selection = TextRange(0))
            completionCursor = null
        }
    }
    LaunchedEffect(findVisible, searchFocusRequest) {
        if (findVisible) {
            searchFocusRequester.requestFocus()
        }
    }
    LaunchedEffect(editorFocusRequest) {
        if (editorFocusRequest > 0) {
            editorFocusRequester.requestFocus()
        }
    }
    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()
    val editorScope = rememberCoroutineScope()
    val lineCount = editorValue.text.count { it == '\n' } + 1
    val cursor = editorValue.selection.end.coerceIn(0, editorValue.text.length)
    val cursorLine = editorValue.text.take(cursor).count { it == '\n' }
    val cursorColumn = cursor - editorValue.text.lastIndexOf('\n', cursor - 1)
    LaunchedEffect(cursorLine, cursorColumn) {
        onCaretPositionChange(cursorLine + 1, cursorColumn)
    }
    // Show parameter info only after the caret has rested inside a call for a
    // moment; every edit or move cancels the pending hint.
    LaunchedEffect(editorValue.text, cursor, editorValue.selection, findVisible) {
        parameterInfo = null
        if (!editorValue.selection.collapsed || findVisible) return@LaunchedEffect
        val info = analyzeParameterInfo(editorValue.text, cursor) ?: return@LaunchedEffect
        delay(PARAMETER_INFO_DELAY_MS)
        parameterInfo = info
    }
    // Show sprite/tilemap preview only after the caret rests over a complete,
    // valid call for the same delay; moving or editing hides it immediately.
    LaunchedEffect(
        editorValue.text,
        cursor,
        editorValue.selection,
        findVisible,
        spriteEditor,
        spriteState?.pixelRevision,
        spritesheetError,
        mapEditor,
        mapState?.revision,
        mapState?.width,
        mapState?.height,
        mapState?.tileWidth,
        mapState?.tileHeight,
        mapState?.screenWidth,
        mapState?.screenHeight,
        tileMapError,
    ) {
        codePreview = null
        if (!editorValue.selection.collapsed || findVisible) return@LaunchedEffect
        if (spriteEditor == null || spritesheetError != null) return@LaunchedEffect
        val usableMap = mapEditor != null && mapState != null && tileMapError == null
        val preview = analyzeCodePreview(
            source = editorValue.text,
            cursor = cursor,
            sheetWidth = spriteEditor.width,
            sheetHeight = spriteEditor.height,
            mapWidth = if (usableMap) mapState!!.width else 0,
            mapHeight = if (usableMap) mapState!!.height else 0,
            mapTileWidth = if (usableMap) mapState!!.tileWidth else 0,
            mapTileHeight = if (usableMap) mapState!!.tileHeight else 0,
            screenWidth = if (usableMap) mapState!!.screenWidth else 0,
            screenHeight = if (usableMap) mapState!!.screenHeight else 0,
            tileAt = { x, y -> mapEditor?.tileAt(x, y) ?: -1 },
            flipBitsAt = { x, y ->
                val map = mapEditor
                if (map == null) {
                    0
                } else {
                    (if (map.flipXAt(x, y)) TileMap.FLIP_X else 0) or
                        (if (map.flipYAt(x, y)) TileMap.FLIP_Y else 0)
                }
            },
        ) ?: return@LaunchedEffect
        delay(PARAMETER_INFO_DELAY_MS)
        codePreview = preview
    }
    val findMatches = if (findVisible && findQuery.text.isNotEmpty()) {
        findEditorMatches(editorValue.text, findQuery.text, matchCase)
    } else {
        emptyList()
    }
    val currentMatchIndex = activeEditorMatch(
        findMatches,
        editorValue.selection.min,
        editorValue.selection.max,
    )
    val completionContext = analyzeCompletionContext(editorValue.text, cursor)
    val prefix = completionContext.prefix
    val hasSpaceAfterCursor = hasCompletionSpaceAfterCursor(editorValue.text, cursor)
    val showCompletions = editable && editorValue.selection.collapsed &&
        completionCursor == cursor &&
        hasSpaceAfterCursor &&
        (prefix.isNotBlank() || completionContext.afterDot || completionContext.insideString)
    val completionAnalysis = if (showCompletions) {
        analyzeCompletions(editorValue.text, cursor, completionContext, paletteAliases)
    } else {
        CompletionAnalysis(emptyList(), null)
    }
    val completions = completionAnalysis.items
    val receiverInfo = completionAnalysis.receiver
    var selectedCompletionIndex by remember(
        completionContext.prefix,
        completionContext.receiverExpression,
    ) { mutableStateOf(0) }
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    var hoveredApiRange by remember { mutableStateOf<IntRange?>(null) }
    var apiHoverPointer by remember { mutableStateOf<Offset?>(null) }
    var ctrlHeld by remember { mutableStateOf(false) }
    var gutterWidth by remember { mutableStateOf(0) }
    var editorViewportHeight by remember { mutableStateOf(0) }
    val selectedCompletion = if (completions.isEmpty()) {
        0
    } else {
        selectedCompletionIndex.coerceIn(0, completions.lastIndex)
    }

    fun acceptCompletion(completion: KotlinCompletion) {
        val insertion = completionInsertion(
            source = editorValue.text,
            tokenStart = completionContext.tokenStart,
            cursor = cursor,
            completion = completion,
        )
        editorValue = TextFieldValue(
            insertion.text,
            selection = TextRange(insertion.cursor),
        )
        completionCursor = null
        onSourceChange(insertion.text)
    }

    fun insertIndent() {
        val selection = editorValue.selection
        val updated = editorValue.text.replaceRange(selection.min, selection.max, "    ")
        val cursorAfterIndent = selection.min + 4
        editorValue = TextFieldValue(updated, selection = TextRange(cursorAfterIndent))
        completionCursor = null
        onSourceChange(updated)
    }

    fun insertNewline() {
        val edit = insertEditorNewline(
            source = editorValue.text,
            selectionStart = editorValue.selection.min,
            selectionEnd = editorValue.selection.max,
        )
        editorValue = TextFieldValue(edit.text, selection = TextRange(edit.cursor))
        completionCursor = null
        onSourceChange(edit.text)
    }

    fun applyFindSelection(range: TextRange?) {
        if (range != null) editorValue = editorValue.copy(selection = range)
    }

    fun openFind() {
        completionCursor = null
        applyFindSelection(findState.open(editorValue.text, editorValue.selection))
    }

    fun closeFind() = findState.close()

    fun updateFindQuery(value: TextFieldValue) {
        applyFindSelection(findState.updateQuery(value, editorValue.text, editorValue.selection))
    }

    fun toggleMatchCase() {
        applyFindSelection(findState.toggleMatchCase(editorValue.text, editorValue.selection))
    }

    fun goToNextMatch() {
        applyFindSelection(findState.next(editorValue.text, editorValue.selection))
    }

    fun goToPreviousMatch() {
        applyFindSelection(findState.previous(editorValue.text, editorValue.selection))
    }

    fun replaceCurrentMatch() {
        val replaced = findState.replaceCurrent(editorValue.text, editorValue.selection, editable) ?: return
        editorValue = TextFieldValue(replaced.first, selection = replaced.second)
        completionCursor = null
        onSourceChange(replaced.first)
    }

    fun replaceAllMatches() {
        val replaced = findState.replaceAll(editorValue.text, editable) ?: return
        editorValue = TextFieldValue(replaced.first, selection = replaced.second)
        completionCursor = null
        onSourceChange(replaced.first)
    }

    Column(
        modifier
            .background(editorColors.Window)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) {
                    false
                } else if (event.isCtrlPressed && event.key == Key.F) {
                    openFind()
                    true
                } else if (event.key == Key.Escape && findVisible) {
                    closeFind()
                    true
                } else {
                    false
                }
            },
    ) {
        if (findVisible) {
            FindReplaceBar(
                findQuery = findQuery,
                onFindQueryChange = ::updateFindQuery,
                replaceQuery = replaceQuery,
                onReplaceQueryChange = { findState.replacement = it },
                replaceExpanded = replaceVisible,
                onToggleReplace = { findState.toggleReplace(editable) },
                allowReplace = editable,
                matchCase = matchCase,
                onToggleMatchCase = ::toggleMatchCase,
                matchPosition = currentMatchIndex,
                matchCount = findMatches.size,
                onPrevious = ::goToPreviousMatch,
                onNext = ::goToNextMatch,
                onReplace = ::replaceCurrentMatch,
                onReplaceAll = ::replaceAllMatches,
                onClose = ::closeFind,
                findFocusRequester = searchFocusRequester,
            )
        }
        Column(
            Modifier.weight(1f).fillMaxWidth()
                .studioSunkenBevel(editorColors.EditorBackground, editorColors)
                .onSizeChanged { editorViewportHeight = it.height }
                .verticalScroll(verticalScroll)
                .horizontalScroll(horizontalScroll),
        ) {
            Box(
                Modifier.heightIn(
                    min = with(LocalDensity.current) { editorViewportHeight.toDp() },
                ),
            ) {
                Box(
                    Modifier.matchParentSize().drawBehind {
                        val gutter = gutterWidth.toFloat()
                        if (gutter <= 0f) return@drawBehind
                        drawRect(
                            color = editorColors.Panel,
                            topLeft = Offset.Zero,
                            size = Size(gutter, size.height),
                        )
                        val t = 1.dp.toPx().coerceAtLeast(1f)
                        val groove = 2.dp.toPx()
                        drawRect(
                            color = editorColors.BevelShadow,
                            topLeft = Offset(gutter, 0f),
                            size = Size(t, size.height),
                        )
                        drawRect(
                            color = editorColors.BevelLight,
                            topLeft = Offset(gutter + groove - t, 0f),
                            size = Size(t, size.height),
                        )
                    },
                )
            Row(Modifier.padding(top = 7.dp, bottom = 10.dp)) {
                Column(
                    Modifier.onSizeChanged { gutterWidth = it.width }
                        .padding(start = 10.dp, end = 10.dp),
                    horizontalAlignment = Alignment.End,
                ) {
                    repeat(lineCount) { index ->
                        Text(
                            (index + 1).toString(),
                            color = if (index == cursorLine) editorColors.Accent else editorColors.TextMuted,
                            fontFamily = studioTheme.type.mono,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                        )
                    }
                }
                Spacer(Modifier.width(2.dp))
                BasicTextField(
                    value = editorValue,
                    onValueChange = {
                        if (!editable && it.text != editorValue.text) return@BasicTextField
                        val textChanged = it.text != editorValue.text
                        if (textChanged) {
                            completionCursor = it.selection.end
                        }
                        editorValue = it
                        if (editable && textChanged) onSourceChange(it.text)
                    },
                    modifier = Modifier.fillMaxWidth().fillMaxHeight()
                        .padding(start = 12.dp)
                        .focusRequester(editorFocusRequester)
                        .then(
                            if (hoveredApiRange != null && ctrlHeld) {
                                Modifier.pointerHoverIcon(
                                    PointerIcon(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)),
                                    overrideDescendants = true,
                                )
                            } else {
                                Modifier
                            },
                        )
                        .drawBehind {
                            val range = hoveredApiRange ?: return@drawBehind
                            val layout = textLayoutResult ?: return@drawBehind
                            if (!ctrlHeld || layout.layoutInput.text.text != editorValue.text) return@drawBehind
                            val linkColor = linkUnderlineColor
                            for (index in range) {
                                val bounds = layout.getBoundingBox(index)
                                drawLine(
                                    color = linkColor,
                                    start = Offset(bounds.left, bounds.bottom - 1f),
                                    end = Offset(bounds.right, bounds.bottom - 1f),
                                    strokeWidth = 1f,
                                )
                            }
                        }
                        .pointerInput(source, textLayoutResult, onApiSymbolClick) {
                            awaitPointerEventScope {
                                var ctrlClickPosition: Offset? = null
                                var primaryClickPosition: Offset? = null
                                var clickScrollPosition: Pair<Int, Int>? = null
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull() ?: continue
                                    when (event.type) {
                                        PointerEventType.Move, PointerEventType.Enter -> {
                                            apiHoverPointer = change.position
                                            ctrlHeld = event.keyboardModifiers.isCtrlPressed
                                            hoveredApiRange = if (ctrlHeld) {
                                                textLayoutResult
                                                    ?.getOffsetForPosition(change.position)
                                                    ?.let { ApiDocumentation.entryRangeAt(editorValue.text, it)?.second }
                                            } else {
                                                null
                                            }
                                        }
                                        PointerEventType.Exit -> {
                                            apiHoverPointer = null
                                            hoveredApiRange = null
                                            ctrlHeld = event.keyboardModifiers.isCtrlPressed
                                        }
                                        else -> Unit
                                    }
                                    when (event.type) {
                                        PointerEventType.Press -> {
                                            val primaryButton = event.buttons.isPrimaryPressed
                                            primaryClickPosition = if (primaryButton &&
                                                !event.keyboardModifiers.isCtrlPressed
                                            ) {
                                                change.position
                                            } else {
                                                null
                                            }
                                            clickScrollPosition = if (primaryClickPosition != null) {
                                                verticalScroll.value to horizontalScroll.value
                                            } else {
                                                null
                                            }
                                            ctrlClickPosition = if (primaryButton &&
                                                event.keyboardModifiers.isCtrlPressed
                                            ) {
                                                change.position
                                            } else {
                                                null
                                            }
                                            ctrlHeld = event.keyboardModifiers.isCtrlPressed
                                        }
                                        PointerEventType.Release -> {
                                            val position = ctrlClickPosition
                                            ctrlClickPosition = null
                                            if (position != null &&
                                                (change.position - position).getDistance() <= viewConfiguration.touchSlop
                                            ) {
                                                val offset = textLayoutResult
                                                    ?.getOffsetForPosition(position)
                                                if (offset != null) {
                                                    change.consume()
                                                    onApiSymbolClick(editorValue.text, offset)
                                                }
                                            }
                                            val clickPosition = primaryClickPosition
                                            val savedScroll = clickScrollPosition
                                            primaryClickPosition = null
                                            clickScrollPosition = null
                                            if (clickPosition != null &&
                                                (change.position - clickPosition).getDistance() <= viewConfiguration.touchSlop
                                            ) {
                                                if (savedScroll != null) {
                                                    editorScope.launch {
                                                        withFrameNanos { }
                                                        verticalScroll.scrollTo(savedScroll.first)
                                                        horizontalScroll.scrollTo(savedScroll.second)
                                                    }
                                                }
                                            }
                                        }
                                        PointerEventType.Exit -> {
                                            ctrlClickPosition = null
                                            primaryClickPosition = null
                                            clickScrollPosition = null
                                        }
                                    }
                                }
                            }
                        }
                        .onFocusChanged { focusState ->
                            if (!focusState.isFocused) {
                                parameterInfo = null
                                codePreview = null
                            }
                        }
                        .onPreviewKeyEvent { event ->
                            ctrlHeld = event.isCtrlPressed
                            if (ctrlHeld) {
                                val offset = apiHoverPointer?.let { textLayoutResult?.getOffsetForPosition(it) }
                                hoveredApiRange = offset
                                    ?.let { ApiDocumentation.entryRangeAt(editorValue.text, it)?.second }
                            } else {
                                hoveredApiRange = null
                            }
                            if (!editable || event.type != KeyEventType.KeyDown) {
                                false
                            } else {
                                when (event.key) {
                                    Key.DirectionDown -> {
                                        if (completions.isNotEmpty()) {
                                            selectedCompletionIndex =
                                                (selectedCompletion + 1).coerceAtMost(completions.lastIndex)
                                            true
                                        } else false
                                    }
                                    Key.DirectionUp -> {
                                        if (completions.isNotEmpty()) {
                                            selectedCompletionIndex = (selectedCompletion - 1).coerceAtLeast(0)
                                            true
                                        } else false
                                    }
                                    Key.Escape -> {
                                        if (completions.isNotEmpty()) {
                                            completionCursor = null
                                            true
                                        } else if (parameterInfo != null || codePreview != null) {
                                            parameterInfo = null
                                            codePreview = null
                                            true
                                        } else false
                                    }
                                    Key.Tab -> {
                                        if (completions.isNotEmpty()) {
                                            acceptCompletion(completions[selectedCompletion])
                                        } else {
                                            insertIndent()
                                        }
                                        true
                                    }
                                    Key.Enter -> {
                                        if (completions.isNotEmpty()) {
                                            acceptCompletion(completions[selectedCompletion])
                                        } else {
                                            insertNewline()
                                        }
                                        true
                                    }
                                    else -> false
                                }
                            }
                        },
                    textStyle = TextStyle(
                        color = editorColors.Text,
                        fontFamily = studioTheme.type.mono,
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                    ),
                    cursorBrush = SolidColor(editorColors.Accent),
                    readOnly = !editable,
                    visualTransformation = KotlinSyntaxHighlighting(
                        searchMatches = findMatches,
                        activeSearchMatch = findMatches.getOrNull(currentMatchIndex),
                        colors = editorColors,
                    ),
                    onTextLayout = { textLayoutResult = it },
                    decorationBox = { innerTextField ->
                        Box(Modifier.width(1000.dp)) {
                            innerTextField()
                        }
                    },
                )
            }
            val cursorRect = textLayoutResult
                ?.takeIf { it.layoutInput.text.text == editorValue.text }
                ?.getCursorRect(cursor)
            if (completions.isNotEmpty() && cursorRect != null) {
                CompletionPopup(
                    editorColors = editorColors,
                    completions = completions,
                    selectedCompletion = selectedCompletion,
                    completionContext = completionContext,
                    receiverInfo = receiverInfo,
                    selectedItem = completions[selectedCompletion],
                    gutterWidth = gutterWidth,
                    cursorRect = cursorRect,
                    onAccept = ::acceptCompletion,
                )
            }
            val density = LocalDensity.current
            val activeParameterInfo = parameterInfo
            val parameterInfoVisible = activeParameterInfo != null && completions.isEmpty() &&
                !findVisible && cursorRect != null
            if (activeParameterInfo != null && completions.isEmpty() &&
                !findVisible && cursorRect != null
            ) {
                ParameterInfoPopup(
                    info = activeParameterInfo,
                    cursorRect = cursorRect,
                    gutterWidth = gutterWidth,
                    onSizeChanged = { parameterInfoSize = it },
                )
            }
            val activeCodePreview = codePreview
            val previewEndRect = if (activeCodePreview != null &&
                completions.isEmpty() &&
                !findVisible
            ) {
                val endOffset = (activeCodePreview.closeParenIndex + 1).coerceIn(0, editorValue.text.length)
                textLayoutResult
                    ?.takeIf { it.layoutInput.text.text == editorValue.text }
                    ?.getCursorRect(endOffset)
            } else {
                null
            }
            if (activeCodePreview != null && previewEndRect != null && spriteEditor != null) {
                val gapPx = with(density) { 6.dp.roundToPx() }
                CodePreviewPopup(
                    preview = activeCodePreview,
                    endRect = previewEndRect,
                    gutterWidth = gutterWidth,
                    minTopOffsetPx = if (parameterInfoVisible && cursorRect != null) {
                        cursorRect.bottom.roundToInt() + parameterInfoSize.height + gapPx
                    } else {
                        0
                    },
                    spriteEditor = spriteEditor,
                    sheetBitmap = sheetBitmap,
                    sheetRevision = spriteState?.pixelRevision ?: 0,
                )
            }
        }
    }
}
}
