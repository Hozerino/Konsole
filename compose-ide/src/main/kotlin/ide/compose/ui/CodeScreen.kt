package ide.compose.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.domain.IdeUiState

private val EditorBackground = androidx.compose.ui.graphics.Color(0xFF111820)
private val EditorText = androidx.compose.ui.graphics.Color(0xFFD8DEE9)

@Composable
fun CodeScreen(
    state: IdeUiState,
    onSourceChange: (String) -> Unit,
    onExternalEditorChange: (Boolean) -> Unit,
) {
    Column(
        Modifier.fillMaxSize()
            .background(EditorBackground, RoundedCornerShape(8.dp))
            .border(1.dp, androidx.compose.ui.graphics.Color(0xFF354354), RoundedCornerShape(8.dp))
            .padding(10.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (state.sourceDirty) "${state.sourcePath}  •" else state.sourcePath,
                Modifier.weight(1f),
                color = Color(0xFF9AA7B7),
                fontSize = 11.sp,
            )
            Row(
                Modifier.padding(start = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = state.externalEditorEnabled,
                    onCheckedChange = onExternalEditorChange,
                )
                Text(
                    "External editor",
                    Modifier.clickable { onExternalEditorChange(!state.externalEditorEnabled) },
                    color = Color(0xFFB5C0CD),
                    fontSize = 12.sp,
                )
            }
        }
        androidx.compose.foundation.layout.Spacer(Modifier.padding(top = 8.dp))
        if (state.externalEditorEnabled) {
            val clipboardManager = LocalClipboardManager.current
            Box(
                Modifier.fillMaxSize()
                    .background(Color(0xFF151B23), RoundedCornerShape(6.dp))
                    .padding(20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    SelectionContainer {
                        Text(
                            "External editor activated, import project from ${state.projectPath} or disable 'external editor' checkbox",
                            color = Color(0xFFB5C0CD),
                            fontSize = 14.sp,
                            lineHeight = 21.sp,
                        )
                    }
                    Button(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(state.projectPath))
                        },
                    ) {
                        Text("Copy path")
                    }
                }
            }
        } else if (state.sourceLoaded) {
            key(state.sourcePath) {
                SourceEditor(state.source, onSourceChange)
            }
        } else {
            SelectionContainer {
                Text(state.output, color = EditorText, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun SourceEditor(source: String, onSourceChange: (String) -> Unit) {
    var text by remember { mutableStateOf(source) }
    LaunchedEffect(source) {
        text = source
    }
    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()
    val lineCount = text.count { it == '\n' } + 1

    Row(
        Modifier.fillMaxSize()
            .background(EditorBackground)
            .verticalScroll(verticalScroll)
            .horizontalScroll(horizontalScroll),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.padding(end = 14.dp), horizontalAlignment = Alignment.End) {
            repeat(lineCount) { index ->
                Text(
                    (index + 1).toString(),
                    color = androidx.compose.ui.graphics.Color(0xFF647386),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    lineHeight = 20.sp,
                )
            }
        }
        BasicTextField(
            value = text,
            onValueChange = {
                text = it
                onSourceChange(it)
            },
            modifier = Modifier.fillMaxWidth().fillMaxHeight(),
            textStyle = TextStyle(
                color = EditorText,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                lineHeight = 20.sp,
            ),
            cursorBrush = SolidColor(androidx.compose.ui.graphics.Color(0xFF8AB4F8)),
            decorationBox = { innerTextField ->
                Box(Modifier.width(1000.dp)) {
                    innerTextField()
                }
            },
        )
    }
}
