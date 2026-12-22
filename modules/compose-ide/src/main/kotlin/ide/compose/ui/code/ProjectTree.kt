package ide.compose.ui.code

import ide.compose.application.model.*
import ide.compose.ui.code.intellisense.*
import ide.compose.ui.components.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.domain.ProjectTreeNode

@Composable
internal fun ProjectTreeItem(
    node: ProjectTreeNode,
    depth: Int,
    selectedPath: String,
    expandedPaths: Set<String>,
    gameSourceDirectory: String,
    onToggle: (String) -> Unit,
    onSelect: (String) -> Unit,
    onRename: (ProjectTreeNode) -> Unit,
    onDelete: (ProjectTreeNode) -> Unit,
) {
    var contextMenuExpanded by remember(node.path) { mutableStateOf(false) }
    val expanded = node.path in expandedPaths
    val isKotlinSource = !node.isDirectory && node.path.endsWith(".kt")
    val isReadOnlyTextFile = !node.isDirectory && node.path.endsWith(".txt", ignoreCase = true)
    val isOpenableFile = isKotlinSource || isReadOnlyTextFile
    val isEditableGameEntry = node.path.startsWith("$gameSourceDirectory/") &&
        node.path != "$gameSourceDirectory/FakeGame.kt"
    val isProtectedGameDirectory = node.isDirectory && node.path == gameSourceDirectory
    val selected = !node.isDirectory && node.path == selectedPath
    val interaction = remember(node.path) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction)

    Box(
        Modifier.fillMaxWidth().pointerInput(node.path, isEditableGameEntry) {
            if (isEditableGameEntry) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                            contextMenuExpanded = true
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
            }
        },
    ) {
        val colors = studioTheme.colors
        val down = press > 0.001f
        val hoverFace = androidx.compose.ui.graphics.lerp(colors.Panel, colors.BevelLight, 0.22f)
        val background = when {
            selected && down -> colors.PressedStrong
            selected -> colors.Selection
            down -> colors.Pressed
            hovered -> hoverFace
            else -> Color.Transparent
        }
        Row(
            Modifier.fillMaxWidth()
                .height(StudioMetric.Row)
                .background(background)
                .studioPressedInset(press, colors.BevelDark, colors.BevelLight)
                .hoverable(interaction)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = {
                        when {
                            node.isDirectory -> onToggle(node.path)
                            isOpenableFile -> onSelect(node.path)
                        }
                    },
                )
                .padding(end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.width(2.dp).fillMaxHeight()
                    .background(
                        when {
                            selected -> colors.OnSelection
                            else -> Color.Transparent
                        },
                    ),
            )
            Row(
                Modifier.weight(1f).padding(start = (depth * 12 + 10).dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (node.isDirectory) {
                    StudioGlyph(
                        if (expanded) StudioGlyphKind.ChevronDown else StudioGlyphKind.ChevronRight,
                        if (selected) colors.OnSelection else colors.TextMuted,
                        Modifier.size(9.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                } else {
                    Box(
                        Modifier.size(if (isKotlinSource) 4.dp else 3.dp).background(
                            when {
                                selected -> colors.OnSelection
                                isKotlinSource -> colors.Accent
                                isOpenableFile -> colors.TextMuted
                                else -> colors.TextFaint
                            },
                        ),
                    )
                    Spacer(Modifier.width(7.dp))
                }
                Text(
                    node.name,
                    color = when {
                        selected -> colors.OnSelection
                        isKotlinSource -> colors.Accent
                        node.isDirectory || isOpenableFile -> colors.Text
                        else -> colors.TextMuted
                    },
                    fontWeight = if (isKotlinSource || (selected && isOpenableFile)) {
                        FontWeight.SemiBold
                    } else {
                        FontWeight.Normal
                    },
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        StudioContextMenu(
            expanded = contextMenuExpanded,
            onDismissRequest = { contextMenuExpanded = false },
            items = buildList {
                if (!isProtectedGameDirectory) {
                    add(
                        StudioMenuItem(
                            label = if (node.isDirectory) "Rename folder" else "Rename",
                            onClick = { onRename(node) },
                        ),
                    )
                }
                add(
                    StudioMenuItem(
                        label = "Delete",
                        onClick = { onDelete(node) },
                        enabled = !isProtectedGameDirectory,
                        danger = true,
                    ),
                )
            },
        )
    }
    if (node.isDirectory && expanded) {
        node.children.forEach { child ->
            ProjectTreeItem(
                node = child,
                depth = depth + 1,
                selectedPath = selectedPath,
                expandedPaths = expandedPaths,
                gameSourceDirectory = gameSourceDirectory,
                onToggle = onToggle,
                onSelect = onSelect,
                onRename = onRename,
                onDelete = onDelete,
            )
        }
    }
}
