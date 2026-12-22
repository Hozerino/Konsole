package ide.compose.ui.tilemap

import ide.compose.application.model.*
import ide.compose.ui.components.*
import ide.compose.ui.spritesheet.imageBitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.application.model.SpriteEditorState
import ide.compose.application.model.SpriteSheetEditorModel
import ide.compose.application.model.TileMapEditorModel
import ide.compose.application.model.TileMapEditorState
import konsole.TileMap
import kotlin.math.roundToInt

internal enum class MapSidePanelTab(val label: String) {
    TILES("Tiles"),
    FLAGS("Flags"),
}

@Composable
internal fun TileMapSidePanel(
    editor: TileMapEditorModel,
    state: TileMapEditorState,
    spriteEditor: SpriteSheetEditorModel?,
    spriteState: SpriteEditorState?,
    modifier: Modifier,
) {
    val scrollState = rememberScrollState()
    var tab by remember(editor) { mutableStateOf(MapSidePanelTab.TILES) }
    LaunchedEffect(tab) { scrollState.scrollTo(0) }
    val selectedFlags = if (state.selectedTile >= 0) {
        state.tileFlags[state.selectedTile].orEmpty()
    } else {
        emptySet()
    }

    val colors = studioTheme.colors
    Box(
        modifier.studioRaisedBevel(colors.Panel, colors),
    ) {
        Column(
            Modifier.fillMaxSize().padding(10.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StudioSegmentedControl(
                    labels = MapSidePanelTab.entries.map { it.label },
                    selectedIndex = tab.ordinal,
                    onSelect = { tab = MapSidePanelTab.entries[it] },
                    modifier = Modifier.weight(1f),
                )
                StudioHelpPopover(
                    title = "Map shortcuts",
                    shortcuts = listOf(
                        "Left drag" to "Paint or select",
                        "Middle / Space" to "Pan",
                        "Wheel" to "Zoom",
                        "Ctrl+Z / Y" to "Undo / redo",
                        "Ctrl+C / X / V" to "Copy / cut / paste selection",
                        "Esc" to "Cancel paste",
                        "Delete" to "Clear selection",
                        "Flip X / Y" to "Mirror the brush before painting",
                        "Screen button" to "Show/hide screen frame",
                        "Drag frame edge" to "Move frame (Alt+drag inside)",
                        "Arrow keys" to "Nudge frame (Shift: 4 cells)",
                    ),
                )
            }

            Column(
                Modifier.weight(1f)
                    .fillMaxWidth()
                    .padding(top = 9.dp)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (tab) {
                    MapSidePanelTab.TILES -> {
                        if (spriteEditor != null && spriteState != null) {
                            StudioSectionLabel("Tile type")
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                EmptyTileChoice(
                                    selected = state.selectedTile == TileMap.EMPTY,
                                    onClick = { editor.selectTile(TileMap.EMPTY) },
                                )
                                Column(
                                    Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        if (state.selectedTile == TileMap.EMPTY) {
                                            "Empty cell selected"
                                        } else {
                                            "Empty cell"
                                        },
                                        color = if (state.selectedTile == TileMap.EMPTY) {
                                            colors.Accent
                                        } else {
                                            colors.Text
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        "Paint to clear cells; stored as -1.",
                                        color = colors.TextMuted,
                                        fontSize = 10.sp,
                                        lineHeight = 13.sp,
                                    )
                                }
                            }
                            StudioSectionLabel("Spritesheet", Modifier.padding(top = 2.dp))
                            TilePicker(
                                spriteEditor = spriteEditor,
                                spriteState = spriteState,
                                selectedTile = state.selectedTile,
                                selectedTileWidth = state.selectedTileWidth,
                                selectedTileHeight = state.selectedTileHeight,
                                onSelectRange = { left, top, width, height ->
                                    editor.selectTileRange(left, top, width, height, spriteEditor.tileColumns)
                                },
                            )
                            Text(
                                if (state.selectedTile == TileMap.EMPTY) {
                                    "No sprite tile selected"
                                } else {
                                    "Tile ${state.selectedTile} · " +
                                        "column ${state.selectedTile % spriteEditor.tileColumns}, " +
                                        "row ${state.selectedTile / spriteEditor.tileColumns}"
                                },
                                Modifier.fillMaxWidth(),
                                color = colors.TextMuted,
                                fontFamily = studioTheme.type.mono,
                                fontSize = 12.sp,
                            )
                            if (state.selectedTile >= 0) {
                                val manageInteraction = remember { MutableInteractionSource() }
                                val manageHovered by manageInteraction.collectIsHoveredAsState()
                                val managePress = rememberStudioPressLevel(manageInteraction)
                                val manageHoverFace = androidx.compose.ui.graphics.lerp(
                                    colors.Panel,
                                    colors.BevelLight,
                                    0.22f,
                                )
                                val managing = managePress > 0.001f
                                val manageSurface = when {
                                    managing -> Modifier.studioSunkenBevel(colors.Pressed, colors)
                                    manageHovered -> Modifier.studioRaisedBevel(manageHoverFace, colors)
                                    else -> Modifier.studioRaisedBevel(colors.Panel, colors)
                                }
                                Row(
                                    Modifier.fillMaxWidth()
                                        .then(manageSurface)
                                        .studioPressedInset(managePress, colors.BevelDark, colors.BevelLight)
                                        .hoverable(manageInteraction)
                                        .clickable(
                                            interactionSource = manageInteraction,
                                            indication = null,
                                            onClick = { tab = MapSidePanelTab.FLAGS },
                                        )
                                        .padding(horizontal = 7.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        if (selectedFlags.isEmpty()) {
                                            "No flags on this tile"
                                        } else {
                                            "${selectedFlags.size} flags on this tile"
                                        },
                                        Modifier.weight(1f),
                                        color = colors.Text,
                                        fontSize = 11.sp,
                                    )
                                    Text(
                                        "Manage",
                                        color = colors.Accent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    StudioGlyph(
                                        StudioGlyphKind.ChevronRight,
                                        colors.Accent,
                                        Modifier.size(10.dp),
                                    )
                                }
                            }
                        } else {
                            Text(
                                "Load a spritesheet to choose paint tiles.",
                                color = colors.TextMuted,
                                fontSize = 11.sp,
                            )
                        }
                    }
                    MapSidePanelTab.FLAGS -> {
                        SelectedTileSummary(
                            state = state,
                            spriteEditor = spriteEditor,
                            spriteState = spriteState,
                            onChooseTile = { tab = MapSidePanelTab.TILES },
                        )
                        TileFlagsContent(
                            editor = editor,
                            state = state,
                            tileIndex = state.selectedTile,
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                if (state.status.isBlank()) statusLine(state) else state.status,
                color = if (state.hasUnsavedChanges) colors.Warning else colors.TextMuted,
                fontSize = 10.sp,
                lineHeight = 14.sp,
            )
        }
        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(scrollState),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
                .padding(vertical = 4.dp, horizontal = 2.dp),
            style = androidx.compose.foundation.ScrollbarStyle(
                minimalHeight = 28.dp,
                thickness = 6.dp,
                shape = androidx.compose.ui.graphics.RectangleShape,
                hoverDurationMillis = 250,
                unhoverColor = studioTheme.colors.Border.copy(alpha = 0.55f),
                hoverColor = studioTheme.colors.Accent.copy(alpha = 0.8f),
            ),
        )
    }
}

@Composable
internal fun SelectedTileSummary(
    state: TileMapEditorState,
    spriteEditor: SpriteSheetEditorModel?,
    spriteState: SpriteEditorState?,
    onChooseTile: () -> Unit,
) {
    val tile = state.selectedTile
    val columns = spriteEditor?.tileColumns ?: 1
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SelectedTilePreview(
            tile = tile,
            flipX = state.brushFlipX,
            flipY = state.brushFlipY,
            spriteEditor = spriteEditor,
            spriteState = spriteState,
            side = 32.dp,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                if (tile == TileMap.EMPTY) "No tile selected" else "Tile $tile",
                color = studioTheme.colors.Text,
                fontFamily = studioTheme.type.mono,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (tile == TileMap.EMPTY) {
                    "Flags attach to sprite tiles."
                } else {
                    "Column ${tile % columns} · Row ${tile / columns}"
                },
                color = studioTheme.colors.TextMuted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        StudioButton(
            if (tile == TileMap.EMPTY) "Choose" else "Change",
            onClick = onChooseTile,
            compact = true,
            variant = StudioButtonVariant.Ghost,
        )
    }
}

@Composable
internal fun SelectedTilePreview(
    tile: Int,
    flipX: Boolean,
    flipY: Boolean,
    spriteEditor: SpriteSheetEditorModel?,
    spriteState: SpriteEditorState?,
    side: Dp,
) {
    val bitmap = if (spriteEditor != null && spriteState != null) {
        remember(spriteEditor, spriteState.pixelRevision) { spriteEditor.imageBitmap() }
    } else {
        null
    }
    val swatchBackground = studioTheme.colors.WorkspaceBackground
    val swatchBorder = studioTheme.colors.WorkspaceGridStrong
    Canvas(
        Modifier.size(side)
            .background(swatchBackground)
            .border(1.dp, studioTheme.colors.Border),
    ) {
        val columns = spriteEditor?.tileColumns ?: 0
        val tileCount = spriteEditor?.let { it.tileColumns * it.tileRows } ?: 0
        if (bitmap != null && columns > 0 && tile in 0 until tileCount &&
            tile != TileMap.EMPTY
        ) {
            drawTileBitmap(
                bitmap = bitmap,
                columns = columns,
                tile = tile,
                dstLeft = 0,
                dstTop = 0,
                cellPx = size.width.roundToInt(),
                flipX = flipX,
                flipY = flipY,
            )
        } else {
            drawLine(
                swatchBorder,
                Offset(size.width * 0.22f, size.height * 0.78f),
                Offset(size.width * 0.78f, size.height * 0.22f),
                strokeWidth = 1.dp.toPx(),
            )
        }
    }
}
