package ide.compose.ui.tilemap

import ide.compose.application.model.*
import ide.compose.ui.components.*
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import ide.compose.application.model.SpriteSheetEditorModel
import ide.compose.application.model.SpriteTool
import ide.compose.application.model.TileMapEditorModel
import ide.compose.application.model.TileMapEditorState
import ide.compose.application.model.TileMapTool
import ide.compose.ui.spritesheet.SpriteToolIcon
import konsole.TileMap

@Composable
internal fun MapTools(
    editor: TileMapEditorModel,
    state: TileMapEditorState,
    spriteEditor: SpriteSheetEditorModel?,
    modifier: Modifier,
    onFit: () -> Unit,
) {
    val colors = studioTheme.colors
    Row(
        modifier.studioRaisedBevel(colors.Panel, colors)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 7.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val toolGroups = listOf(
            listOf(TileMapTool.PENCIL, TileMapTool.FILL, TileMapTool.SELECT),
            listOf(TileMapTool.LINE, TileMapTool.CIRCLE, TileMapTool.RECTANGLE),
        )
        toolGroups.forEachIndexed { groupIndex, tools ->
            if (groupIndex > 0) EditorToolbarDivider()
            tools.forEach { tool ->
                val spriteTool = when (tool) {
                    TileMapTool.PENCIL -> SpriteTool.PENCIL
                    TileMapTool.FILL -> SpriteTool.FILL
                    TileMapTool.SELECT -> SpriteTool.SELECT
                    TileMapTool.LINE -> SpriteTool.LINE
                    TileMapTool.CIRCLE -> SpriteTool.CIRCLE
                    TileMapTool.RECTANGLE -> SpriteTool.RECTANGLE
                }
                val interaction = remember(tool) { MutableInteractionSource() }
                val hovered by interaction.collectIsHoveredAsState()
                Box(Modifier.hoverable(interaction)) {
                    StudioIconButton(
                        onClick = { editor.selectTool(tool) },
                        selected = state.tool == tool,
                        size = 30.dp,
                    ) { color -> SpriteToolIcon(spriteTool, color) }
                    if (hovered) {
                        Popup(
                            alignment = Alignment.TopCenter,
                            offset = with(LocalDensity.current) { IntOffset(0, 32.dp.roundToPx()) },
                            properties = PopupProperties(focusable = false),
                        ) {
                            Box(
                                Modifier.studioRaisedBevel(
                                    background = colors.Panel,
                                    colors = colors,
                                    outline = colors.BorderStrong,
                                ).padding(horizontal = 8.dp, vertical = 5.dp),
                            ) {
                                Text(tool.label, color = colors.Text, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
        EditorToolbarDivider()
        BrushFlipControls(
            flipX = state.brushFlipX,
            flipY = state.brushFlipY,
            onToggleFlipX = editor::toggleBrushFlipX,
            onToggleFlipY = editor::toggleBrushFlipY,
        )
        EditorToolbarDivider()
        val screenInteraction = remember { MutableInteractionSource() }
        val screenHovered by screenInteraction.collectIsHoveredAsState()
        Box(Modifier.hoverable(screenInteraction)) {
            StudioIconButton(
                onClick = { editor.setScreenOverlayVisible(!state.screenOverlayVisible) },
                selected = state.screenOverlayVisible,
                size = 30.dp,
            ) { color -> StudioGlyph(StudioGlyphKind.Screen, color, Modifier.size(14.dp)) }
            if (screenHovered) {
                Popup(
                    alignment = Alignment.TopCenter,
                    offset = with(LocalDensity.current) { IntOffset(0, 32.dp.roundToPx()) },
                    properties = PopupProperties(focusable = false),
                ) {
                    Box(
                        Modifier.studioRaisedBevel(
                            background = colors.Panel,
                            colors = colors,
                            outline = colors.BorderStrong,
                        ).padding(horizontal = 8.dp, vertical = 5.dp),
                    ) {
                        Text(
                            if (state.screenOverlayVisible) {
                                "Hide screen frame"
                            } else {
                                "Show screen frame"
                            },
                            color = colors.Text,
                            fontSize = 11.sp,
                        )
                    }
                }
            }
        }
        if (state.screenOverlayVisible) {
            Text(
                "SCREEN ${state.screenWidth}×${state.screenHeight}  " +
                    "AT ${state.overlayX}, ${state.overlayY}",
                color = colors.Info,
                fontFamily = studioTheme.type.mono,
                fontSize = 12.sp,
                maxLines = 1,
            )
        }
        EditorHistoryControls(
            canUndo = editor.canUndo(),
            onUndo = editor::undo,
            canRedo = editor.canRedo(),
            onRedo = editor::redo,
            onFit = onFit,
        )
        Text(
            "ZOOM ${state.zoom}×",
            color = colors.TextMuted,
            fontFamily = studioTheme.type.mono,
            fontSize = 12.sp,
        )
        Text(
            if (state.hoverX == null || state.hoverY == null) {
                "CELL —  TILE —"
            } else {
                "CELL ${state.hoverX}, ${state.hoverY}  TILE ${editor.tileAt(state.hoverX, state.hoverY)}"
            },
            color = colors.TextMuted,
            fontFamily = studioTheme.type.mono,
            fontSize = 12.sp,
            maxLines = 1,
        )
        Box(Modifier.weight(1f))
        val flipLabel = buildString {
            if (state.brushFlipX) append(" · FLIP X")
            if (state.brushFlipY) append(" · FLIP Y")
        }
        Text(
            if (state.selectedTile == TileMap.EMPTY) {
                "EMPTY CELL$flipLabel"
            } else {
                "TILE ${state.selectedTile} · BRUSH " +
                    "${state.selectedTileWidth}×${state.selectedTileHeight}$flipLabel"
            },
            color = colors.Accent,
            fontFamily = studioTheme.type.mono,
            fontSize = 12.sp,
            maxLines = 1,
        )
        if (spriteEditor == null) {
            Text(
                "NO SPRITESHEET",
                color = colors.Error,
                fontFamily = studioTheme.type.mono,
                fontSize = 12.sp,
            )
        }
    }
}
