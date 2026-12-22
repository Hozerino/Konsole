package ide.compose.ui.spritesheet

import ide.compose.application.model.*
import ide.compose.ui.components.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import ide.compose.application.model.SpriteSheetEditorModel
import ide.compose.application.model.SpriteTool
import ide.compose.application.model.SpriteEditorState

@Composable
internal fun EditorTools(
    editor: SpriteSheetEditorModel,
    state: SpriteEditorState,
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
            listOf(SpriteTool.PENCIL, SpriteTool.FILL, SpriteTool.SELECT),
            listOf(SpriteTool.LINE, SpriteTool.CIRCLE, SpriteTool.RECTANGLE),
        )
        toolGroups.forEachIndexed { groupIndex, tools ->
            if (groupIndex > 0) EditorToolbarDivider()
            tools.forEach { tool ->
                val selected = state.tool == tool
                val interactionSource = remember { MutableInteractionSource() }
                val hovered by interactionSource.collectIsHoveredAsState()
                Box {
                    StudioIconButton(
                        onClick = { editor.selectTool(tool) },
                        selected = selected,
                        size = 30.dp,
                    ) { color ->
                        SpriteToolIcon(tool, color)
                    }
                    if (hovered) {
                        Popup(
                            alignment = Alignment.TopCenter,
                            offset = with(LocalDensity.current) {
                                IntOffset(0, 32.dp.roundToPx())
                            },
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
                "PIXEL —  TILE —"
            } else {
                "PIXEL ${state.hoverX}, ${state.hoverY}  TILE ${state.hoverX / 8}, ${state.hoverY / 8}"
            },
            color = colors.TextMuted,
            fontFamily = studioTheme.type.mono,
            fontSize = 12.sp,
            maxLines = 1,
        )
    }
}

@Composable
internal fun SpriteToolIcon(tool: SpriteTool, color: Color) {
    Canvas(Modifier.size(16.dp)) {
        val stroke = 1.8.dp.toPx()
        val start = Offset(size.width * 0.22f, size.height * 0.78f)
        val end = Offset(size.width * 0.76f, size.height * 0.24f)
        when (tool) {
            SpriteTool.PENCIL -> {
                drawLine(color, start, end, strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(
                    color,
                    Offset(start.x - stroke * 0.3f, start.y + stroke * 0.3f),
                    Offset(start.x + stroke * 0.7f, start.y - stroke * 0.7f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color,
                    Offset(end.x - stroke * 0.45f, end.y + stroke * 0.45f),
                    Offset(end.x + stroke * 0.45f, end.y - stroke * 0.45f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
            SpriteTool.FILL -> {
                val bucket = Path().apply {
                    moveTo(size.width * 0.2f, size.height * 0.45f)
                    lineTo(size.width * 0.68f, size.height * 0.45f)
                    lineTo(size.width * 0.58f, size.height * 0.82f)
                    lineTo(size.width * 0.3f, size.height * 0.82f)
                    close()
                    moveTo(size.width * 0.28f, size.height * 0.4f)
                    lineTo(size.width * 0.53f, size.height * 0.16f)
                    lineTo(size.width * 0.78f, size.height * 0.41f)
                }
                drawPath(bucket, color, style = Stroke(width = stroke, cap = StrokeCap.Round))
                drawLine(
                    color,
                    Offset(size.width * 0.74f, size.height * 0.68f),
                    Offset(size.width * 0.84f, size.height * 0.8f),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round,
                )
            }
            SpriteTool.LINE -> {
                drawLine(color, start, end, strokeWidth = stroke, cap = StrokeCap.Round)
                drawCircle(color, radius = stroke * 1.2f, center = start)
                drawCircle(color, radius = stroke * 1.2f, center = end)
            }
            SpriteTool.CIRCLE -> drawCircle(
                color,
                radius = size.minDimension * 0.32f,
                center = Offset(size.width / 2f, size.height / 2f),
                style = Stroke(width = stroke),
            )
            SpriteTool.RECTANGLE -> drawRect(
                color,
                topLeft = Offset(size.width * 0.16f, size.height * 0.24f),
                size = Size(size.width * 0.68f, size.height * 0.52f),
                style = Stroke(width = stroke),
            )
            SpriteTool.SELECT -> drawRect(
                color,
                topLeft = Offset(size.width * 0.2f, size.height * 0.2f),
                size = Size(size.width * 0.6f, size.height * 0.6f),
                style = dottedStroke(stroke),
            )
        }
    }
}
