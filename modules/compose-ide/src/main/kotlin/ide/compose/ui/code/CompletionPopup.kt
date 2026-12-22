package ide.compose.ui.code

import ide.compose.application.model.*
import ide.compose.ui.code.intellisense.*
import ide.compose.ui.components.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
internal fun CompletionPopup(
    editorColors: StudioColors,
    completions: List<KotlinCompletion>,
    selectedCompletion: Int,
    completionContext: CompletionContext,
    receiverInfo: ReceiverTypeInfo?,
    selectedItem: KotlinCompletion,
    gutterWidth: Int,
    cursorRect: Rect,
    onAccept: (KotlinCompletion) -> Unit,
) {
            val selectedItem = completions[selectedCompletion]
            val completionListState = rememberLazyListState()
            val headerCount = if (completionContext.afterDot && receiverInfo != null) 1 else 0
            LaunchedEffect(
                selectedCompletion,
                completions.size,
                completionContext.afterDot,
                receiverInfo?.typeName,
            ) {
                val itemIndex = selectedCompletion + headerCount
                val layout = completionListState.layoutInfo
                val item = layout.visibleItemsInfo.firstOrNull { it.index == itemIndex }
                val fullyVisible = item != null &&
                    item.offset >= layout.viewportStartOffset &&
                    item.offset + item.size <= layout.viewportEndOffset
                if (!fullyVisible) {
                    completionListState.animateScrollToItem(itemIndex)
                }
            }
            LazyColumn(
                state = completionListState,
                modifier = Modifier.offset {
                    IntOffset(
                        x = gutterWidth +
                            (1.dp + 12.dp).roundToPx() +
                            cursorRect.left.roundToInt(),
                        y = 7.dp.roundToPx() + cursorRect.bottom.roundToInt(),
                    )
                }
                    .width(330.dp)
                    .heightIn(max = 240.dp)
                    .studioRaisedBevel(
                        background = editorColors.Panel,
                        colors = editorColors,
                        outline = editorColors.BorderStrong,
                    ),
                contentPadding = PaddingValues(4.dp),
            ) {
                if (completionContext.afterDot && receiverInfo != null) {
                    item(key = "receiver") {
                        Column(
                            Modifier.fillMaxWidth()
                                .padding(horizontal = 7.dp, vertical = 5.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                "Members of ${receiverInfo.typeName}",
                                color = editorColors.Text,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "Type inferred from ${receiverInfo.reason}.",
                                color = editorColors.TextMuted,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                            )
                            if (receiverInfo.alternatives.isNotEmpty()) {
                                Text(
                                    "Other guesses: " +
                                        receiverInfo.alternatives.joinToString("; "),
                                    color = editorColors.TextMuted,
                                    fontSize = 10.sp,
                                    lineHeight = 13.sp,
                                )
                            }
                        }
                    }
                }
                itemsIndexed(
                    items = completions,
                    key = { _, completion -> "completion:${completion.label}" },
                ) { index, completion ->
                    val interaction = remember(completion.label) { MutableInteractionSource() }
                    val hovered by interaction.collectIsHoveredAsState()
                    val press = rememberStudioPressLevel(interaction)
                    val selectedRow = index == selectedCompletion
                    val down = press > 0.001f
                    val hoverFace = androidx.compose.ui.graphics.lerp(
                        editorColors.Panel,
                        editorColors.BevelLight,
                        0.22f,
                    )
                    val background = when {
                        selectedRow && down -> editorColors.PressedStrong
                        selectedRow -> editorColors.Selection
                        down -> editorColors.Pressed
                        hovered -> hoverFace
                        else -> Color.Transparent
                    }
                    Row(
                        Modifier.fillMaxWidth()
                            .background(background)
                            .studioPressedInset(press, editorColors.BevelDark, editorColors.BevelLight)
                            .hoverable(interaction)
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                onClick = { onAccept(completion) },
                            )
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CompletionOriginIcon(completion.origin, onSelection = selectedRow)
                        Text(
                            completion.label,
                            modifier = Modifier.weight(1f, fill = false),
                            color = if (selectedRow) editorColors.OnSelection else editorColors.Text,
                            fontFamily = studioTheme.type.mono,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val detail = completion.compactDetail()
                        if (detail.isNotBlank()) {
                            Text(
                                detail,
                                modifier = Modifier.weight(1f),
                                color = if (selectedRow) {
                                    editorColors.OnSelection.copy(alpha = 0.85f)
                                } else {
                                    editorColors.TextMuted
                                },
                                fontFamily = studioTheme.type.mono,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.End,
                            )
                        }
                    }
                }
                if (selectedItem.description.isNotBlank() || selectedItem.example.isNotBlank()) {
                    item(key = "documentation") {
                        Column(
                            Modifier.fillMaxWidth()
                                .padding(horizontal = 7.dp, vertical = 5.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Box(
                                Modifier.fillMaxWidth()
                                    .height(2.dp)
                                    .studioHorizontalGroove(editorColors),
                            )
                            if (selectedItem.description.isNotBlank()) {
                                Text(
                                    selectedItem.description,
                                    color = editorColors.Text,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                )
                            }
                            if (selectedItem.example.isNotBlank()) {
                                Text(
                                    selectedItem.example,
                                    color = editorColors.Accent,
                                    fontFamily = studioTheme.type.mono,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                )
                            }
                        }
                    }
                }
            }
}
