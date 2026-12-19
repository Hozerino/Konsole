package ide.compose.ui.code

import ide.compose.ui.components.*
import ide.compose.ui.spritesheet.imageBitmap
import konsole.TileMap

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.application.model.SpriteEditorState
import ide.compose.application.model.SpriteSheetEditorModel
import ide.compose.application.model.TileMapEditorModel
import ide.compose.application.model.TileMapEditorState
import ide.compose.application.model.IdeUiState
import ide.compose.domain.ApiDocumentation
import ide.compose.domain.ProjectAsset
import ide.compose.domain.ProjectAssetKind
import ide.compose.domain.ProjectTreeNode
import ide.compose.domain.SourceDocument
import kotlin.math.max
import kotlin.math.roundToInt
import java.awt.Cursor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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

@Composable
private fun ProjectPanel(
    state: IdeUiState,
    expandedPaths: Set<String>,
    gameSourceDirectory: String,
    onToggle: (String) -> Unit,
    onSelect: (String) -> Unit,
    onCreate: () -> Unit,
    onRename: (ProjectTreeNode) -> Unit,
    onDelete: (ProjectTreeNode) -> Unit,
    onAssetOpen: (ProjectAsset) -> Unit,
    modifier: Modifier,
) {
    val colors = studioTheme.colors
    Column(modifier.background(colors.Panel)) {
        Row(
            Modifier.fillMaxWidth()
                .height(StudioMetric.SectionHeader)
                .background(colors.Window)
                .studioHorizontalGroove(colors)
                .padding(start = 9.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "PROJECT",
                Modifier.weight(1f),
                color = colors.Text,
                fontSize = 10.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                letterSpacing = 0.8.sp,
            )
            StudioIconButton(
                onClick = onCreate,
                size = 20.dp,
                contentColor = colors.Text,
            ) { color ->
                StudioGlyph(StudioGlyphKind.Plus, color, Modifier.size(10.dp))
            }
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 8.dp),
        ) {
            ProjectSectionLabel("Game code", Modifier.padding(start = 10.dp, end = 8.dp, top = 9.dp, bottom = 4.dp))
            if (state.projectTree.isEmpty()) {
                ProjectEmptyRow("No game code yet")
            } else {
                state.projectTree.forEach { node ->
                    ProjectTreeItem(
                        node = node,
                        depth = 0,
                        selectedPath = state.activeSourceFile,
                        expandedPaths = expandedPaths,
                        gameSourceDirectory = gameSourceDirectory,
                        onToggle = onToggle,
                        onSelect = onSelect,
                        onRename = onRename,
                        onDelete = onDelete,
                    )
                }
            }

            ProjectSectionLabel(
                "Assets",
                Modifier.padding(start = 10.dp, end = 8.dp, top = 14.dp, bottom = 4.dp),
            )
            if (state.projectAssets.isEmpty()) {
                ProjectEmptyRow("No asset files")
            } else {
                state.projectAssets.forEach { asset ->
                    ProjectAssetItem(asset = asset, onOpen = { onAssetOpen(asset) })
                }
            }
        }
    }
}

@Composable
private fun ProjectSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier,
        color = studioTheme.colors.TextMuted,
        fontSize = 10.sp,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        letterSpacing = 0.8.sp,
    )
}

@Composable
private fun ProjectEmptyRow(text: String) {
    Text(
        text,
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
        color = studioTheme.colors.TextMuted,
        fontSize = 10.sp,
    )
}

private fun expandedAncestors(nodes: List<ProjectTreeNode>, targetPath: String): Set<String> {
    if (targetPath.isBlank()) return emptySet()
    val ancestors = linkedSetOf<String>()
    fun visit(node: ProjectTreeNode, trail: List<String>): Boolean {
        if (!node.isDirectory) return node.path == targetPath
        val nextTrail = trail + node.path
        if (node.children.any { visit(it, nextTrail) }) {
            ancestors.addAll(nextTrail)
            return true
        }
        return false
    }
    nodes.forEach { visit(it, emptyList()) }
    return ancestors
}

