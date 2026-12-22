package ide.compose.ui.shell

import ide.compose.application.controller.*
import ide.compose.ui.api.ApiScreen
import ide.compose.ui.code.CodeScreen
import ide.compose.ui.components.*
import ide.compose.ui.spritesheet.SpritesheetScreen
import ide.compose.ui.tilemap.TileMapScreen
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.application.controller.IdeController
import ide.compose.application.model.IdeScreen
import kotlinx.coroutines.launch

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
