package ide.compose.ui.tilemap

import ide.compose.application.model.*
import ide.compose.ui.components.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.application.model.TileMapEditorState
import kotlin.math.max

internal fun statusLine(state: TileMapEditorState): String {
    val dirty = if (state.hasUnsavedChanges) " · unsaved changes" else ""
    return "${state.width} × ${state.height} tiles$dirty"
}

/**
 * The "no tile" paint choice. It deliberately reuses the tile-card shape, so an
 * empty cell reads as a tile type instead of a command button.
 */
@Composable
internal fun EmptyTileChoice(
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = studioTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction)
    val down = press > 0.001f
    val hoverFace = androidx.compose.ui.graphics.lerp(colors.Panel, colors.BevelLight, 0.22f)
    val surface = when {
        selected && down -> Modifier.studioSunkenBevel(colors.PressedStrong, colors)
        selected -> Modifier.studioRaisedBevel(
            background = colors.Selection,
            colors = colors,
            outline = colors.SelectionBorder,
        )
        down -> Modifier.studioSunkenBevel(colors.Pressed, colors)
        hovered -> Modifier.studioRaisedBevel(hoverFace, colors)
        else -> Modifier.studioRaisedBevel(colors.Panel, colors)
    }
    Column(
        Modifier.width(68.dp)
            .then(surface)
            .studioPressedInset(press, colors.BevelDark, colors.BevelLight)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        EmptyTileSwatch(Modifier.fillMaxWidth().aspectRatio(1f))
        Text(
            "Empty",
            color = if (selected) colors.OnSelection else colors.Text,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
        )
    }
}

/**
 * Checkerboard plus a slash, the standard "nothing here" pattern. Drawn as a
 * preview so the empty paint choice matches the spritesheet tiles it sits beside.
 */
@Composable
internal fun EmptyTileSwatch(modifier: Modifier) {
    val first = studioTheme.colors.WorkspaceCheckerLight
    val second = studioTheme.colors.WorkspaceCheckerDark
    val slash = studioTheme.colors.WorkspaceGridStrong
    Canvas(modifier.background(studioTheme.colors.WorkspaceBackground).border(1.dp, studioTheme.colors.Border)) {
        val cell = 6.dp.toPx()
        var y = 0f
        var row = 0
        while (y < size.height) {
            var x = 0f
            var column = row
            while (x < size.width) {
                drawRect(
                    color = if (column % 2 == 0) first else second,
                    topLeft = Offset(x, y),
                    size = Size(cell, cell),
                )
                x += cell
                column++
            }
            y += cell
            row++
        }
        drawLine(
            slash,
            Offset(size.width * 0.22f, size.height * 0.78f),
            Offset(size.width * 0.78f, size.height * 0.22f),
            strokeWidth = max(1f, 1.dp.toPx()),
        )
    }
}
