package ide.compose.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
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
) {
    var editorValue by remember {
        mutableStateOf(TextFieldValue(source, selection = TextRange(source.length)))
    }
    var completionCursor by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(source) {
        if (source != editorValue.text) {
            editorValue = TextFieldValue(source, selection = TextRange(source.length))
            completionCursor = null
        }
    }
    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()
    val lineCount = editorValue.text.count { it == '\n' } + 1
    val cursor = editorValue.selection.start.coerceIn(0, editorValue.text.length)
    val prefix = editorValue.text.substring(0, cursor)
        .substringAfterLast('\n')
        .takeWhileFromEnd { it.isLetterOrDigit() || it == '_' }
    val hasSpaceAfterCursor = hasCompletionSpaceAfterCursor(editorValue.text, cursor)
    val completions = if (
        editorValue.selection.collapsed &&
        completionCursor == cursor &&
        hasSpaceAfterCursor
    ) {
        kotlinCompletions(prefix, editorValue.text, cursor)
    } else {
        emptyList()
    }
    var selectedCompletionIndex by remember(prefix) { mutableStateOf(0) }
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    val selectedCompletion = if (completions.isEmpty()) {
        0
    } else {
        selectedCompletionIndex.coerceIn(0, completions.lastIndex)
    }

    fun acceptCompletion(completion: String) {
        val beforeCursor = editorValue.text.substring(0, cursor)
        val tokenStart = beforeCursor.length - prefix.length
        val updated = editorValue.text.replaceRange(tokenStart, cursor, completion)
        editorValue = TextFieldValue(
            updated,
            selection = TextRange(tokenStart + completion.length),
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

    Column(
        modifier
            .background(EditorBackground)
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
                    visualTransformation = KotlinSyntaxHighlighting(),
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
                Column(
                    Modifier.offset {
                        IntOffset(
                            x = (48.dp.roundToPx() + cursorRect.left.roundToInt()),
                            y = cursorRect.bottom.roundToInt(),
                        )
                    }
                        .width(220.dp)
                        .background(StudioTheme.PanelRaised, RoundedCornerShape(6.dp))
                        .border(1.dp, StudioTheme.Border, RoundedCornerShape(6.dp))
                        .padding(4.dp),
                ) {
                    completions.forEachIndexed { index, completion ->
                        Text(
                            completion,
                            Modifier.fillMaxWidth()
                                .background(
                                    if (index == selectedCompletion) StudioTheme.Selection
                                    else Color.Transparent,
                                    RoundedCornerShape(4.dp),
                                )
                                .clickable { acceptCompletion(completion) }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            color = StudioTheme.TextBright,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }
    }
}

private inline fun String.takeWhileFromEnd(predicate: (Char) -> Boolean): String {
    var index = length
    while (index > 0 && predicate(this[index - 1])) index--
    return substring(index)
}
