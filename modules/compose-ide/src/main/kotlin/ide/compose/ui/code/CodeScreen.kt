package ide.compose.ui.code

import ide.compose.application.model.*
import ide.compose.ui.code.intellisense.*
import ide.compose.ui.components.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.application.model.SpriteEditorState
import ide.compose.application.model.SpriteSheetEditorModel
import ide.compose.application.model.TileMapEditorModel
import ide.compose.application.model.TileMapEditorState
import ide.compose.application.model.IdeUiState
import ide.compose.domain.ProjectAsset
import ide.compose.domain.ProjectTreeNode

@Composable
fun CodeScreen(
    state: IdeUiState,
    onSourceChange: (String) -> Unit,
    onExternalEditorChange: (Boolean) -> Unit,
    onSourceFileSelect: (String) -> Unit,
    onSourceFileCreate: (String) -> Boolean,
    onSourceEntryRename: (String, String) -> Boolean,
    onSourceEntryDelete: (String) -> Boolean,
    onSourceFileClose: (String, Boolean) -> Unit,
    onApiSymbolClick: (String, Int) -> Unit,
    onAssetOpen: (ProjectAsset) -> Unit,
    paletteAliases: List<String> = emptyList(),
    spriteEditor: SpriteSheetEditorModel? = null,
    spriteState: SpriteEditorState? = null,
    mapEditor: TileMapEditorModel? = null,
    mapState: TileMapEditorState? = null,
    onCaretPositionChange: (Int, Int) -> Unit = { _, _ -> },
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
    var expandedPaths by remember(state.projectTree) {
        mutableStateOf(expandedAncestors(state.projectTree, state.activeSourceFile))
    }

    LaunchedEffect(state.activeSourceFile, state.projectTree) {
        val ancestors = expandedAncestors(state.projectTree, state.activeSourceFile)
        if (ancestors.isNotEmpty()) {
            expandedPaths = expandedPaths + ancestors
        }
    }

    val shellColors = studioTheme.colors
    Row(Modifier.fillMaxSize().background(shellColors.Window)) {
        ProjectPanel(
            state = state,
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
            onCreate = { showCreateDialog = true },
            onRename = { node ->
                renameTarget = node
                renameValue = node.name
            },
            onDelete = { node -> deleteTarget = node },
            onAssetOpen = onAssetOpen,
            modifier = Modifier.width(208.dp).fillMaxHeight(),
        )
        Box(Modifier.width(2.dp).fillMaxHeight().studioVerticalGroove(shellColors))
        Column(Modifier.weight(1f).fillMaxHeight()) {
            EditorInfoBar(state, onExternalEditorChange)
            when {
                state.externalEditorEnabled -> ExternalEditorPanel(state.projectPath)
                state.sourceLoaded -> EditorWorkspace(
                    state = state,
                    onSourceChange = onSourceChange,
                    onSourceFileSelect = onSourceFileSelect,
                    onSourceFileClose = onSourceFileClose,
                    onApiSymbolClick = onApiSymbolClick,
                    paletteAliases = paletteAliases,
                    spriteEditor = spriteEditor,
                    spriteState = spriteState,
                    mapEditor = mapEditor,
                    mapState = mapState,
                    onCaretPositionChange = onCaretPositionChange,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
                else -> Box(
                    Modifier.fillMaxSize().background(shellColors.Window).padding(6.dp),
                ) {
                    SelectionContainer {
                        Text(
                            state.output,
                            Modifier.fillMaxSize()
                                .studioSunkenBevel(shellColors.EditorBackground, shellColors)
                                .padding(10.dp),
                            color = shellColors.Text,
                            fontFamily = studioTheme.type.mono,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }
        }
    }

    fun createFile() {
        if (newFileName.isBlank()) return
        val fileName = if (newFileName.endsWith(".kt")) newFileName else "$newFileName.kt"
        if (onSourceFileCreate(fileName)) {
            showCreateDialog = false
            newFileName = ""
        }
    }

    if (showCreateDialog) {
        StudioDialog(
            title = "Create Kotlin file",
            onDismissRequest = {
                showCreateDialog = false
                newFileName = ""
            },
            actions = {
                StudioButton(
                    "Cancel",
                    onClick = {
                        showCreateDialog = false
                        newFileName = ""
                    },
                    variant = StudioButtonVariant.Ghost,
                )
                StudioButton(
                    "Create",
                    onClick = { createFile() },
                    enabled = newFileName.isNotBlank(),
                    variant = StudioButtonVariant.Primary,
                )
            },
        ) {
            Text(
                "The file is created directly in the game package.",
                color = studioTheme.colors.TextMuted,
                fontSize = 11.sp,
                lineHeight = 16.sp,
            )
            StudioTextField(
                value = newFileName,
                onValueChange = { newFileName = it },
                label = "Kotlin filename",
                placeholder = "Player.kt",
                onDone = { createFile() },
            )
        }
    }

    renameTarget?.let { node ->
        fun applyRename() {
            val newName = if (!node.isDirectory && !renameValue.endsWith(".kt")) {
                "$renameValue.kt"
            } else {
                renameValue
            }
            if (renameValue.isNotBlank() && onSourceEntryRename(node.path, newName)) {
                renameTarget = null
                renameValue = ""
            }
        }
        StudioDialog(
            title = if (node.isDirectory) "Rename folder" else "Rename Kotlin file",
            onDismissRequest = {
                renameTarget = null
                renameValue = ""
            },
            actions = {
                StudioButton(
                    "Cancel",
                    onClick = {
                        renameTarget = null
                        renameValue = ""
                    },
                    variant = StudioButtonVariant.Ghost,
                )
                StudioButton(
                    "Rename",
                    onClick = { applyRename() },
                    enabled = renameValue.isNotBlank() && renameValue != node.name,
                    variant = StudioButtonVariant.Primary,
                )
            },
        ) {
            StudioTextField(
                value = renameValue,
                onValueChange = { renameValue = it },
                label = "New name",
                onDone = { applyRename() },
            )
        }
    }

    deleteTarget?.let { node ->
        StudioDialog(
            title = if (node.isDirectory) "Delete folder?" else "Delete file?",
            onDismissRequest = { deleteTarget = null },
            actions = {
                StudioButton(
                    "Cancel",
                    onClick = { deleteTarget = null },
                    variant = StudioButtonVariant.Ghost,
                )
                StudioButton(
                    "Delete",
                    onClick = {
                        if (onSourceEntryDelete(node.path)) deleteTarget = null
                    },
                    variant = StudioButtonVariant.Danger,
                )
            },
        ) {
            Text(
                if (node.isDirectory) {
                    "Delete '${node.name}' and everything inside it? This cannot be undone."
                } else {
                    "Delete '${node.name}'? This cannot be undone."
                },
                color = studioTheme.colors.Text,
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
        }
    }

}
