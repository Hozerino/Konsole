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
import androidx.compose.material3.Text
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
    onOpenSettings: () -> Unit = {},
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

        Box(Modifier.fillMaxSize().background(studioTheme.colors.Window)) {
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
                        onOpenSettings = onOpenSettings,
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
                    color = studioTheme.colors.Text,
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
                    color = studioTheme.colors.Text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "Current release: $releaseVersion",
                    color = studioTheme.colors.Text,
                    fontFamily = studioTheme.type.mono,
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
                    color = studioTheme.colors.Text,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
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
    onOpenSettings: () -> Unit,
) {
    val projectName = remember(state.projectPath) {
        state.projectPath.trimEnd('\\', '/')
            .substringAfterLast('\\')
            .substringAfterLast('/')
            .ifBlank { "Project" }
    }
    val hasChanges = state.sourceDirty || hasUnsavedSprites
    val colors = studioTheme.colors
    val aboutInteraction = remember { MutableInteractionSource() }
    val aboutHovered by aboutInteraction.collectIsHoveredAsState()
    val aboutPress = rememberStudioPressLevel(aboutInteraction)
    Row(
        Modifier.fillMaxWidth()
            .height(StudioMetric.TitleBar)
            .background(colors.TitleBar)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(8.dp)
                .studioThinRaised(colors, colors.BevelSoftLight),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            "KONSOLE",
            color = colors.TitleBarText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.6.sp,
        )
        Box(
            Modifier.padding(horizontal = 9.dp)
                .width(1.dp)
                .height(13.dp)
                .background(colors.TitleBarText.copy(alpha = 0.45f)),
        )
        Text(
            projectName,
            color = colors.TitleBarText,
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
                StudioMenuItem(
                    "Export .kcart",
                    onExportCartridge,
                    enabled = state.sourceLoaded && !state.isBuilding,
                    description = "Exports a .kcart cartridge containing the compiled game, your Kotlin " +
                        "source files, spritesheet, palette, tile map, tile flags, settings, and extra " +
                        "runtime libraries. Players open or drag the .kcart onto the Konsole Runner to " +
                        "play; the Runner itself is not included.",
                ),
                StudioMenuItem("Standalone", onGenerateRelease, enabled = state.sourceLoaded && !state.isBuilding),
            ),
        )
        val aboutHoverColor = androidx.compose.ui.graphics.lerp(colors.TitleBar, colors.BevelLight, 0.24f)
        val aboutDownColor = colors.TitleBarInactive
        Text(
            "About",
            Modifier
                .background(
                    if (aboutPress > 0.001f) aboutDownColor
                    else if (aboutHovered) aboutHoverColor
                    else Color.Transparent,
                )
                .border(
                    1.dp,
                    if (aboutHovered || aboutPress > 0.001f) colors.TitleBarText.copy(alpha = 0.55f)
                    else Color.Transparent,
                )
                .studioPressedInset(aboutPress, colors.BevelDark, colors.BevelLight)
                .hoverable(aboutInteraction)
                .clickable(
                    interactionSource = aboutInteraction,
                    indication = null,
                    onClick = onShowAbout,
                )
                .padding(horizontal = 8.dp, vertical = 4.dp),
            color = colors.TitleBarText,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.width(6.dp))
        StudioSettingsButton(onClick = onOpenSettings)
        Spacer(Modifier.weight(1f))
        Text(
            if (hasChanges) "UNSAVED" else if (state.isBuilding) "WORKING" else "READY",
            color = when {
                hasChanges -> colors.SearchHighlight
                state.isBuilding -> colors.TitleBarText
                else -> colors.TitleBarTextInactive
            },
            fontSize = 10.sp,
            fontWeight = if (hasChanges || state.isBuilding) FontWeight.Bold else FontWeight.Normal,
            letterSpacing = 0.8.sp,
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
    val colors = studioTheme.colors
    val interaction = remember(label) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction, enabled)
    val active = enabled && (hovered || press > 0.001f)
    val hoverColor = androidx.compose.ui.graphics.lerp(colors.TitleBar, colors.BevelLight, 0.24f)
    val background = when {
        press > 0.001f -> colors.TitleBarInactive
        hovered -> hoverColor
        else -> Color.Transparent
    }
    Box {
        Text(
            label,
            Modifier.background(background)
                .border(
                    1.dp,
                    if (active) colors.TitleBarText.copy(alpha = 0.55f) else Color.Transparent,
                )
                .studioPressedInset(press, colors.BevelDark, colors.BevelLight)
                .hoverable(interaction)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    onClick = { expanded = true },
                )
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .onSizeChanged { anchorHeight = it.height },
            color = if (enabled) colors.TitleBarText else colors.TitleBarText.copy(alpha = 0.4f),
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
    val colors = studioTheme.colors
    Row(
        Modifier.fillMaxWidth()
            .height(StudioMetric.Toolbar)
            .background(colors.Panel)
            .drawBehind {
                val t = 1.dp.toPx().coerceAtLeast(1f)
                drawRect(colors.BevelLight, Offset.Zero, Size(size.width, t))
                drawRect(colors.BevelShadow, Offset(0f, size.height - t), Size(size.width, t))
            }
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
                ProjectBuildStatus.PENDING_CHANGES -> studioTheme.colors.Warning
                ProjectBuildStatus.COMPILING -> studioTheme.colors.StatusBuilding
                ProjectBuildStatus.COMPILED -> studioTheme.colors.StatusRunning
                ProjectBuildStatus.FAILED -> studioTheme.colors.StatusCrashed
            },
            spinning = currentBuildStatus == ProjectBuildStatus.COMPILING,
        )
        Spacer(Modifier.width(2.dp))
        ToolbarStatusGear(
            label = "RUNNER",
            description = "Game ${state.gameStatus.lowercase()}",
            color = when (state.gameStatus) {
                "Running" -> studioTheme.colors.StatusRunning
                "Starting" -> studioTheme.colors.StatusBuilding
                "Stopping" -> studioTheme.colors.Warning
                "Failed" -> studioTheme.colors.StatusCrashed
                else -> studioTheme.colors.TextFaint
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
                color = if (pointer != null) studioTheme.colors.Text else studioTheme.colors.TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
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
                    Modifier.studioRaisedBevel(
                        background = studioTheme.colors.Panel,
                        colors = studioTheme.colors,
                        outline = studioTheme.colors.BorderStrong,
                    ).padding(horizontal = 9.dp, vertical = 5.dp),
                    color = studioTheme.colors.Text,
                    fontFamily = studioTheme.type.mono,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ToolbarSeparator() {
    val colors = studioTheme.colors
    Box(
        Modifier.padding(horizontal = 3.dp)
            .width(2.dp)
            .height(18.dp)
            .drawBehind {
                val t = 1.dp.toPx().coerceAtLeast(1f)
                drawRect(colors.BevelShadow, Offset.Zero, Size(t, size.height))
                drawRect(colors.BevelLight, Offset(t, 0f), Size(t, size.height))
            },
    )
}

@Composable
private fun ScreenTabs(state: IdeUiState, onSelect: (IdeScreen) -> Unit) {
    val colors = studioTheme.colors
    Row(
        Modifier.fillMaxWidth()
            .height(StudioMetric.TabStrip)
            .background(colors.Window)
            .bottomRule(colors.BevelShadow)
            .padding(start = 6.dp, top = 3.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        IdeScreen.entries.forEach { screen ->
            val selected = state.screen == screen
            val interaction = remember(screen) { MutableInteractionSource() }
            val hovered by interaction.collectIsHoveredAsState()
            val press = rememberStudioPressLevel(interaction)
            val hoverFace = androidx.compose.ui.graphics.lerp(colors.Panel, colors.BevelLight, 0.22f)
            val surfaceModifier = when {
                selected && press > 0.001f -> Modifier.studioSunkenBevel(colors.Pressed, colors)
                selected -> Modifier.studioRaisedBevel(colors.Panel, colors)
                press > 0.001f -> Modifier.studioSunkenBevel(colors.Pressed, colors)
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
                        onClick = { onSelect(screen) },
                    )
                    .padding(horizontal = 17.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    screen.label.uppercase(),
                    color = if (selected || hovered || press > 0.001f) colors.Text else colors.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    letterSpacing = 0.9.sp,
                )
            }
        }
    }
}

@Composable
private fun ResizeGutter(onDrag: (Float) -> Unit) {
    val colors = studioTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Box(
        Modifier.fillMaxWidth()
            .height(6.dp)
            .background(colors.Window)
            .drawBehind {
                val t = 1.dp.toPx().coerceAtLeast(1f)
                drawRect(colors.BevelLight, Offset.Zero, Size(size.width, t))
                drawRect(colors.BevelShadow, Offset(0f, size.height - t), Size(size.width, t))
                if (hovered) {
                    drawRect(
                        colors.Accent,
                        Offset(0f, size.height / 2f - t / 2f),
                        Size(size.width, t),
                    )
                }
            }
            .pointerHoverIcon(
                PointerIcon(Cursor.getPredefinedCursor(Cursor.N_RESIZE_CURSOR)),
            )
            .hoverable(interaction)
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState(onDrag),
            ),
    )
}

@Composable
private fun BuildOutput(
    state: IdeUiState,
    height: androidx.compose.ui.unit.Dp,
    hasUnsavedSprites: Boolean,
) {
    val colors = studioTheme.colors
    val outputScroll = rememberScrollState()
    LaunchedEffect(state.output, outputScroll.maxValue) {
        if (outputScroll.maxValue > 0) {
            outputScroll.scrollTo(outputScroll.maxValue)
        }
    }
    Column(
        Modifier.fillMaxWidth()
            .height(height)
            .background(colors.Window),
    ) {
        Row(
            Modifier.fillMaxWidth()
                .height(StudioMetric.SectionHeader)
                .background(colors.Panel)
                .drawBehind {
                    val t = 1.dp.toPx().coerceAtLeast(1f)
                    drawRect(colors.BevelShadow, Offset(0f, size.height - t), Size(size.width, t))
                    drawRect(colors.BevelLight, Offset(0f, size.height - t * 2f), Size(size.width, t))
                }
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "BUILD OUTPUT",
                Modifier.weight(1f),
                color = colors.Text,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
            )
            Text(
                "Build status: ${buildStatusLabel(effectiveBuildStatus(state, hasUnsavedSprites))}",
                color = buildStatusColor(effectiveBuildStatus(state, hasUnsavedSprites)),
                fontFamily = studioTheme.type.mono,
                fontSize = 11.sp,
                letterSpacing = 0.3.sp,
            )
        }
        Box(
            Modifier.fillMaxWidth()
                .weight(1f)
                .padding(start = 4.dp, end = 4.dp, bottom = 4.dp),
        ) {
            SelectionContainer(
                Modifier.fillMaxSize()
                    .studioSunkenBevel(colors.EditorBackground, colors)
                    .verticalScroll(outputScroll)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Text(
                    state.output.ifEmpty {
                        "No build output yet. Run the project or generate a release to see Gradle messages here."
                    },
                    color = if (state.output.isEmpty()) colors.TextFaint else colors.Text,
                    fontFamily = studioTheme.type.mono,
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                )
            }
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

@Composable
private fun buildStatusColor(status: ProjectBuildStatus): Color = when (status) {
    ProjectBuildStatus.PENDING_CHANGES -> studioTheme.colors.Warning
    ProjectBuildStatus.COMPILING -> studioTheme.colors.Info
    ProjectBuildStatus.COMPILED -> studioTheme.colors.Success
    ProjectBuildStatus.FAILED -> studioTheme.colors.Error
}

@Composable
private fun StatusBar(state: IdeUiState, caretLine: Int, caretColumn: Int) {
    val colors = studioTheme.colors
    Row(
        Modifier.fillMaxWidth()
            .height(StudioMetric.StatusBar)
            .background(colors.Window)
            .drawBehind {
                val t = 1.dp.toPx().coerceAtLeast(1f)
                drawRect(colors.BevelLight, Offset.Zero, Size(size.width, t))
                drawRect(colors.BevelShadow, Offset(0f, t), Size(size.width, t))
            }
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(
            Modifier.weight(1f)
                .fillMaxHeight()
                .studioThinSunken(colors)
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                state.projectPath.ifBlank { state.status },
                color = colors.TextMuted,
                fontFamily = studioTheme.type.mono,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier.fillMaxHeight()
                .studioThinSunken(colors)
                .padding(horizontal = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (state.sourceLoaded) "Ln $caretLine, Col $caretColumn" else "Ln —, Col —",
                color = colors.TextMuted,
                fontFamily = studioTheme.type.mono,
                fontSize = 11.sp,
                letterSpacing = 0.2.sp,
            )
        }
    }
}
