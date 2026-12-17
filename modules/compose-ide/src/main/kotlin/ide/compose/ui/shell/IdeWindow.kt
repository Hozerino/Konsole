package ide.compose.ui.shell

import ide.compose.ui.api.ApiScreen
import ide.compose.ui.code.CodeScreen
import ide.compose.ui.components.*
import ide.compose.ui.spritesheet.SpritesheetScreen
import ide.compose.ui.tilemap.TileMapScreen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import ide.compose.application.controller.IdeController
import ide.compose.application.model.IdeScreen
import ide.compose.application.model.IdeUiState
import ide.compose.application.model.ProjectBuildStatus
import kotlinx.coroutines.launch
import java.awt.Cursor
import kotlin.math.roundToInt

@Composable
fun IdeWindow(
    controller: IdeController,
    releaseVersion: String,
    onStartAnotherProject: () -> Unit = {},
    onOpenAnotherProject: () -> Unit = {},
    closePromptVisible: Boolean = false,
    savingBeforeClose: Boolean = false,
    onSaveAndClose: () -> Unit = {},
    onDiscardAndClose: () -> Unit = {},
    onCancelClose: () -> Unit = {},
) {
    val state by controller.state.collectAsState()
    val spriteEditor = controller.spriteSheetEditor
    val spriteState = if (spriteEditor != null) spriteEditor.state.collectAsState().value else null
    val mapEditor = controller.tileMapEditor
    val mapState = if (mapEditor != null) mapEditor.state.collectAsState().value else null
    val hasUnsavedSprites = spriteState?.hasUnsavedChanges == true ||
        mapState?.hasUnsavedChanges == true
    val paletteAliases = spriteState?.paletteEntries
        ?.mapNotNull { entry -> entry.alias.trim().takeIf(String::isNotEmpty) }
        ?.distinct()
        .orEmpty()
    var pendingProjectAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var savingBeforeProjectSwitch by remember { mutableStateOf(false) }
    var aboutDialogVisible by remember { mutableStateOf(false) }
    var caretLine by remember(state.activeSourceFile) { mutableStateOf(1) }
    var caretColumn by remember(state.activeSourceFile) { mutableStateOf(1) }
    val scope = rememberCoroutineScope()

    fun requestProjectAction(action: () -> Unit) {
        if (controller.hasUnsavedChanges()) {
            pendingProjectAction = action
        } else {
            action()
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = StudioTheme.Window,
            surface = StudioTheme.Panel,
            primary = StudioTheme.Accent,
            onBackground = StudioTheme.Text,
            onSurface = StudioTheme.Text,
        ),
    ) {
        Surface(Modifier.fillMaxSize(), color = StudioTheme.Window) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val maxOutputHeight = (maxHeight - 240.dp).coerceAtLeast(90.dp)
                val density = LocalDensity.current
                var outputHeight by remember { mutableStateOf(148.dp) }
                val visibleOutputHeight = outputHeight.coerceIn(80.dp, maxOutputHeight)
                Column(Modifier.fillMaxSize()) {
                    TitleBar(
                        state = state,
                        hasUnsavedSprites = hasUnsavedSprites,
                        onStartAnotherProject = { requestProjectAction(onStartAnotherProject) },
                        onOpenAnotherProject = { requestProjectAction(onOpenAnotherProject) },
                        onExportCartridge = controller::exportCartridge,
                        onGenerateRelease = controller::generateRelease,
                        onShowAbout = { aboutDialogVisible = true },
                    )
                    Toolbar(
                        state = state,
                        hasUnsavedSprites = hasUnsavedSprites,
                        onSave = controller::save,
                        onRun = controller::compileAndRun,
                        onStop = controller::stop,
                        onOpenProjectFolder = controller::openProjectFolder,
                    )
                    ScreenTabs(state, controller::selectScreen)
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        when (state.screen) {
                            IdeScreen.CODE -> CodeScreen(
                                state,
                                controller::updateSource,
                                controller::setExternalEditorEnabled,
                                controller::selectSourceFile,
                                controller::createSourceFile,
                                controller::renameSourceEntry,
                                controller::deleteSourceEntry,
                                controller::closeSourceFile,
                                controller::openApiSymbol,
                                onAssetOpen = { asset ->
                                    if (asset.kind == ide.compose.domain.ProjectAssetKind.SPRITESHEET) {
                                        controller.selectScreen(IdeScreen.SPRITESHEET)
                                    } else {
                                        controller.openProjectAsset(asset.kind)
                                    }
                                },
                                paletteAliases = paletteAliases,
                                spriteEditor = spriteEditor,
                                spriteState = spriteState,
                                mapEditor = mapEditor,
                                mapState = mapState,
                                onCaretPositionChange = { line, column ->
                                    caretLine = line
                                    caretColumn = column
                                },
                            )
                            IdeScreen.SPRITESHEET -> SpritesheetScreen(spriteEditor, state.spritesheetError)
                            IdeScreen.TILEMAP -> TileMapScreen(
                                mapEditor = mapEditor,
                                spriteEditor = spriteEditor,
                                spriteState = spriteState,
                                error = state.tileMapError,
                            )
                            IdeScreen.API -> ApiScreen(
                                selectedEntry = state.selectedApiEntry,
                                onSelectEntry = controller::selectApiEntry,
                            )
                        }
                    }
                    ResizeGutter(
                        onDrag = { delta ->
                            outputHeight = (outputHeight - with(density) { delta.toDp() })
                                .coerceIn(80.dp, maxOutputHeight)
                        },
                    )
                    BuildOutput(state, visibleOutputHeight, hasUnsavedSprites)
                    StatusBar(state, caretLine, caretColumn)
                }
            }
        }
        if (closePromptVisible) {
            StudioDialog(
                title = "Unsaved project changes",
                onDismissRequest = { if (!savingBeforeClose) onCancelClose() },
                actions = {
                    StudioButton(
                        "Close without saving",
                        onClick = onDiscardAndClose,
                        enabled = !savingBeforeClose,
                        variant = StudioButtonVariant.Danger,
                    )
                    StudioButton(
                        "Cancel",
                        onClick = onCancelClose,
                        enabled = !savingBeforeClose,
                        variant = StudioButtonVariant.Ghost,
                    )
                    StudioButton(
                        if (savingBeforeClose) "Saving…" else "Save and close",
                        onClick = onSaveAndClose,
                        enabled = !savingBeforeClose,
                        variant = StudioButtonVariant.Primary,
                    )
                },
            ) {
                Text(
                    "Save code, spritesheet, palette, tile flags, and map before closing the editor?",
                    color = StudioTheme.Text,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }
        }
        if (aboutDialogVisible) {
            StudioDialog(
                title = "About FantasyKonsole",
                onDismissRequest = { aboutDialogVisible = false },
                width = 360.dp,
                actions = {
                    StudioButton(
                        "Close",
                        onClick = { aboutDialogVisible = false },
                        variant = StudioButtonVariant.Primary,
                    )
                },
            ) {
                Text(
                    "FantasyKonsole IDE",
                    color = StudioTheme.TextBright,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "Current release: $releaseVersion",
                    color = StudioTheme.Text,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                )
            }
        }
        pendingProjectAction?.let { action ->
            StudioDialog(
                title = "Unsaved project changes",
                onDismissRequest = {
                    if (!savingBeforeProjectSwitch) pendingProjectAction = null
                },
                actions = {
                    StudioButton(
                        "Cancel",
                        onClick = { pendingProjectAction = null },
                        enabled = !savingBeforeProjectSwitch,
                        variant = StudioButtonVariant.Ghost,
                    )
                    StudioButton(
                        "Continue without saving",
                        onClick = {
                            pendingProjectAction = null
                            action()
                        },
                        enabled = !savingBeforeProjectSwitch,
                        variant = StudioButtonVariant.Danger,
                    )
                    StudioButton(
                        if (savingBeforeProjectSwitch) "Saving…" else "Save and continue",
                        onClick = {
                            if (!savingBeforeProjectSwitch) {
                                savingBeforeProjectSwitch = true
                                scope.launch {
                                    val saved = controller.saveProjectBeforeLeaving()
                                    savingBeforeProjectSwitch = false
                                    if (saved) {
                                        pendingProjectAction = null
                                        action()
                                    }
                                }
                            }
                        },
                        enabled = !savingBeforeProjectSwitch,
                        variant = StudioButtonVariant.Primary,
                    )
                },
            ) {
                Text(
                    "Save code, spritesheet, palette, tile flags, and map before switching projects?",
                    color = StudioTheme.Text,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }
        }
    }
}