@Composable
private fun ProjectAssetItem(asset: ProjectAsset, onOpen: () -> Unit) {
    val colors = studioTheme.colors
    val interaction = remember(asset.path) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction)
    val down = press > 0.001f
    val hoverFace = androidx.compose.ui.graphics.lerp(colors.Panel, colors.BevelLight, 0.22f)
    val background = when {
        down -> colors.Pressed
        hovered -> hoverFace
        else -> Color.Transparent
    }
    Row(
        Modifier.fillMaxWidth()
            .height(StudioMetric.Row)
            .background(background)
            .studioPressedInset(press, colors.BevelDark, colors.BevelLight)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onOpen,
            )
            .padding(start = 10.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(4.dp).background(
                when (asset.kind) {
                    ProjectAssetKind.SPRITESHEET -> colors.Accent
                    ProjectAssetKind.TILEMAP -> colors.Info
                    ProjectAssetKind.TILEFLAGS -> colors.Success
                    ProjectAssetKind.PALETTE -> colors.TextMuted
                    ProjectAssetKind.PROPERTIES -> colors.TextFaint
                },
            ),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            asset.name,
            color = colors.Text,
            fontFamily = studioTheme.type.mono,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun EditorInfoBar(
    state: IdeUiState,
    onExternalEditorChange: (Boolean) -> Unit,
) {
    val colors = studioTheme.colors
    Row(
        Modifier.fillMaxWidth()
            .height(StudioMetric.SectionHeader)
            .background(colors.Panel)
            .studioHorizontalGroove(colors)
            .padding(start = 9.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.sourceDirty) {
            Box(Modifier.size(6.dp).background(colors.Warning))
            Spacer(Modifier.width(7.dp))
        }
        Text(
            state.sourcePath.ifBlank { "No file selected" },
            Modifier.weight(1f),
            color = colors.Text,
            fontFamily = studioTheme.type.mono,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (state.activeSourceDocument?.isEditable == false) {
            Spacer(Modifier.width(10.dp))
            Text(
                "READ ONLY",
                color = colors.Error,
                fontFamily = studioTheme.type.mono,
                fontSize = 11.sp,
                letterSpacing = 0.3.sp,
            )
        }
        StudioCheckbox(
            checked = state.externalEditorEnabled,
            onCheckedChange = onExternalEditorChange,
            label = "External editor",
        )
    }
}

@Composable
private fun EditorWorkspace(
    state: IdeUiState,
    onSourceChange: (String) -> Unit,
    onSourceFileSelect: (String) -> Unit,
    onSourceFileClose: (String, Boolean) -> Unit,
    onApiSymbolClick: (String, Int) -> Unit,
    paletteAliases: List<String>,
    spriteEditor: SpriteSheetEditorModel?,
    spriteState: SpriteEditorState?,
    mapEditor: TileMapEditorModel?,
    mapState: TileMapEditorState?,
    onCaretPositionChange: (Int, Int) -> Unit,
    modifier: Modifier,
) {
    var closeTarget by remember { mutableStateOf<SourceDocument?>(null) }

    fun requestClose(document: SourceDocument) {
        if (document.isDirty) {
            closeTarget = document
        } else {
            onSourceFileClose(document.path, false)
        }
    }

    val colors = studioTheme.colors
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth()
                .height(StudioMetric.SectionHeader)
                .background(colors.Window)
                .bottomRule(colors.BevelShadow)
                .horizontalScroll(rememberScrollState())
                .padding(start = 4.dp, top = 2.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            state.openSourceFiles.forEach { document ->
                val selected = document.path == state.activeSourceFile
                val interaction = remember(document.path) { MutableInteractionSource() }
                val hovered by interaction.collectIsHoveredAsState()
                val press = rememberStudioPressLevel(interaction)
                val down = press > 0.001f
                val hoverFace = androidx.compose.ui.graphics.lerp(colors.Panel, colors.BevelLight, 0.22f)
                val surfaceModifier = when {
                    selected && down -> Modifier.studioSunkenBevel(colors.PressedStrong, colors)
                    selected -> Modifier.studioRaisedBevel(colors.EditorBackground, colors)
                    down -> Modifier.studioSunkenBevel(colors.Pressed, colors)
                    hovered -> Modifier.studioRaisedBevel(hoverFace, colors)
                    else -> Modifier
                }
                Box(
                    Modifier.fillMaxHeight()
                        .then(surfaceModifier)
                        .hoverable(interaction)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = { onSourceFileSelect(document.path) },
                        )
                        .pointerInput(document.path, onSourceFileClose) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.type == PointerEventType.Press &&
                                        event.buttons.isTertiaryPressed
                                    ) {
                                        event.changes.forEach { it.consume() }
                                        requestClose(document)
                                    }
                                }
                            }
                        }
                        .padding(start = 10.dp, end = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            document.path.substringAfterLast('/'),
                            color = when {
                                selected && down -> colors.OnSelection
                                selected -> colors.Text
                                down -> colors.Text
                                hovered -> colors.Text
                                else -> colors.TextMuted
                            },
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                        )
                        if (document.isDirty) {
                            Spacer(Modifier.width(6.dp))
                            Box(Modifier.size(5.dp).background(colors.Warning))
                        }
                        Spacer(Modifier.width(5.dp))
                        StudioIconButton(
                            onClick = { requestClose(document) },
                            size = 17.dp,
                            contentColor = if (selected && down) colors.OnSelection else null,
                        ) { color ->
                            StudioGlyph(StudioGlyphKind.Close, color, Modifier.size(9.dp))
                        }
                    }
                }
                Box(
                    Modifier.width(1.dp)
                        .fillMaxHeight(0.6f)
                        .background(colors.Border),
                )
            }
        }
        closeTarget?.let { document ->
            StudioDialog(
                title = "Unsaved tab",
                onDismissRequest = { closeTarget = null },
                actions = {
                    StudioButton(
                        "Discard and close",
                        onClick = {
                            onSourceFileClose(document.path, false)
                            closeTarget = null
                        },
                        variant = StudioButtonVariant.Danger,
                    )
                    StudioButton(
                        "Cancel",
                        onClick = { closeTarget = null },
                        variant = StudioButtonVariant.Ghost,
                    )
                    StudioButton(
                        "Save and close",
                        onClick = {
                            onSourceFileClose(document.path, true)
                            closeTarget = null
                        },
                        variant = StudioButtonVariant.Primary,
                    )
                },
            ) {
                Text(
                    "Save changes to ${document.path.substringAfterLast('/')} before closing this tab?",
                    color = studioTheme.colors.Text,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }
        }
        key(state.activeSourceFile) {
            SourceEditor(
                state.source,
                onSourceChange,
                Modifier.weight(1f).fillMaxWidth(),
                paletteAliases,
                onApiSymbolClick,
                onCaretPositionChange,
                editable = state.activeSourceDocument?.isEditable != false,
                spriteEditor = spriteEditor,
                spriteState = spriteState,
                mapEditor = mapEditor,
                mapState = mapState,
                spritesheetError = state.spritesheetError,
                tileMapError = state.tileMapError,
            )
        }
    }
}

