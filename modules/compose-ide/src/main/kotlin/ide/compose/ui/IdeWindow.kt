package ide.compose.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.application.IdeController
import ide.compose.domain.IdeScreen
import ide.compose.domain.IdeUiState
import java.awt.Cursor

@Composable
fun IdeWindow(
    controller: IdeController,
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
                val wideLayout = maxWidth >= 940.dp
                val maxOutputHeight = (maxHeight - 240.dp).coerceAtLeast(90.dp)
                val density = LocalDensity.current
                var outputHeight by remember { mutableStateOf(148.dp) }
                val visibleOutputHeight = outputHeight.coerceIn(80.dp, maxOutputHeight)
                Column(Modifier.fillMaxSize()) {
                    TitleBar(state, wideLayout, hasUnsavedSprites)
                    Toolbar(state, controller, hasUnsavedSprites)
                    ScreenTabs(state, controller)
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
                            )
                            IdeScreen.SPRITESHEET -> SpritesheetScreen(spriteEditor, state.spritesheetError)
                            IdeScreen.TILEMAP -> TileMapScreen(
                                mapEditor = mapEditor,
                                spriteEditor = spriteEditor,
                                spriteState = spriteState,
                                error = state.tileMapError,
                                onApplyMapSize = controller::saveMapSize,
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
                    BuildOutput(state, visibleOutputHeight)
                    StatusBar(state, wideLayout)
                }
            }
        }
        if (closePromptVisible) {
            StudioDialog(
                title = "Unsaved artwork",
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
                    "Save the spritesheet, tile flags, and tile map before closing the editor?",
                    color = StudioTheme.Text,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }
        }
    }
}

@Composable
private fun TitleBar(state: IdeUiState, wideLayout: Boolean, hasUnsavedSprites: Boolean) {
    val projectName = remember(state.projectPath) {
        state.projectPath.trimEnd('\\', '/')
            .substringAfterLast('\\')
            .substringAfterLast('/')
            .ifBlank { "Project" }
    }
    val hasChanges = state.sourceDirty || hasUnsavedSprites
    val statusColor = when {
        state.isBuilding -> StudioTheme.Accent
        hasChanges -> StudioTheme.Warning
        else -> StudioTheme.TextMuted
    }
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
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(5.dp).background(statusColor))
        Spacer(Modifier.width(7.dp))
        Text(
            state.status,
            Modifier.widthIn(max = if (wideLayout) 360.dp else 220.dp),
            color = if (hasChanges) StudioTheme.Warning else StudioTheme.TextMuted,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Toolbar(
    state: IdeUiState,
    controller: IdeController,
    hasUnsavedSprites: Boolean,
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
            onClick = controller::save,
            enabled = (state.sourceLoaded && state.sourceDirty) || hasUnsavedSprites,
            compact = true,
            leading = { color -> StudioGlyph(StudioGlyphKind.Save, color, Modifier.size(11.dp)) },
        )
        ToolbarSeparator()
        StudioButton(
            if (state.isBuilding) "Running…" else "Run",
            onClick = controller::compileAndRun,
            enabled = state.sourceLoaded && !state.isBuilding,
            variant = StudioButtonVariant.Primary,
            compact = true,
            leading = { color -> StudioGlyph(StudioGlyphKind.Play, color, Modifier.size(10.dp)) },
        )
        StudioButton(
            "Stop",
            onClick = controller::stop,
            enabled = state.isBuilding,
            compact = true,
            leading = { color -> StudioGlyph(StudioGlyphKind.Stop, color, Modifier.size(9.dp)) },
        )
        StudioButton(
            "Export .kcart",
            onClick = controller::exportCartridge,
            enabled = state.sourceLoaded && !state.isBuilding,
            compact = true,
        )
        StudioButton(
            "Standalone",
            onClick = controller::generateRelease,
            enabled = state.sourceLoaded && !state.isBuilding,
            compact = true,
            leading = { color -> StudioGlyph(StudioGlyphKind.Release, color, Modifier.size(11.dp)) },
        )
        ToolbarSeparator()
        StudioButton(
            "Explorer",
            onClick = controller::openProjectFolder,
            compact = true,
            leading = { color -> StudioGlyph(StudioGlyphKind.Folder, color, Modifier.size(11.dp)) },
        )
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
private fun ScreenTabs(state: IdeUiState, controller: IdeController) {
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
            Box(
                Modifier.fillMaxHeight()
                    .background(
                        when {
                            selected -> StudioTheme.Panel
                            hovered -> StudioTheme.Hover
                            else -> Color.Transparent
                        },
                    )
                    .drawBehind {
                        if (selected) {
                            val stroke = 2.dp.toPx()
                            drawRect(
                                StudioTheme.Accent,
                                topLeft = Offset(0f, size.height - stroke),
                                size = Size(size.width, stroke),
                            )
                        }
                    }
                    .hoverable(interaction)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = { controller.selectScreen(screen) },
                    )
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    screen.label.uppercase(),
                    color = if (selected) StudioTheme.TextBright else StudioTheme.TextMuted,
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
private fun BuildOutput(state: IdeUiState, height: androidx.compose.ui.unit.Dp) {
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
                if (state.isBuilding) "RUNNING" else "IDLE",
                color = if (state.isBuilding) StudioTheme.Accent else StudioTheme.TextFaint,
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

@Composable
private fun StatusBar(state: IdeUiState, wideLayout: Boolean) {
    val javaVersion = remember { System.getProperty("java.version").orEmpty().substringBefore('+') }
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
        if (wideLayout) {
            Text(
                if (state.sourceLoaded) "KOTLIN" else "NO FILE",
                color = StudioTheme.TextFaint,
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                letterSpacing = 0.5.sp,
            )
            Box(
                Modifier.padding(horizontal = 10.dp)
                    .width(1.dp)
                    .height(10.dp)
                    .background(StudioTheme.Border),
            )
        }
        Text(
            if (javaVersion.isBlank()) "JAVA" else "JAVA $javaVersion",
            color = StudioTheme.TextFaint,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            letterSpacing = 0.3.sp,
        )
    }
}