@Composable
private fun TitleBar(
    state: IdeUiState,
    hasUnsavedSprites: Boolean,
    onStartAnotherProject: () -> Unit,
    onOpenAnotherProject: () -> Unit,
    onExportCartridge: () -> Unit,
    onGenerateRelease: () -> Unit,
    onShowAbout: () -> Unit,
) {
    val projectName = remember(state.projectPath) {
        state.projectPath.trimEnd('\\', '/')
            .substringAfterLast('\\')
            .substringAfterLast('/')
            .ifBlank { "Project" }
    }
    val hasChanges = state.sourceDirty || hasUnsavedSprites
    val aboutInteraction = remember { MutableInteractionSource() }
    val aboutHovered by aboutInteraction.collectIsHoveredAsState()
    val aboutPress = rememberStudioPressLevel(aboutInteraction)
    Row(
        Modifier.fillMaxWidth()
            .height(StudioMetric.TitleBar)
            .background(StudioTheme.Window)
            .bottomRule()
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).background(StudioTheme.Accent))
        Spacer(Modifier.width(8.dp))
        Text(
            "KONSOLE",
            color = StudioTheme.TextBright,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.6.sp,
        )
        Box(
            Modifier.padding(horizontal = 10.dp)
                .width(1.dp)
                .height(13.dp)
                .background(StudioTheme.Border),
        )
        Text(
            projectName,
            color = StudioTheme.Text,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(10.dp))
        TopBarMenu(
            label = "File",
            enabled = !state.isBuilding,
            items = listOf(
                StudioMenuItem("Start another project", onStartAnotherProject),
                StudioMenuItem("Open another project", onOpenAnotherProject),
            ),
        )
        TopBarMenu(
            label = "Export",
            enabled = state.sourceLoaded && !state.isBuilding,
            items = listOf(
                StudioMenuItem("Export .kcart", onExportCartridge, enabled = state.sourceLoaded && !state.isBuilding),
                StudioMenuItem("Standalone", onGenerateRelease, enabled = state.sourceLoaded && !state.isBuilding),
            ),
        )
        Text(
            "About",
            Modifier
                .background(
                    pressColor(
                        if (aboutHovered) StudioTheme.Hover else Color.Transparent,
                        StudioTheme.Pressed,
                        aboutPress,
                    ),
                )
                .border(1.dp, pressColor(Color.Transparent, StudioTheme.PressedBorder, aboutPress))
                .studioPressedInset(aboutPress)
                .hoverable(aboutInteraction)
                .clickable(
                    interactionSource = aboutInteraction,
                    indication = null,
                    onClick = onShowAbout,
                )
                .padding(horizontal = 8.dp, vertical = 5.dp),
            color = pressColor(
                if (aboutHovered) StudioTheme.Text else StudioTheme.TextMuted,
                StudioTheme.TextBright,
                aboutPress,
            ),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.weight(1f))
        Text(
            if (hasChanges) "UNSAVED" else if (state.isBuilding) "WORKING" else "READY",
            color = when {
                hasChanges -> StudioTheme.Warning
                state.isBuilding -> StudioTheme.Accent
                else -> StudioTheme.TextMuted
            },
            fontSize = 10.sp,
            letterSpacing = 0.6.sp,
        )
    }
}

