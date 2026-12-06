package ide.compose.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import ide.compose.domain.IdeUiState
import ide.compose.domain.ProjectTreeNode

private val EditorBackground = StudioTheme.EditorBackground
private val EditorText = StudioTheme.Text

@Composable
fun CodeScreen(
    state: IdeUiState,
    onSourceChange: (String) -> Unit,
    onExternalEditorChange: (Boolean) -> Unit,
    onSourceFileSelect: (String) -> Unit,
    onSourceFileCreate: (String) -> Boolean,
    onSourceEntryRename: (String, String) -> Boolean,
    onSourceEntryDelete: (String) -> Boolean,
    paletteAliases: List<String> = emptyList(),
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var newFileName by remember { mutableStateOf("") }
    val gameSourceDirectory = state.sourceFiles
        .firstOrNull { it.endsWith("/FakeGame.kt") }
        ?.substringBeforeLast('/')
        .orEmpty()
    var renameTarget by remember { mutableStateOf<ProjectTreeNode?>(null) }
    var renameValue by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<ProjectTreeNode?>(null) }
    var expandedPaths by remember(state.sourceFiles) {
        mutableStateOf(
            state.sourceFiles.firstOrNull()?.let { path ->
                path.split('/').dropLast(1).runningFold("") { parent, segment ->
                    if (parent.isEmpty()) segment else "$parent/$segment"
                }.drop(1).toSet()
            }.orEmpty(),
        )
    }

    Column(
        Modifier.fillMaxSize()
            .background(EditorBackground, RoundedCornerShape(8.dp))
            .border(1.dp, StudioTheme.Border, RoundedCornerShape(8.dp))
            .padding(10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (state.sourceDirty) "${state.sourcePath}  •" else state.sourcePath,
                Modifier.weight(1f),
                color = StudioTheme.TextMuted,
                fontSize = 11.sp,
            )
            Row(
                Modifier.padding(start = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = state.externalEditorEnabled,
                    onCheckedChange = onExternalEditorChange,
                )
                Text(
                    "External editor",
                    Modifier.clickable { onExternalEditorChange(!state.externalEditorEnabled) },
                    color = StudioTheme.Text,
                    fontSize = 12.sp,
                )
            }
        }
        androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 8.dp))
        if (state.externalEditorEnabled) {
            val clipboardManager = LocalClipboardManager.current
            Box(
                Modifier.fillMaxSize()
                    .background(StudioTheme.Panel, RoundedCornerShape(6.dp))
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    SelectionContainer {
                        Text(
                            "External editor activated, import project from ${state.projectPath} or disable 'external editor' checkbox",
                            color = StudioTheme.Text,
                            fontSize = 14.sp,
                            lineHeight = 21.sp,
                        )
                    }
                    Button(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(state.projectPath))
                        },
                    ) {
                        Text("Copy path")
                    }
                }
            }
        } else if (state.sourceLoaded) {
            Row(Modifier.fillMaxSize()) {
                Column(
                    Modifier.width(190.dp).fillMaxHeight()
                        .background(StudioTheme.Panel, RoundedCornerShape(6.dp))
                        .padding(6.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "PROJECT",
                            Modifier.weight(1f),
                            color = StudioTheme.TextMuted,
                            fontSize = 10.sp,
                        )
                        Text(
                            "+",
                            Modifier.clickable { showCreateDialog = true }
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            color = StudioTheme.Accent,
                            fontSize = 18.sp,
                        )
                    }
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    ) {
                        state.projectTree.forEach { node ->
                            ProjectTreeItem(
                                node = node,
                                depth = 0,
                                expandedPaths = expandedPaths,
                                gameSourceDirectory = gameSourceDirectory,
                                onToggle = { path ->
                                    expandedPaths = if (path in expandedPaths) {
                                        expandedPaths - path
                                    } else {
                                        expandedPaths + path
                                    }
                                },
                                onSelect = onSourceFileSelect,
                                onRename = { node ->
                                    renameTarget = node
                                    renameValue = node.name
                                },
                                onDelete = { node -> deleteTarget = node },
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        state.openSourceFiles.forEach { document ->
                            val selected = document.path == state.activeSourceFile
                            Text(
                                document.path.substringAfterLast('/') +
                                    if (document.isDirty) " •" else "",
                                Modifier.background(
                                    if (selected) StudioTheme.Selection else StudioTheme.Panel,
                                    RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp),
                                ).clickable { onSourceFileSelect(document.path) }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                color = if (selected) StudioTheme.TextBright else StudioTheme.Text,
                                fontSize = 11.sp,
                                maxLines = 1,
                            )
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    key(state.activeSourceFile) {
                        SourceEditor(
                            state.source,
                            onSourceChange,
                            Modifier.weight(1f).fillMaxWidth(),
                            paletteAliases,
                        )
                    }
                }
            }
        } else {
            SelectionContainer {
                Text(state.output, color = EditorText, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = {
                showCreateDialog = false
                newFileName = ""
            },
            title = { Text("Create Kotlin file") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Created directly in the game package.", fontSize = 12.sp)
                    OutlinedTextField(
                        value = newFileName,
                        onValueChange = { newFileName = it },
                        label = { Text("Kotlin filename") },
                        placeholder = { Text("Player.kt") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val fileName = if (newFileName.endsWith(".kt")) newFileName else "$newFileName.kt"
                        if (onSourceFileCreate(fileName)) {
                            showCreateDialog = false
                            newFileName = ""
                        }
                    },
                    enabled = newFileName.isNotBlank(),
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showCreateDialog = false
                        newFileName = ""
                    },
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    renameTarget?.let { node ->
        AlertDialog(
            onDismissRequest = {
                renameTarget = null
                renameValue = ""
            },
            title = { Text(if (node.isDirectory) "Rename folder" else "Rename Kotlin file") },
            text = {
                OutlinedTextField(
                    value = renameValue,
                    onValueChange = { renameValue = it },
                    label = { Text("New name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val newName = if (!node.isDirectory && !renameValue.endsWith(".kt")) {
                            "$renameValue.kt"
                        } else {
                            renameValue
                        }
                        if (onSourceEntryRename(node.path, newName)) {
                            renameTarget = null
                            renameValue = ""
                        }
                    },
                    enabled = renameValue.isNotBlank() && renameValue != node.name,
                ) {
                    Text("Rename")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        renameTarget = null
                        renameValue = ""
                    },
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    deleteTarget?.let { node ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(if (node.isDirectory) "Delete folder?" else "Delete file?") },
            text = {
                Text(
                    if (node.isDirectory) {
                        "Delete '${node.name}' and everything inside it? This cannot be undone."
                    } else {
                        "Delete '${node.name}'? This cannot be undone."
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (onSourceEntryDelete(node.path)) deleteTarget = null
                    },
                ) {
                    Text("Delete", color = StudioTheme.Error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun ProjectTreeItem(
    node: ProjectTreeNode,
    depth: Int,
    expandedPaths: Set<String>,
    gameSourceDirectory: String,
    onToggle: (String) -> Unit,
    onSelect: (String) -> Unit,
    onRename: (ProjectTreeNode) -> Unit,
    onDelete: (ProjectTreeNode) -> Unit,
) {
    var contextMenuExpanded by remember(node.path) { mutableStateOf(false) }
    val expanded = node.path in expandedPaths
    val isKotlinSource = !node.isDirectory && node.path.endsWith(".kt")
    val isEditableGameEntry = node.path.startsWith("$gameSourceDirectory/") &&
        node.path != "$gameSourceDirectory/FakeGame.kt"
    val isProtectedGameDirectory = node.isDirectory && node.path == gameSourceDirectory
    val color = when {
        isKotlinSource -> StudioTheme.Text
        node.isDirectory -> StudioTheme.TextBright
        else -> StudioTheme.TextMuted
    }
    Box(
        Modifier.fillMaxWidth().pointerInput(node.path, isEditableGameEntry) {
            if (isEditableGameEntry) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                            contextMenuExpanded = true
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
            }
        },
    ) {
        Text(
            text = (if (node.isDirectory) {
                if (expanded) "▾ " else "▸ "
            } else {
                "  "
            }) + node.name,
            Modifier.fillMaxWidth()
                .clickable {
                    when {
                        node.isDirectory -> onToggle(node.path)
                        isKotlinSource -> onSelect(node.path)
                    }
                }
                .padding(start = (depth * 12 + 4).dp, top = 4.dp, bottom = 4.dp, end = 2.dp),
            color = color,
            fontSize = 11.sp,
            maxLines = 1,
        )
        DropdownMenu(
            expanded = contextMenuExpanded,
            onDismissRequest = { contextMenuExpanded = false },
        ) {
            if (!isProtectedGameDirectory) {
                DropdownMenuItem(
                    text = { Text(if (node.isDirectory) "Rename folder" else "Rename") },
                    onClick = {
                        contextMenuExpanded = false
                        onRename(node)
                    },
                )
            }
            DropdownMenuItem(
                text = { Text("Delete", color = StudioTheme.Error) },
                enabled = !isProtectedGameDirectory,
                onClick = {
                    contextMenuExpanded = false
                    onDelete(node)
                },
            )
        }
    }
    if (node.isDirectory && expanded) {
        node.children.forEach { child ->
            ProjectTreeItem(
                node = child,
                depth = depth + 1,
                expandedPaths = expandedPaths,
                gameSourceDirectory = gameSourceDirectory,
                onToggle = onToggle,
                onSelect = onSelect,
                onRename = onRename,
                onDelete = onDelete,
            )
        }
    }
}

@Composable
private fun SourceEditor(
    source: String,
    onSourceChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    paletteAliases: List<String> = emptyList(),
) {
    var editorValue by remember {
        mutableStateOf(TextFieldValue(source, selection = TextRange(source.length)))
    }
    var completionCursor by remember { mutableStateOf<Int?>(null) }
    var findVisible by remember { mutableStateOf(false) }
    var replaceVisible by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf(TextFieldValue("")) }
    var replaceQuery by remember { mutableStateOf(TextFieldValue("")) }
    var matchCase by remember { mutableStateOf(false) }
    var searchFocusRequest by remember { mutableStateOf(0) }
    var editorFocusRequest by remember { mutableStateOf(0) }
    val searchFocusRequester = remember { FocusRequester() }
    val editorFocusRequester = remember { FocusRequester() }
    LaunchedEffect(source) {
        if (source != editorValue.text) {
            editorValue = TextFieldValue(source, selection = TextRange(source.length))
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
    val lineCount = editorValue.text.count { it == '\n' } + 1
    val cursor = editorValue.selection.start.coerceIn(0, editorValue.text.length)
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
    val showCompletions = editorValue.selection.collapsed &&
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
    val selectedCompletion = if (completions.isEmpty()) {
        0
    } else {
        selectedCompletionIndex.coerceIn(0, completions.lastIndex)
    }

    fun acceptCompletion(completion: KotlinCompletion) {
        val tokenStart = completionContext.tokenStart
        val updated = editorValue.text.replaceRange(tokenStart, cursor, completion.label)
        editorValue = TextFieldValue(
            updated,
            selection = TextRange(tokenStart + completion.label.length),
        )
        completionCursor = null
        onSourceChange(updated)
    }

    fun insertIndent() {
        val selection = editorValue.selection
        val updated = editorValue.text.replaceRange(selection.min, selection.max, "    ")
        val cursorAfterIndent = selection.min + 4
        editorValue = TextFieldValue(updated, selection = TextRange(cursorAfterIndent))
        completionCursor = null
        onSourceChange(updated)
    }

    fun selectMatch(matches: List<EditorMatch>, index: Int) {
        if (matches.isEmpty()) return
        val match = matches[index.coerceIn(0, matches.lastIndex)]
        editorValue = editorValue.copy(selection = TextRange(match.start, match.end))
    }

    fun openFind() {
        completionCursor = null
        if (!findVisible) {
            val selection = editorValue.selection
            val selectedText = editorValue.text.substring(selection.min, selection.max)
            findQuery = if (selectedText.isNotEmpty() && !selectedText.contains('\n')) {
                TextFieldValue(selectedText, selection = TextRange(0, selectedText.length))
            } else {
                findQuery.copy(selection = TextRange(0, findQuery.text.length))
            }
            findVisible = true
        } else {
            findQuery = findQuery.copy(selection = TextRange(0, findQuery.text.length))
        }
        if (findQuery.text.isNotEmpty()) {
            val matches = findEditorMatches(editorValue.text, findQuery.text, matchCase)
            val index = activeEditorMatch(
                matches,
                editorValue.selection.min,
                editorValue.selection.max,
            )
            if (index >= 0) selectMatch(matches, index)
        }
        searchFocusRequest++
    }

    fun closeFind() {
        findVisible = false
        replaceVisible = false
        editorFocusRequest++
    }

    fun updateFindQuery(value: TextFieldValue) {
        findQuery = value
        if (value.text.isEmpty()) return
        val matches = findEditorMatches(editorValue.text, value.text, matchCase)
        if (matches.isEmpty()) return
        val index = activeEditorMatch(
            matches,
            editorValue.selection.min,
            editorValue.selection.max,
        ).let { if (it >= 0) it else 0 }
        selectMatch(matches, index)
    }

    fun toggleMatchCase() {
        val nextMatchCase = !matchCase
        matchCase = nextMatchCase
        if (findQuery.text.isEmpty()) return
        val matches = findEditorMatches(editorValue.text, findQuery.text, nextMatchCase)
        if (matches.isEmpty()) return
        val index = activeEditorMatch(
            matches,
            editorValue.selection.min,
            editorValue.selection.max,
        ).let { if (it >= 0) it else 0 }
        selectMatch(matches, index)
    }

    fun goToNextMatch() {
        if (findMatches.isEmpty()) return
        val index = if (currentMatchIndex in 0 until findMatches.lastIndex) {
            currentMatchIndex + 1
        } else {
            0
        }
        selectMatch(findMatches, index)
    }

    fun goToPreviousMatch() {
        if (findMatches.isEmpty()) return
        val index = if (currentMatchIndex in 1..findMatches.lastIndex) {
            currentMatchIndex - 1
        } else {
            findMatches.lastIndex
        }
        selectMatch(findMatches, index)
    }

    fun replaceCurrentMatch() {
        if (findMatches.isEmpty()) return
        val match = findMatches[currentMatchIndex.coerceAtLeast(0)]
        val replacement = replaceQuery.text
        val updated = editorValue.text.replaceRange(match.start, match.end, replacement)
        val caret = match.start + replacement.length
        val matchesAfter = findEditorMatches(updated, findQuery.text, matchCase)
        val nextIndex = matchesAfter.indexOfFirst { it.start >= caret }
            .let { if (it >= 0) it else 0 }
        editorValue = if (matchesAfter.isEmpty()) {
            TextFieldValue(updated, selection = TextRange(caret.coerceIn(0, updated.length)))
        } else {
            val next = matchesAfter[nextIndex]
            TextFieldValue(updated, selection = TextRange(next.start, next.end))
        }
        completionCursor = null
        onSourceChange(updated)
    }

    fun replaceAllMatches() {
        if (findMatches.isEmpty()) return
        val updated = replaceAllEditorMatches(editorValue.text, findMatches, replaceQuery.text)
        val caret = findMatches.first().start + replaceQuery.text.length
        editorValue = TextFieldValue(updated, selection = TextRange(caret.coerceIn(0, updated.length)))
        completionCursor = null
        onSourceChange(updated)
    }

    Column(
        modifier
            .background(EditorBackground)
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
                onReplaceQueryChange = { replaceQuery = it },
                replaceExpanded = replaceVisible,
                onToggleReplace = { replaceVisible = !replaceVisible },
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
                .verticalScroll(verticalScroll)
                .horizontalScroll(horizontalScroll),
        ) {
            Box {
            Row {
                Column(Modifier.padding(end = 14.dp), horizontalAlignment = Alignment.End) {
                    repeat(lineCount) { index ->
                        Text(
                            (index + 1).toString(),
                            color = StudioTheme.TextMuted,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                        )
                    }
                }
                BasicTextField(
                    value = editorValue,
                    onValueChange = {
                        if (it.text != editorValue.text) {
                            completionCursor = it.selection.start
                        }
                        editorValue = it
                        onSourceChange(it.text)
                    },
                    modifier = Modifier.fillMaxWidth().fillMaxHeight()
                        .focusRequester(editorFocusRequester)
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) {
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
                                            true
                                        } else false
                                    }
                                    else -> false
                                }
                            }
                        },
                    textStyle = TextStyle(
                        color = EditorText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                    ),
                    cursorBrush = SolidColor(StudioTheme.Accent),
                    visualTransformation = KotlinSyntaxHighlighting(
                        searchMatches = findMatches,
                        activeSearchMatch = findMatches.getOrNull(currentMatchIndex),
                    ),
                    onTextLayout = { textLayoutResult = it },
                    decorationBox = { innerTextField ->
                        Box(Modifier.width(1000.dp)) {
                            innerTextField()
                        }
                    },
                )
            }
            val cursorRect = textLayoutResult?.getCursorRect(cursor)
            if (completions.isNotEmpty() && cursorRect != null) {
                val selectedItem = completions[selectedCompletion]
                val completionListState = rememberLazyListState()
                val headerCount = if (completionContext.afterDot && receiverInfo != null) 1 else 0
                LaunchedEffect(
                    selectedCompletion,
                    completions.size,
                    completionContext.afterDot,
                    receiverInfo?.typeName,
                ) {
                    val itemIndex = selectedCompletion + headerCount
                    val layout = completionListState.layoutInfo
                    val item = layout.visibleItemsInfo.firstOrNull { it.index == itemIndex }
                    val fullyVisible = item != null &&
                        item.offset >= layout.viewportStartOffset &&
                        item.offset + item.size <= layout.viewportEndOffset
                    if (!fullyVisible) {
                        completionListState.animateScrollToItem(itemIndex)
                    }
                }
                LazyColumn(
                    state = completionListState,
                    modifier = Modifier.offset {
                        IntOffset(
                            x = (48.dp.roundToPx() + cursorRect.left.roundToInt()),
                            y = cursorRect.bottom.roundToInt(),
                        )
                    }
                        .width(300.dp)
                        .heightIn(max = 220.dp)
                        .background(StudioTheme.PanelRaised, RoundedCornerShape(6.dp))
                        .border(1.dp, StudioTheme.Border, RoundedCornerShape(6.dp)),
                    contentPadding = PaddingValues(3.dp),
                ) {
                    if (completionContext.afterDot && receiverInfo != null) {
                        item(key = "receiver") {
                            Column(
                                Modifier.fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 3.dp),
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                            ) {
                                Text(
                                    "Members of ${receiverInfo.typeName}",
                                    color = StudioTheme.TextBright,
                                    fontSize = 10.sp,
                                )
                                Text(
                                    "Type inferred from ${receiverInfo.reason}.",
                                    color = StudioTheme.TextMuted,
                                    fontSize = 9.sp,
                                    lineHeight = 12.sp,
                                )
                                if (receiverInfo.alternatives.isNotEmpty()) {
                                    Text(
                                        "Other guesses: " +
                                            receiverInfo.alternatives.joinToString("; "),
                                        color = StudioTheme.TextMuted,
                                        fontSize = 8.sp,
                                        lineHeight = 11.sp,
                                    )
                                }
                            }
                        }
                    }
                    itemsIndexed(
                        items = completions,
                        key = { _, completion -> "completion:${completion.label}" },
                    ) { index, completion ->
                        Row(
                            Modifier.fillMaxWidth()
                                .background(
                                    if (index == selectedCompletion) StudioTheme.Selection
                                    else Color.Transparent,
                                    RoundedCornerShape(3.dp),
                                )
                                .clickable { acceptCompletion(completion) }
                                .padding(horizontal = 5.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            CompletionOriginIcon(completion.origin)
                            Text(
                                completion.label,
                                modifier = Modifier.weight(1f, fill = false),
                                color = StudioTheme.TextBright,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val detail = completion.compactDetail()
                            if (detail.isNotBlank()) {
                                Text(
                                    detail,
                                    modifier = Modifier.weight(1f),
                                    color = StudioTheme.TextMuted,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.End,
                                )
                            }
                        }
                    }
                    if (selectedItem.description.isNotBlank() || selectedItem.example.isNotBlank()) {
                        item(key = "documentation") {
                            Column(
                                Modifier.fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                if (selectedItem.description.isNotBlank()) {
                                    Text(
                                        selectedItem.description,
                                        color = StudioTheme.Text,
                                        fontSize = 10.sp,
                                        lineHeight = 14.sp,
                                    )
                                }
                                if (selectedItem.example.isNotBlank()) {
                                    Text(
                                        selectedItem.example,
                                        color = StudioTheme.Accent,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 9.sp,
                                        lineHeight = 13.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
}

@Composable
private fun FindReplaceBar(
    findQuery: TextFieldValue,
    onFindQueryChange: (TextFieldValue) -> Unit,
    replaceQuery: TextFieldValue,
    onReplaceQueryChange: (TextFieldValue) -> Unit,
    replaceExpanded: Boolean,
    onToggleReplace: () -> Unit,
    matchCase: Boolean,
    onToggleMatchCase: () -> Unit,
    matchPosition: Int,
    matchCount: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onReplace: () -> Unit,
    onReplaceAll: () -> Unit,
    onClose: () -> Unit,
    findFocusRequester: FocusRequester,
) {
    Column(
        Modifier.fillMaxWidth()
            .background(StudioTheme.Panel)
            .border(1.dp, StudioTheme.Border, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FindBarIcon(
                label = if (replaceExpanded) "▾" else "▸",
                onClick = onToggleReplace,
                active = replaceExpanded,
            )
            FindBarTextField(
                value = findQuery,
                onValueChange = onFindQueryChange,
                placeholder = "Find",
                modifier = Modifier.weight(1f),
                focusRequester = findFocusRequester,
                onPreviewKey = { event ->
                    if (event.type != KeyEventType.KeyDown) {
                        false
                    } else {
                        when (event.key) {
                            Key.Enter -> {
                                if (event.isShiftPressed) onPrevious() else onNext()
                                true
                            }
                            Key.Escape -> {
                                onClose()
                                true
                            }
                            else -> false
                        }
                    }
                },
            )
            val status = when {
                findQuery.text.isEmpty() -> ""
                matchCount == 0 -> "No results"
                matchPosition >= 0 -> "${matchPosition + 1}/$matchCount"
                else -> "0/$matchCount"
            }
            if (status.isNotEmpty()) {
                Text(
                    status,
                    color = if (matchCount == 0) StudioTheme.Error else StudioTheme.TextMuted,
                    fontSize = 10.sp,
                    maxLines = 1,
                )
            }
            FindBarIcon("↑", onPrevious, enabled = matchCount > 0)
            FindBarIcon("↓", onNext, enabled = matchCount > 0)
            FindBarIcon("Cc", onToggleMatchCase, active = matchCase)
            FindBarIcon("X", onClose)
        }
        if (replaceExpanded) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Spacer(Modifier.width(28.dp))
                FindBarTextField(
                    value = replaceQuery,
                    onValueChange = onReplaceQueryChange,
                    placeholder = "Replace with",
                    modifier = Modifier.weight(1f),
                    onPreviewKey = { event ->
                        if (event.type == KeyEventType.KeyDown && event.key == Key.Enter) {
                            onReplace()
                            true
                        } else {
                            false
                        }
                    },
                )
                FindBarTextAction(
                    label = "Replace",
                    onClick = onReplace,
                    enabled = matchCount > 0,
                )
                FindBarTextAction(
                    label = "Replace All",
                    onClick = onReplaceAll,
                    enabled = matchCount > 0,
                    accent = true,
                )
            }
        }
    }
}

@Composable
private fun FindBarTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    onPreviewKey: ((KeyEvent) -> Boolean)? = null,
) {
    val focusModifier = if (focusRequester != null) {
        Modifier.focusRequester(focusRequester)
    } else {
        Modifier
    }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.then(focusModifier).onPreviewKeyEvent { event ->
            onPreviewKey?.invoke(event) ?: false
        },
        singleLine = true,
        textStyle = TextStyle(
            color = StudioTheme.Text,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
        ),
        cursorBrush = SolidColor(StudioTheme.Accent),
        decorationBox = { innerTextField ->
            Box(
                Modifier.fillMaxWidth()
                    .height(28.dp)
                    .background(StudioTheme.InputBackground, RoundedCornerShape(4.dp))
                    .border(1.dp, StudioTheme.Border, RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.text.isEmpty()) {
                    Text(
                        placeholder,
                        color = StudioTheme.TextMuted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                    )
                }
                innerTextField()
            }
        },
    )
}

@Composable
private fun FindBarIcon(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    active: Boolean = false,
) {
    Box(
        Modifier.height(28.dp)
            .width(if (label.length > 1) 32.dp else 28.dp)
            .background(
                if (active) StudioTheme.Selection else Color.Transparent,
                RoundedCornerShape(4.dp),
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = when {
                !enabled -> StudioTheme.TextMuted.copy(alpha = 0.45f)
                active -> StudioTheme.TextBright
                else -> StudioTheme.Text
            },
            fontFamily = FontFamily.Monospace,
            fontSize = if (label == "Cc") 10.sp else 13.sp,
        )
    }
}

@Composable
private fun FindBarTextAction(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean,
    accent: Boolean = false,
) {
    Box(
        Modifier.height(28.dp)
            .background(
                if (accent) StudioTheme.Accent else StudioTheme.PanelRaised,
                RoundedCornerShape(4.dp),
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = when {
                !enabled -> StudioTheme.TextMuted.copy(alpha = 0.45f)
                accent -> EditorBackground
                else -> StudioTheme.Text
            },
            fontSize = 11.sp,
        )
    }
}

private fun KotlinCompletion.compactDetail(): String {
    if (signature.isBlank() || signature == label) return ""
    return when (kind) {
        CompletionKind.FUNCTION -> {
            val parameters = signature.substringAfter('(', "")
                .substringBeforeLast(')', "")
            if (parameters.isBlank()) "()" else "($parameters)"
        }
        CompletionKind.PROPERTY, CompletionKind.VARIABLE,
        CompletionKind.PARAMETER, CompletionKind.CONSTANT ->
            signature.substringAfterLast(": ", "").ifBlank { signature }
        CompletionKind.TYPE -> signature
        else -> ""
    }
}

@Composable
private fun CompletionOriginIcon(origin: CompletionOrigin) {
    Canvas(Modifier.size(12.dp)) {
        val stroke = 1.dp.toPx()
        when (origin) {
            CompletionOrigin.API -> {
                drawCircle(
                    color = StudioTheme.Accent,
                    radius = size.minDimension / 2f - stroke / 2f,
                    style = Stroke(width = stroke),
                )
                drawCircle(
                    color = StudioTheme.Accent,
                    radius = size.minDimension / 6f,
                )
            }
            CompletionOrigin.FILE -> {
                val left = size.width * 0.22f
                val top = size.height * 0.08f
                val right = size.width * 0.78f
                val bottom = size.height * 0.92f
                drawRoundRect(
                    color = StudioTheme.CodeNumber,
                    topLeft = Offset(left, top),
                    size = Size(right - left, bottom - top),
                    cornerRadius = CornerRadius(1.5.dp.toPx()),
                    style = Stroke(width = stroke),
                )
                val lineStart = left + 2.dp.toPx()
                val lineEnd = right - 2.dp.toPx()
                val firstLine = top + 4.dp.toPx()
                val secondLine = top + 7.dp.toPx()
                drawLine(
                    color = StudioTheme.CodeNumber,
                    start = Offset(lineStart, firstLine),
                    end = Offset(lineEnd, firstLine),
                    strokeWidth = stroke,
                )
                drawLine(
                    color = StudioTheme.CodeNumber,
                    start = Offset(lineStart, secondLine),
                    end = Offset(lineEnd, secondLine),
                    strokeWidth = stroke,
                )
            }
        }
    }
}