package ide.compose.ui.tilemap

import ide.compose.application.model.*
import ide.compose.ui.components.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.application.model.SpriteEditorState
import ide.compose.application.model.SpriteSheetEditorModel
import ide.compose.application.model.TileMapEditorModel

@Composable
fun TileMapScreen(
    mapEditor: TileMapEditorModel?,
    spriteEditor: SpriteSheetEditorModel?,
    spriteState: SpriteEditorState?,
    error: String?,
) {
    if (mapEditor == null) {
        val colors = studioTheme.colors
        Box(
            Modifier.fillMaxSize()
                .clipToBounds()
                .background(colors.Window)
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "Could not load tile map: ${error ?: "No editor available"}",
                Modifier.studioRaisedBevel(colors.Panel, colors)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                color = colors.Error,
                fontSize = 13.sp,
            )
        }
        return
    }

    val state by mapEditor.state.collectAsState()
    var canvasSize by remember(mapEditor) { mutableStateOf(IntSize.Zero) }
    ArtworkEditorLayout(
        toolbar = { modifier ->
            MapTools(mapEditor, state, spriteEditor, modifier) {
                mapEditor.fit(canvasSize.width.toFloat(), canvasSize.height.toFloat())
            }
        },
        canvas = { modifier ->
            MapCanvas(mapEditor, spriteEditor, spriteState, state, modifier) { canvasSize = it }
        },
        sidePanel = { modifier ->
            TileMapSidePanel(mapEditor, state, spriteEditor, spriteState, modifier)
        },
    )
}