@Composable
private fun TopBarMenu(
    label: String,
    enabled: Boolean,
    items: List<StudioMenuItem>,
) {
    var expanded by remember(label) { mutableStateOf(false) }
    var anchorHeight by remember(label) { mutableStateOf(0) }
    val interaction = remember(label) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction, enabled)
    val baseBackground = if (hovered && enabled) StudioTheme.Hover else Color.Transparent
    val background = if (enabled) pressColor(baseBackground, StudioTheme.Pressed, press) else baseBackground
    Box {
        Text(
            label,
            Modifier.background(background)
                .border(1.dp, pressColor(Color.Transparent, StudioTheme.PressedBorder, press))
                .studioPressedInset(press)
                .hoverable(interaction)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    onClick = { expanded = true },
                )
                .padding(horizontal = 8.dp, vertical = 5.dp)
                .onSizeChanged { anchorHeight = it.height },
            color = when {
                !enabled -> StudioTheme.TextFaint
                press > 0f -> StudioTheme.TextBright
                hovered -> StudioTheme.TextBright
                else -> StudioTheme.TextMuted
            },
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
        )
        StudioContextMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            items = items,
            popupAlignment = Alignment.TopStart,
            popupOffset = IntOffset(0, anchorHeight),
        )
    }
}

@Composable
private fun Toolbar(
    state: IdeUiState,
    hasUnsavedSprites: Boolean,
    onSave: () -> Unit,
    onRun: () -> Unit,
    onStop: () -> Unit,
    onOpenProjectFolder: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .height(StudioMetric.Toolbar)
            .background(StudioTheme.Panel)
            .bottomRule()
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        StudioButton(
            "Save",
            onClick = onSave,
            enabled = !state.isBuilding &&
                ((state.sourceLoaded && state.sourceDirty) || hasUnsavedSprites),
            compact = true,
            leading = { color -> StudioGlyph(StudioGlyphKind.Save, color, Modifier.size(11.dp)) },
        )
        ToolbarSeparator()
        StudioButton(
            when {
                state.runQueued -> "Queued…"
                !state.isBuilding || state.isProjectBuild -> "Run"
                state.gameStatus in setOf("Starting", "Running", "Stopping") -> "Running…"
                else -> "Building…"
            },
            onClick = onRun,
            enabled = state.sourceLoaded && (!state.isBuilding || state.isProjectBuild),
            variant = StudioButtonVariant.Primary,
            compact = true,
            leading = { color -> StudioGlyph(StudioGlyphKind.Play, color, Modifier.size(10.dp)) },
        )
        StudioButton(
            "Stop",
            onClick = onStop,
            enabled = state.isBuilding,
            compact = true,
            leading = { color -> StudioGlyph(StudioGlyphKind.Stop, color, Modifier.size(9.dp)) },
        )
        ToolbarSeparator()
        val currentBuildStatus = effectiveBuildStatus(state, hasUnsavedSprites)
        ToolbarStatusGear(
            label = "BUILD",
            description = when (currentBuildStatus) {
                ProjectBuildStatus.PENDING_CHANGES -> "Build: pending changes"
                ProjectBuildStatus.COMPILING -> "Build: compiling"
                ProjectBuildStatus.COMPILED -> "Build: compiled"
                ProjectBuildStatus.FAILED -> "Build: failed"
            },
            color = when (currentBuildStatus) {
                ProjectBuildStatus.PENDING_CHANGES -> StudioTheme.Warning
                ProjectBuildStatus.COMPILING -> StudioTheme.StatusBuilding
                ProjectBuildStatus.COMPILED -> StudioTheme.StatusRunning
                ProjectBuildStatus.FAILED -> StudioTheme.StatusCrashed
            },
            spinning = currentBuildStatus == ProjectBuildStatus.COMPILING,
        )
        Spacer(Modifier.width(2.dp))
        ToolbarStatusGear(
            label = "RUNNER",
            description = "Game ${state.gameStatus.lowercase()}",
            color = when (state.gameStatus) {
                "Running" -> StudioTheme.StatusRunning
                "Starting" -> StudioTheme.StatusBuilding
                "Stopping" -> StudioTheme.Warning
                "Failed" -> StudioTheme.StatusCrashed
                else -> StudioTheme.TextFaint
            },
            spinning = state.gameStatus == "Starting" || state.gameStatus == "Running",
        )
        ToolbarSeparator()
        StudioButton(
            "Explorer",
            onClick = onOpenProjectFolder,
            compact = true,
            leading = { color -> StudioGlyph(StudioGlyphKind.Folder, color, Modifier.size(11.dp)) },
        )
    }
}

