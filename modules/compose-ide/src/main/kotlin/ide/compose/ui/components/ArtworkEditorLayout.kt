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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun ArtworkEditorLayout(
    toolbar: @Composable (Modifier) -> Unit,
    canvas: @Composable (Modifier) -> Unit,
    sidePanel: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(
        Modifier.fillMaxSize()
            .background(StudioTheme.EditorBackground)
            .padding(8.dp),
    ) {
        val sidePanelWidth = if (maxWidth < 820.dp) 220.dp else 300.dp
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            toolbar(Modifier.fillMaxWidth())
            Row(
                Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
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
    Box(
        Modifier.padding(horizontal = 4.dp)
            .width(1.dp)
            .height(16.dp)
            .background(StudioTheme.Border),
    )
    StudioButton("Undo", onClick = onUndo, enabled = canUndo, compact = true)
    StudioButton("Redo", onClick = onRedo, enabled = canRedo, compact = true)
    StudioButton("Fit", onClick = onFit, compact = true)
}
