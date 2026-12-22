package ide.compose.ui.code

import ide.compose.application.model.*
import ide.compose.ui.code.intellisense.*
import ide.compose.ui.components.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.application.model.SpriteEditorState
import ide.compose.application.model.SpriteSheetEditorModel
import ide.compose.application.model.TileMapEditorModel
import ide.compose.application.model.TileMapEditorState
import ide.compose.application.model.IdeUiState
import ide.compose.domain.SourceDocument

@Composable
internal fun EditorInfoBar(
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
internal fun EditorWorkspace(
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