@Composable
private fun ToolbarStatusGear(
    label: String,
    description: String,
    color: Color,
    spinning: Boolean = false,
) {
    var pointer by remember { mutableStateOf<Offset?>(null) }
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(spinning) {
        if (spinning) {
            rotation.snapTo(0f)
            rotation.animateTo(
                360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 900, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
            )
        } else {
            rotation.snapTo(0f)
        }
    }
    Box(
        Modifier.height(24.dp)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        when (event.type) {
                            PointerEventType.Enter, PointerEventType.Move -> {
                                event.changes.lastOrNull()?.let { pointer = it.position }
                            }
                            PointerEventType.Exit -> pointer = null
                        }
                    }
                }
            }
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            StudioGlyph(
                StudioGlyphKind.Gear,
                color,
                Modifier.size(15.dp).graphicsLayer { rotationZ = rotation.value },
            )
            Text(
                label,
                color = if (pointer != null) StudioTheme.Text else StudioTheme.TextMuted,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.5.sp,
                maxLines = 1,
            )
        }
        pointer?.let { cursor ->
            val offsetDp = with(LocalDensity.current) { 12.dp.roundToPx() }
            Popup(
                alignment = Alignment.TopStart,
                offset = IntOffset(
                    (cursor.x + offsetDp).roundToInt(),
                    (cursor.y + offsetDp).roundToInt(),
                ),
                onDismissRequest = {},
                properties = PopupProperties(focusable = false),
            ) {
                Text(
                    description,
                    Modifier.background(StudioTheme.PanelRaised)
                        .border(1.dp, StudioTheme.BorderStrong)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    color = StudioTheme.Text,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ToolbarSeparator() {
    Box(
        Modifier.padding(horizontal = 3.dp)
            .width(1.dp)
            .height(16.dp)
            .background(StudioTheme.Border),
    )
}

@Composable
private fun ScreenTabs(state: IdeUiState, onSelect: (IdeScreen) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .height(StudioMetric.TabStrip)
            .background(StudioTheme.Window)
            .bottomRule()
            .padding(start = 6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        IdeScreen.entries.forEach { screen ->
            val selected = state.screen == screen
            val interaction = remember(screen) { MutableInteractionSource() }
            val hovered by interaction.collectIsHoveredAsState()
            val press = rememberStudioPressLevel(interaction)
            val baseBackground = when {
                selected -> StudioTheme.Panel
                hovered -> StudioTheme.Hover
                else -> Color.Transparent
            }
            val pressedBackground = if (selected) StudioTheme.PressedStrong else StudioTheme.Pressed
            Box(
                Modifier.fillMaxHeight()
                    .background(pressColor(baseBackground, pressedBackground, press))
                    .border(1.dp, pressColor(Color.Transparent, StudioTheme.PressedBorder, press))
                    .studioPressedInset(press)
                    .drawBehind {
                        val underline = when {
                            selected -> StudioTheme.Accent
                            press > 0.001f -> StudioTheme.Accent.copy(alpha = press * 0.85f)
                            else -> Color.Transparent
                        }
                        if (underline.alpha > 0f) {
                            val stroke = 2.dp.toPx()
                            drawRect(
                                underline,
                                topLeft = Offset(0f, size.height - stroke),
                                size = Size(size.width, stroke),
                            )
                        }
                    }
                    .hoverable(interaction)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = { onSelect(screen) },
                    )
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    screen.label.uppercase(),
                    color = if (selected || press > 0f) {
                        StudioTheme.TextBright
                    } else {
                        StudioTheme.TextMuted
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp,
                )
            }
        }
    }
}

@Composable
private fun ResizeGutter(onDrag: (Float) -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Box(
        Modifier.fillMaxWidth()
            .height(6.dp)
            .background(StudioTheme.Window)
            .pointerHoverIcon(
                PointerIcon(Cursor.getPredefinedCursor(Cursor.N_RESIZE_CURSOR)),
            )
            .hoverable(interaction)
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState(onDrag),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.fillMaxWidth()
                .height(1.dp)
                .background(if (hovered) StudioTheme.Accent.copy(alpha = 0.6f) else StudioTheme.Border),
        )
    }
}

@Composable
private fun BuildOutput(
    state: IdeUiState,
    height: androidx.compose.ui.unit.Dp,
    hasUnsavedSprites: Boolean,
) {
    val outputScroll = rememberScrollState()
    LaunchedEffect(state.output, outputScroll.maxValue) {
        if (outputScroll.maxValue > 0) {
            outputScroll.scrollTo(outputScroll.maxValue)
        }
    }
    Column(
        Modifier.fillMaxWidth()
            .height(height)
            .background(StudioTheme.EditorBackground),
    ) {
        Row(
            Modifier.fillMaxWidth()
                .height(StudioMetric.SectionHeader)
                .background(StudioTheme.Panel)
                .bottomRule()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "BUILD OUTPUT",
                Modifier.weight(1f),
                color = StudioTheme.TextMuted,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
            )
            Text(
                "Build status: ${buildStatusLabel(effectiveBuildStatus(state, hasUnsavedSprites))}",
                color = buildStatusColor(effectiveBuildStatus(state, hasUnsavedSprites)),
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                letterSpacing = 0.5.sp,
            )
        }
        SelectionContainer(
            Modifier.fillMaxWidth()
                .weight(1f)
                .verticalScroll(outputScroll)
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Text(
                state.output.ifEmpty {
                    "No build output yet. Run the project or generate a release to see Gradle messages here."
                },
                color = if (state.output.isEmpty()) StudioTheme.TextFaint else StudioTheme.Text,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                lineHeight = 16.sp,
            )
        }
    }
}

