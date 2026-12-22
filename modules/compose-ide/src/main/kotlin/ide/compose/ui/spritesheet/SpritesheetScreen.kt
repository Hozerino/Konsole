package ide.compose.ui.spritesheet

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
import androidx.compose.runtime.collectAsState
import ide.compose.application.model.SpriteSheetEditorModel

@Composable
fun SpritesheetScreen(editor: SpriteSheetEditorModel?, error: String?) {
    if (editor == null) {
        val colors = studioTheme.colors
        Box(
            Modifier.fillMaxSize()
                .clipToBounds()
                .background(colors.Window)
                .padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "Could not load spritesheet: ${error ?: "No editor available"}",
                Modifier.studioRaisedBevel(colors.Panel, colors)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                color = colors.Error,
                fontSize = 13.sp,
            )
        }
        return
    }

    val state by editor.state.collectAsState()
    var canvasSize by remember(editor) { mutableStateOf(IntSize.Zero) }
    ArtworkEditorLayout(
        toolbar = { modifier ->
            EditorTools(editor, state, modifier) {
                editor.fit(canvasSize.width.toFloat(), canvasSize.height.toFloat())
            }
        },
        canvas = { modifier ->
            SpriteCanvas(editor, state, modifier) { canvasSize = it }
        },
        sidePanel = { modifier -> PalettePanel(editor, state, modifier) },
    )
}