@Composable
private fun ExternalEditorPanel(projectPath: String) {
    val colors = studioTheme.colors
    val clipboardManager = LocalClipboardManager.current
    Box(
        Modifier.fillMaxSize().background(colors.Window).padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.width(440.dp)
                .studioRaisedBevel(colors.Panel, colors, outline = colors.BorderStrong)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Text(
                "EXTERNAL EDITOR",
                color = colors.Text,
                fontSize = 11.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                letterSpacing = 0.8.sp,
            )
            SelectionContainer {
                Text(
                    "Open this project folder in your editor. Changes are picked up when you return to the IDE.",
                    color = colors.Text,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
            Text(
                projectPath,
                Modifier.fillMaxWidth()
                    .studioSunkenBevel(colors.InputBackground, colors)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                color = colors.TextMuted,
                fontFamily = studioTheme.type.mono,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioButton(
                    "Copy path",
                    onClick = { clipboardManager.setText(AnnotatedString(projectPath)) },
                    compact = true,
                    leading = { color -> StudioGlyph(StudioGlyphKind.Copy, color, Modifier.size(11.dp)) },
                )
            }
        }
    }
}

@Composable
private fun ProjectTreeItem(
    node: ProjectTreeNode,
    depth: Int,
    selectedPath: String,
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
    val isReadOnlyTextFile = !node.isDirectory && node.path.endsWith(".txt", ignoreCase = true)
    val isOpenableFile = isKotlinSource || isReadOnlyTextFile
    val isEditableGameEntry = node.path.startsWith("$gameSourceDirectory/") &&
        node.path != "$gameSourceDirectory/FakeGame.kt"
    val isProtectedGameDirectory = node.isDirectory && node.path == gameSourceDirectory
    val selected = !node.isDirectory && node.path == selectedPath
    val interaction = remember(node.path) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction)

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
        val colors = studioTheme.colors
        val down = press > 0.001f
        val hoverFace = androidx.compose.ui.graphics.lerp(colors.Panel, colors.BevelLight, 0.22f)
        val background = when {
            selected && down -> colors.PressedStrong
            selected -> colors.Selection
            down -> colors.Pressed
            hovered -> hoverFace
            else -> Color.Transparent
        }
        Row(
            Modifier.fillMaxWidth()
                .height(StudioMetric.Row)
                .background(background)
                .studioPressedInset(press, colors.BevelDark, colors.BevelLight)
                .hoverable(interaction)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = {
                        when {
                            node.isDirectory -> onToggle(node.path)
                            isOpenableFile -> onSelect(node.path)
                        }
                    },
                )
                .padding(end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.width(2.dp).fillMaxHeight()
                    .background(
                        when {
                            selected -> colors.OnSelection
                            else -> Color.Transparent
                        },
                    ),
            )
            Row(
                Modifier.weight(1f).padding(start = (depth * 12 + 10).dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (node.isDirectory) {
                    StudioGlyph(
                        if (expanded) StudioGlyphKind.ChevronDown else StudioGlyphKind.ChevronRight,
                        if (selected) colors.OnSelection else colors.TextMuted,
                        Modifier.size(9.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                } else {
                    Box(
                        Modifier.size(if (isKotlinSource) 4.dp else 3.dp).background(
                            when {
                                selected -> colors.OnSelection
                                isKotlinSource -> colors.Accent
                                isOpenableFile -> colors.TextMuted
                                else -> colors.TextFaint
                            },
                        ),
                    )
                    Spacer(Modifier.width(7.dp))
                }
                Text(
                    node.name,
                    color = when {
                        selected -> colors.OnSelection
                        isKotlinSource -> colors.Accent
                        node.isDirectory || isOpenableFile -> colors.Text
                        else -> colors.TextMuted
                    },
                    fontWeight = if (isKotlinSource || (selected && isOpenableFile)) {
                        FontWeight.SemiBold
                    } else {
                        FontWeight.Normal
                    },
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        StudioContextMenu(
            expanded = contextMenuExpanded,
            onDismissRequest = { contextMenuExpanded = false },
            items = buildList {
                if (!isProtectedGameDirectory) {
                    add(
                        StudioMenuItem(
                            label = if (node.isDirectory) "Rename folder" else "Rename",
                            onClick = { onRename(node) },
                        ),
                    )
                }
                add(
                    StudioMenuItem(
                        label = "Delete",
                        onClick = { onDelete(node) },
                        enabled = !isProtectedGameDirectory,
                        danger = true,
                    ),
                )
            },
        )
    }
    if (node.isDirectory && expanded) {
        node.children.forEach { child ->
            ProjectTreeItem(
                node = child,
                depth = depth + 1,
                selectedPath = selectedPath,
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
        if (!editable) return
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
        if (!editable) return
        if (findMatches.isEmpty()) return
        val updated = replaceAllEditorMatches(editorValue.text, findMatches, replaceQuery.text)
        val caret = findMatches.first().start + replaceQuery.text.length
        editorValue = TextFieldValue(updated, selection = TextRange(caret.coerceIn(0, updated.length)))
        completionCursor = null
        onSourceChange(updated)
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
                onReplaceQueryChange = { replaceQuery = it },
                replaceExpanded = replaceVisible,
                onToggleReplace = { if (editable) replaceVisible = !replaceVisible },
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
                            x = gutterWidth +
                                (1.dp + 12.dp).roundToPx() +
                                cursorRect.left.roundToInt(),
                            y = 7.dp.roundToPx() + cursorRect.bottom.roundToInt(),
                        )
                    }
                        .width(330.dp)
                        .heightIn(max = 240.dp)
                        .studioRaisedBevel(
                            background = editorColors.Panel,
                            colors = editorColors,
                            outline = editorColors.BorderStrong,
                        ),
                    contentPadding = PaddingValues(4.dp),
                ) {
                    if (completionContext.afterDot && receiverInfo != null) {
                        item(key = "receiver") {
                            Column(
                                Modifier.fillMaxWidth()
                                    .padding(horizontal = 7.dp, vertical = 5.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    "Members of ${receiverInfo.typeName}",
                                    color = editorColors.Text,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    "Type inferred from ${receiverInfo.reason}.",
                                    color = editorColors.TextMuted,
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp,
                                )
                                if (receiverInfo.alternatives.isNotEmpty()) {
                                    Text(
                                        "Other guesses: " +
                                            receiverInfo.alternatives.joinToString("; "),
                                        color = editorColors.TextMuted,
                                        fontSize = 10.sp,
                                        lineHeight = 13.sp,
                                    )
                                }
                            }
                        }
                    }
                    itemsIndexed(
                        items = completions,
                        key = { _, completion -> "completion:${completion.label}" },
                    ) { index, completion ->
                        val interaction = remember(completion.label) { MutableInteractionSource() }
                        val hovered by interaction.collectIsHoveredAsState()
                        val press = rememberStudioPressLevel(interaction)
                        val selectedRow = index == selectedCompletion
                        val down = press > 0.001f
                        val hoverFace = androidx.compose.ui.graphics.lerp(
                            editorColors.Panel,
                            editorColors.BevelLight,
                            0.22f,
                        )
                        val background = when {
                            selectedRow && down -> editorColors.PressedStrong
                            selectedRow -> editorColors.Selection
                            down -> editorColors.Pressed
                            hovered -> hoverFace
                            else -> Color.Transparent
                        }
                        Row(
                            Modifier.fillMaxWidth()
                                .background(background)
                                .studioPressedInset(press, editorColors.BevelDark, editorColors.BevelLight)
                                .hoverable(interaction)
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                    onClick = { acceptCompletion(completion) },
                                )
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            CompletionOriginIcon(completion.origin, onSelection = selectedRow)
                            Text(
                                completion.label,
                                modifier = Modifier.weight(1f, fill = false),
                                color = if (selectedRow) editorColors.OnSelection else editorColors.Text,
                                fontFamily = studioTheme.type.mono,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val detail = completion.compactDetail()
                            if (detail.isNotBlank()) {
                                Text(
                                    detail,
                                    modifier = Modifier.weight(1f),
                                    color = if (selectedRow) {
                                        editorColors.OnSelection.copy(alpha = 0.85f)
                                    } else {
                                        editorColors.TextMuted
                                    },
                                    fontFamily = studioTheme.type.mono,
                                    fontSize = 12.sp,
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
                                    .padding(horizontal = 7.dp, vertical = 5.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Box(
                                    Modifier.fillMaxWidth()
                                        .height(2.dp)
                                        .studioHorizontalGroove(editorColors),
                                )
                                if (selectedItem.description.isNotBlank()) {
                                    Text(
                                        selectedItem.description,
                                        color = editorColors.Text,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                    )
                                }
                                if (selectedItem.example.isNotBlank()) {
                                    Text(
                                        selectedItem.example,
                                        color = editorColors.Accent,
                                        fontFamily = studioTheme.type.mono,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                    )
                                }
                            }
                        }
                    }
                }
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

@Composable
private fun ParameterInfoPopup(
    info: ParameterInfo,
    cursorRect: Rect,
    gutterWidth: Int,
    onSizeChanged: (IntSize) -> Unit = {},
) {
    val colors = studioTheme.colors
    val selectedColor = colors.OnSelection
    val selectionColor = colors.Selection
    val signature = remember(info, selectedColor, selectionColor) {
        buildAnnotatedString {
            append(info.callableName)
            append("(")
            info.parameters.forEachIndexed { index, parameter ->
                if (index > 0) append(", ")
                if (index == info.activeIndex) {
                    withStyle(
                        SpanStyle(
                            color = selectedColor,
                            fontWeight = FontWeight.Bold,
                            background = selectionColor,
                        ),
                    ) {
                        append(parameter.label)
                    }
                } else {
                    append(parameter.label)
                }
            }
            append(")")
        }
    }
    val activeParameter = info.parameters.getOrNull(info.activeIndex)
    Column(
        Modifier
            .offset {
                IntOffset(
                    x = gutterWidth + (1.dp + 12.dp).roundToPx() + cursorRect.left.roundToInt(),
                    y = 7.dp.roundToPx() + cursorRect.bottom.roundToInt() + 2.dp.roundToPx(),
                )
            }
            .onSizeChanged(onSizeChanged)
            .widthIn(max = 560.dp)
            .studioRaisedBevel(
                background = colors.Panel,
                colors = colors,
                outline = colors.BorderStrong,
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            signature,
            color = colors.Text,
            fontFamily = studioTheme.type.mono,
            fontSize = 13.sp,
            lineHeight = 17.sp,
        )
        if (info.description.isNotBlank()) {
            Text(
                info.description,
                color = colors.TextMuted,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        } else if (activeParameter?.defaultValue != null && activeParameter.defaultValue != "...") {
            Text(
                "${activeParameter.name} defaults to ${activeParameter.defaultValue}",
                color = colors.TextMuted,
                fontSize = 11.sp,
                lineHeight = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CodePreviewPopup(
    preview: CodePreview,
    endRect: Rect,
    gutterWidth: Int,
    minTopOffsetPx: Int,
    spriteEditor: SpriteSheetEditorModel,
    sheetBitmap: ImageBitmap?,
    sheetRevision: Int,
) {
    val previewColors = studioTheme.colors
    preview.errorMessage?.let { message ->
        Column(
            Modifier
                .offset {
                    IntOffset(
                        x = gutterWidth + (1.dp + 12.dp).roundToPx() + endRect.left.roundToInt(),
                        y = 7.dp.roundToPx() + max(
                            endRect.bottom.roundToInt() + 2.dp.roundToPx(),
                            minTopOffsetPx,
                        ),
                    )
                }
                .widthIn(max = 390.dp)
                .studioRaisedBevel(
                    background = previewColors.Panel,
                    colors = previewColors,
                    outline = previewColors.BorderStrong,
                )
                .padding(horizontal = 9.dp, vertical = 7.dp),
        ) {
            Text(
                message,
                color = previewColors.Error,
                fontFamily = studioTheme.type.mono,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
        return
    }
    preview.emptyMessage?.let { message ->
        Column(
            Modifier
                .offset {
                    IntOffset(
                        x = gutterWidth + (1.dp + 12.dp).roundToPx() + endRect.left.roundToInt(),
                        y = 7.dp.roundToPx() + max(
                            endRect.bottom.roundToInt() + 2.dp.roundToPx(),
                            minTopOffsetPx,
                        ),
                    )
                }
                .widthIn(max = 390.dp)
                .studioRaisedBevel(
                    background = previewColors.Panel,
                    colors = previewColors,
                    outline = previewColors.BorderStrong,
                )
                .padding(horizontal = 9.dp, vertical = 7.dp),
        ) {
            Text(
                message,
                color = previewColors.TextMuted,
                fontFamily = studioTheme.type.mono,
                fontSize = 12.sp,
                lineHeight = 16.sp,
            )
        }
        return
    }
    val tileMapBitmap = remember(preview, sheetRevision) {
        if (preview.kind == CodePreview.Kind.TILEMAP) {
            renderTileMapPreviewImage(
                preview = preview,
                sheetWidth = spriteEditor.width,
                sheetHeight = spriteEditor.height,
                sheetPixels = spriteEditor.pixelsSnapshot(),
            )
        } else {
            null
        }
    }
    if (preview.kind == CodePreview.Kind.SPRITE && sheetBitmap == null) return
    if (preview.kind == CodePreview.Kind.TILEMAP && tileMapBitmap == null) return

    val sourcePixelWidth = preview.pixelWidth
    val sourcePixelHeight = preview.pixelHeight
    val longestSide = max(sourcePixelWidth, sourcePixelHeight).coerceAtLeast(1)
    val targetLongestDp = when {
        longestSide <= 8 -> 48f
        longestSide <= 16 -> 64f
        longestSide <= 32 -> 80f
        else -> 112f
    }
    val displayScale = targetLongestDp / longestSide.toFloat()
    val boxWidthDp = (sourcePixelWidth * displayScale).coerceAtLeast(16f).dp
    val boxHeightDp = (sourcePixelHeight * displayScale).coerceAtLeast(16f).dp
    val caption = when (preview.kind) {
        CodePreview.Kind.SPRITE -> buildString {
            append("${preview.width}×${preview.height} px")
            if (preview.flipX || preview.flipY) {
                append(" · flip")
                if (preview.flipX) append('X')
                if (preview.flipY) append('Y')
            }
        }
        CodePreview.Kind.TILEMAP -> "${preview.width}×${preview.height} tiles (${preview.left}, ${preview.top})"
        CodePreview.Kind.ERROR -> ""
    }

    Column(
        Modifier
            .offset {
                IntOffset(
                    x = gutterWidth + (1.dp + 12.dp).roundToPx() + endRect.left.roundToInt(),
                    y = 7.dp.roundToPx() + max(
                        endRect.bottom.roundToInt() + 2.dp.roundToPx(),
                        minTopOffsetPx,
                    ),
                )
            }
            .studioRaisedBevel(
                background = previewColors.Panel,
                colors = previewColors,
                outline = previewColors.BorderStrong,
            )
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        val checkerLight = previewColors.WorkspaceCheckerLight
        val checkerDark = previewColors.WorkspaceCheckerDark
        Canvas(
            Modifier.size(boxWidthDp, boxHeightDp)
                .border(1.dp, previewColors.BorderStrong),
        ) {
            val checker = 6.dp.toPx().coerceAtLeast(4f)
            val cols = kotlin.math.ceil(size.width / checker).toInt()
            val rows = kotlin.math.ceil(size.height / checker).toInt()
            for (row in 0 until rows) {
                for (col in 0 until cols) {
                    val left = col * checker
                    val top = row * checker
                    val cellW = (size.width - left).coerceAtMost(checker)
                    val cellH = (size.height - top).coerceAtMost(checker)
                    drawRect(
                        color = if ((row + col) % 2 == 0) checkerLight else checkerDark,
                        topLeft = Offset(left, top),
                        size = Size(cellW, cellH),
                    )
                }
            }
            val dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1))
            when (preview.kind) {
                CodePreview.Kind.SPRITE -> if (sheetBitmap != null) {
                    scale(
                        scaleX = if (preview.flipX) -1f else 1f,
                        scaleY = if (preview.flipY) -1f else 1f,
                        pivot = Offset(size.width / 2f, size.height / 2f),
                    ) {
                        drawImage(
                            image = sheetBitmap,
                            srcOffset = IntOffset(preview.left, preview.top),
                            srcSize = IntSize(preview.width, preview.height),
                            dstOffset = IntOffset.Zero,
                            dstSize = dstSize,
                            filterQuality = FilterQuality.None,
                        )
                    }
                }
                CodePreview.Kind.TILEMAP -> if (tileMapBitmap != null) {
                    drawImage(
                        image = tileMapBitmap,
                        dstOffset = IntOffset.Zero,
                        dstSize = dstSize,
                        filterQuality = FilterQuality.None,
                    )
                }
                CodePreview.Kind.ERROR -> Unit
            }
        }
        Text(
            caption,
            color = previewColors.TextMuted,
            fontFamily = studioTheme.type.mono,
            fontSize = 11.sp,
            maxLines = 1,
        )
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
    allowReplace: Boolean,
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
    val colors = studioTheme.colors
    Column(
        Modifier.fillMaxWidth()
            .background(colors.Panel)
            .bottomRule(colors.BevelShadow)
            .padding(horizontal = 7.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (allowReplace) {
                FindBarIcon(
                    label = if (replaceExpanded) "▾" else "▸",
                    onClick = onToggleReplace,
                    active = replaceExpanded,
                )
            } else {
                Spacer(Modifier.width(28.dp))
            }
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
                    color = if (matchCount == 0) colors.Error else colors.Text,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
            FindBarIcon("↑", onPrevious, enabled = matchCount > 0)
            FindBarIcon("↓", onNext, enabled = matchCount > 0)
            FindBarIcon("Cc", onToggleMatchCase, active = matchCase)
            FindBarIcon("X", onClose)
        }
        if (allowReplace && replaceExpanded) {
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
    val colors = studioTheme.colors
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
            color = colors.Text,
            fontFamily = studioTheme.type.mono,
            fontSize = 14.sp,
        ),
        cursorBrush = SolidColor(colors.Accent),
        decorationBox = { innerTextField ->
            Box(
                Modifier.fillMaxWidth()
                    .height(26.dp)
                    .studioSunkenBevel(colors.InputBackground, colors)
                    .padding(horizontal = 7.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.text.isEmpty()) {
                    Text(
                        placeholder,
                        color = colors.TextMuted,
                        fontFamily = studioTheme.type.mono,
                        fontSize = 14.sp,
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
    val colors = studioTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction, enabled)
    val down = press > 0.001f
    val hoverFace = androidx.compose.ui.graphics.lerp(colors.Panel, colors.BevelLight, 0.22f)
    val surface = when {
        !enabled -> Modifier.studioRaisedBevel(colors.Panel, colors, enabled = false)
        active && down -> Modifier.studioSunkenBevel(colors.PressedStrong, colors)
        active -> Modifier.studioRaisedBevel(
            background = colors.Selection,
            colors = colors,
            outline = colors.SelectionBorder,
        )
        down -> Modifier.studioSunkenBevel(colors.Pressed, colors)
        hovered -> Modifier.studioRaisedBevel(hoverFace, colors)
        else -> Modifier.studioRaisedBevel(colors.PanelRaised, colors)
    }
    Box(
        Modifier.height(26.dp)
            .width(if (label.length > 1) 30.dp else 26.dp)
            .then(surface)
            .studioPressedInset(press, colors.BevelDark, colors.BevelLight)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = when {
                !enabled -> colors.TextFaint
                active -> colors.OnSelection
                else -> colors.Text
            },
            fontFamily = studioTheme.type.mono,
            fontSize = if (label == "Cc") 12.sp else 15.sp,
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
    val colors = studioTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction, enabled)
    val down = press > 0.001f
    val hoverFace = androidx.compose.ui.graphics.lerp(colors.Panel, colors.BevelLight, 0.22f)
    val surface = when {
        !enabled -> if (accent) {
            Modifier.studioRaisedBevel(colors.Accent, colors, enabled = false, outline = colors.BorderStrong)
        } else {
            Modifier.studioRaisedBevel(colors.Panel, colors, enabled = false)
        }
        accent && down -> Modifier.studioSunkenBevel(colors.PressedStrong, colors)
        accent -> Modifier.studioRaisedBevel(
            background = colors.Accent,
            colors = colors,
            outline = colors.BorderStrong,
        )
        down -> Modifier.studioSunkenBevel(colors.Pressed, colors)
        hovered -> Modifier.studioRaisedBevel(hoverFace, colors)
        else -> Modifier.studioRaisedBevel(colors.PanelRaised, colors)
    }
    Box(
        Modifier.height(26.dp)
            .then(surface)
            .studioPressedInset(press, colors.BevelDark, colors.BevelLight)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = when {
                !enabled -> if (accent) colors.AccentText.copy(alpha = 0.6f) else colors.TextFaint
                accent -> colors.AccentText
                else -> colors.Text
            },
            fontSize = 12.sp,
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
private fun CompletionOriginIcon(origin: CompletionOrigin, onSelection: Boolean = false) {
    val colors = studioTheme.colors
    val apiColor = if (onSelection) colors.OnSelection else colors.Accent
    val fileColor = if (onSelection) colors.OnSelection else colors.CodeNumber
    Canvas(Modifier.size(12.dp)) {
        val stroke = 1.dp.toPx()
        when (origin) {
            CompletionOrigin.API -> {
                drawCircle(
                    color = apiColor,
                    radius = size.minDimension / 2f - stroke / 2f,
                    style = Stroke(width = stroke),
                )
                drawCircle(
                    color = apiColor,
                    radius = size.minDimension / 6f,
                )
            }
            CompletionOrigin.FILE -> {
                val left = size.width * 0.22f
                val top = size.height * 0.08f
                val right = size.width * 0.78f
                val bottom = size.height * 0.92f
                drawRoundRect(
                    color = fileColor,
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
                    color = fileColor,
                    start = Offset(lineStart, firstLine),
                    end = Offset(lineEnd, firstLine),
                    strokeWidth = stroke,
                )
                drawLine(
                    color = fileColor,
                    start = Offset(lineStart, secondLine),
                    end = Offset(lineEnd, secondLine),
                    strokeWidth = stroke,
                )
            }
        }
    }
}