private fun effectiveBuildStatus(state: IdeUiState, hasUnsavedSprites: Boolean): ProjectBuildStatus = when {
    state.gameStatus == "Running" ->
        if (state.sourceDirty || hasUnsavedSprites) ProjectBuildStatus.PENDING_CHANGES
        else ProjectBuildStatus.COMPILED
    state.buildStatus == ProjectBuildStatus.COMPILING -> ProjectBuildStatus.COMPILING
    state.sourceDirty || hasUnsavedSprites -> ProjectBuildStatus.PENDING_CHANGES
    else -> state.buildStatus
}

private fun buildStatusLabel(status: ProjectBuildStatus): String = when (status) {
    ProjectBuildStatus.PENDING_CHANGES -> "pending changes"
    ProjectBuildStatus.COMPILING -> "compiling"
    ProjectBuildStatus.COMPILED -> "compiled"
    ProjectBuildStatus.FAILED -> "failed"
}

private fun buildStatusColor(status: ProjectBuildStatus): Color = when (status) {
    ProjectBuildStatus.PENDING_CHANGES -> StudioTheme.Warning
    ProjectBuildStatus.COMPILING -> StudioTheme.Info
    ProjectBuildStatus.COMPILED -> StudioTheme.Success
    ProjectBuildStatus.FAILED -> StudioTheme.Error
}

@Composable
private fun StatusBar(state: IdeUiState, caretLine: Int, caretColumn: Int) {
    Row(
        Modifier.fillMaxWidth()
            .height(StudioMetric.StatusBar)
            .background(StudioTheme.Window)
            .topRule()
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            state.projectPath.ifBlank { state.status },
            Modifier.weight(1f),
            color = StudioTheme.TextMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            if (state.sourceLoaded) "Ln $caretLine, Col $caretColumn" else "Ln —, Col —",
            color = StudioTheme.TextMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            letterSpacing = 0.3.sp,
        )
    }
}
