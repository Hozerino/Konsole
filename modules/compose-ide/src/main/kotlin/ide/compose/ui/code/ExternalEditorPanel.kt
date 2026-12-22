package ide.compose.ui.code

import ide.compose.application.model.*
import ide.compose.ui.code.intellisense.*
import ide.compose.ui.components.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun ExternalEditorPanel(projectPath: String) {
    val colors = studioTheme.colors
    val clipboardManager = LocalClipboardManager.current
    Box(
        Modifier.fillMaxSize().background(colors.Window).padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.width(440.dp)
                .studioRaisedBevel(colors.Panel, colors, outline = colors.BorderStrong)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Text(
                "EXTERNAL EDITOR",
                color = colors.Text,
                fontSize = 11.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                letterSpacing = 0.8.sp,
            )
            SelectionContainer {
                Text(
                    "Open this project folder in your editor. Changes are picked up when you return to the IDE.",
                    color = colors.Text,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
            Text(
                projectPath,
                Modifier.fillMaxWidth()
                    .studioSunkenBevel(colors.InputBackground, colors)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                color = colors.TextMuted,
                fontFamily = studioTheme.type.mono,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioButton(
                    "Copy path",
                    onClick = { clipboardManager.setText(AnnotatedString(projectPath)) },
                    compact = true,
                    leading = { color -> StudioGlyph(StudioGlyphKind.Copy, color, Modifier.size(11.dp)) },
                )
            }
        }
    }
}
