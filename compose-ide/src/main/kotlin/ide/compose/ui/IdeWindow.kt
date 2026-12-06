package ide.compose.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.application.IdeController
import ide.compose.domain.IdeScreen
import ide.compose.domain.IdeUiState
import java.awt.Cursor
import javax.swing.JFileChooser

private val SurfaceColor = StudioTheme.Window
private val PanelColor = StudioTheme.Panel
private val BorderColor = StudioTheme.Border
private val TextColor = StudioTheme.Text
private val AccentColor = StudioTheme.Accent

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
    val hasUnsavedSprites = spriteState?.hasUnsavedChanges == true
    val paletteAliases = spriteState?.paletteEntries
        ?.mapNotNull { entry -> entry.alias.trim().takeIf(String::isNotEmpty) }
        ?.distinct()
        .orEmpty()
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = SurfaceColor,
            surface = PanelColor,
            primary = AccentColor,
            onBackground = TextColor,
            onSurface = TextColor,
        ),
    ) {
        Surface(Modifier.fillMaxSize(), color = SurfaceColor) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val wideLayout = maxWidth >= 900.dp
                val maxOutputHeight = (maxHeight - 260.dp).coerceAtLeast(90.dp)
                val density = LocalDensity.current
                var outputHeight by remember { mutableStateOf(150.dp) }
                val visibleOutputHeight = outputHeight.coerceIn(90.dp, maxOutputHeight)
                Column(Modifier.fillMaxSize().padding(if (wideLayout) 14.dp else 8.dp)) {
                    Header(state, controller, wideLayout, hasUnsavedSprites)
                    Spacer(Modifier.height(8.dp))
                    Navigation(state, controller, wideLayout)
                    Spacer(Modifier.height(8.dp))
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
                                paletteAliases,
                            )
                            IdeScreen.SPRITESHEET -> SpritesheetScreen(spriteEditor, state.spritesheetError)
                            IdeScreen.API -> ApiScreen(controller::insertExample)
                        }
                    }
                    Box(
                        Modifier.fillMaxWidth()
                            .height(8.dp)
                            .pointerHoverIcon(
                                PointerIcon(Cursor.getPredefinedCursor(Cursor.N_RESIZE_CURSOR)),
                            )
                            .draggable(
                                orientation = Orientation.Vertical,
                                state = rememberDraggableState { delta ->
                                    outputHeight = (outputHeight - with(density) { delta.toDp() })
                                        .coerceIn(90.dp, maxOutputHeight)
                                },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Spacer(
                            Modifier.width(42.dp).height(2.dp)
                                .background(StudioTheme.Border, RoundedCornerShape(1.dp)),
                        )
                    }
                    BuildOutput(state, visibleOutputHeight)
                }
            }
        }
        if (closePromptVisible) {
            AlertDialog(
                onDismissRequest = {
                    if (!savingBeforeClose) onCancelClose()
                },
                title = { Text("Unsaved spritesheet") },
                text = {
                    Text("Save the spritesheet and palette before closing the editor?")
                },
                confirmButton = {
                    TextButton(
                        onClick = onSaveAndClose,
                        enabled = !savingBeforeClose,
                    ) {
                        Text(if (savingBeforeClose) "Saving…" else "Save and close")
                    }
                },
                dismissButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(
                            onClick = onDiscardAndClose,
                            enabled = !savingBeforeClose,
                        ) {
                            Text("Close without saving")
                        }
                        TextButton(
                            onClick = onCancelClose,
                            enabled = !savingBeforeClose,
                        ) {
                            Text("Cancel")
                        }
                    }
                },
                containerColor = PanelColor,
                titleContentColor = TextColor,
                textContentColor = TextColor,
            )
        }
    }
}

@Composable
private fun Header(
    state: IdeUiState,
    controller: IdeController,
    wideLayout: Boolean,
    hasUnsavedSprites: Boolean,
) {
    Column(
        Modifier.fillMaxWidth()
            .background(PanelColor, RoundedCornerShape(8.dp))
            .border(1.dp, BorderColor, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("KONSOLE", fontSize = 17.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                Text("Fantasy console IDE", color = StudioTheme.TextMuted, fontSize = 11.sp)
            }
            Text(
                state.status,
                Modifier.weight(if (wideLayout) 2f else 1f, fill = false),
                color = if (state.sourceDirty) StudioTheme.Warning else StudioTheme.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 12.sp,
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = controller::save,
                enabled = (state.sourceLoaded && state.sourceDirty) || hasUnsavedSprites,
            ) {
                Text("Save")
            }
            Button(
                onClick = controller::compileAndRun,
                enabled = state.sourceLoaded && !state.isBuilding,
                colors = ButtonDefaults.buttonColors(containerColor = StudioTheme.Success),
            ) {
                Text(if (state.isBuilding) "Running…" else if (state.sourceDirty) "Compile & Run" else "Run")
            }
            OutlinedButton(
                onClick = controller::generateRelease,
                enabled = state.sourceLoaded && !state.isBuilding,
            ) {
                Text("Generate Release")
            }
            OutlinedButton(onClick = controller::stop, enabled = state.isBuilding) {
                Text("Stop")
            }
            OutlinedButton(
                onClick = {
                    val chooser = JFileChooser(state.projectPath).apply {
                        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                        dialogTitle = "Open Konsole Project"
                    }
                    if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                        chooser.selectedFile?.let { controller.switchProject(it.absolutePath) }
                    }
                },
                enabled = !state.isBuilding,
            ) {
                Text("Open Project")
            }
            if (wideLayout) {
                Spacer(Modifier.weight(1f))
                Text(
                    state.sourcePath,
                    color = StudioTheme.TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun Navigation(state: IdeUiState, controller: IdeController, wideLayout: Boolean) {
    Row(
        Modifier.fillMaxWidth()
            .background(PanelColor, RoundedCornerShape(8.dp))
            .border(1.dp, BorderColor, RoundedCornerShape(8.dp))
            .horizontalScroll(rememberScrollState())
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        IdeScreen.entries.forEach { screen ->
            val selected = state.screen == screen
            Box(
                Modifier.background(
                    if (selected) StudioTheme.Selection else Color.Transparent,
                    RoundedCornerShape(6.dp),
                ).clickable { controller.selectScreen(screen) }
                    .padding(horizontal = if (wideLayout) 18.dp else 14.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    screen.label,
                    color = if (selected) AccentColor else StudioTheme.Text,
                    fontSize = 13.sp,
                )
            }
        }
    }
}

@Composable
private fun BuildOutput(state: IdeUiState, height: androidx.compose.ui.unit.Dp) {
    Column(
        Modifier.fillMaxWidth()
            .height(height)
            .background(PanelColor, RoundedCornerShape(8.dp))
            .border(1.dp, BorderColor, RoundedCornerShape(8.dp))
            .padding(9.dp),
    ) {
        Text("BUILD OUTPUT", color = StudioTheme.TextMuted, fontSize = 11.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            state.output.ifEmpty { "Build and Gradle messages will appear here." },
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            color = TextColor,
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            lineHeight = 16.sp,
        )
    }
}
