package ide.compose.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

@Composable
internal fun ArtworkEditorLayout(
    toolbar: @Composable (Modifier) -> Unit,
    canvas: @Composable (Modifier) -> Unit,
    sidePanel: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .background(studioTheme.colors.Window)
            .padding(6.dp),
    ) {
        val sidePanelWidth = if (maxWidth < 820.dp) 220.dp else 300.dp
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            toolbar(Modifier.fillMaxWidth())
            Row(
                Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                canvas(Modifier.weight(1f).fillMaxHeight())
                sidePanel(Modifier.width(sidePanelWidth).fillMaxHeight())
            }
        }
    }
}

@Composable
internal fun EditorHistoryControls(
    canUndo: Boolean,
    onUndo: () -> Unit,
    canRedo: Boolean,
    onRedo: () -> Unit,
    onFit: () -> Unit,
) {
    EditorToolbarDivider()
    StudioButton("Undo", onClick = onUndo, enabled = canUndo, compact = true)
    StudioButton("Redo", onClick = onRedo, enabled = canRedo, compact = true)
    StudioButton("Fit", onClick = onFit, compact = true)
}

/** Subtle vertical rule that separates toolbar tool groups. */
@Composable
internal fun EditorToolbarDivider() {
    val colors = studioTheme.colors
    Box(
        Modifier.padding(horizontal = 4.dp)
            .width(2.dp)
            .height(18.dp)
            .studioVerticalGroove(colors),
    )
}

/** Round-dotted stroke used for selection marquees and the Select tool icon. */
internal fun dottedStroke(width: Float): Stroke = Stroke(
    width = width,
    cap = StrokeCap.Round,
    pathEffect = PathEffect.dashPathEffect(
        floatArrayOf(width * 0.25f, width * 1.75f),
        0f,
    ),
)

/** Brush-mirror toggles used by the map editor toolbar. */
@Composable
internal fun BrushFlipControls(
    flipX: Boolean,
    flipY: Boolean,
    onToggleFlipX: () -> Unit,
    onToggleFlipY: () -> Unit,
) {
    EditorFlipButton("Flip brush horizontally (X)", StudioGlyphKind.FlipHorizontal, flipX, onToggleFlipX)
    EditorFlipButton("Flip brush vertically (Y)", StudioGlyphKind.FlipVertical, flipY, onToggleFlipY)
}

@Composable
private fun EditorFlipButton(
    label: String,
    glyph: StudioGlyphKind,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Box(Modifier.hoverable(interaction)) {
        StudioIconButton(
            onClick = onClick,
            selected = selected,
            size = 30.dp,
        ) { color ->
            StudioGlyph(glyph, color, Modifier.size(14.dp))
        }
        if (hovered) {
            Popup(
                alignment = Alignment.TopCenter,
                offset = with(LocalDensity.current) {
                    IntOffset(0, 32.dp.roundToPx())
                },
                properties = PopupProperties(focusable = false),
            ) {
                Text(
                    label,
                    Modifier.studioRaisedBevel(
                        background = studioTheme.colors.Panel,
                        colors = studioTheme.colors,
                        outline = studioTheme.colors.BorderStrong,
                    ).padding(horizontal = 8.dp, vertical = 5.dp),
                    color = studioTheme.colors.Text,
                    fontSize = 11.sp,
                )
            }
        }
    }
}
