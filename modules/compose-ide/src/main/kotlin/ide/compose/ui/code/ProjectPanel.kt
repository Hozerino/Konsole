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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.application.model.IdeUiState
import ide.compose.domain.ProjectAsset
import ide.compose.domain.ProjectAssetKind
import ide.compose.domain.ProjectTreeNode

@Composable
internal fun ProjectPanel(
    state: IdeUiState,
    expandedPaths: Set<String>,
    gameSourceDirectory: String,
    onToggle: (String) -> Unit,
    onSelect: (String) -> Unit,
    onCreate: () -> Unit,
    onRename: (ProjectTreeNode) -> Unit,
    onDelete: (ProjectTreeNode) -> Unit,
    onAssetOpen: (ProjectAsset) -> Unit,
    modifier: Modifier,
) {
    val colors = studioTheme.colors
    Column(modifier.background(colors.Panel)) {
        Row(
            Modifier.fillMaxWidth()
                .height(StudioMetric.SectionHeader)
                .background(colors.Window)
                .studioHorizontalGroove(colors)
                .padding(start = 9.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "PROJECT",
                Modifier.weight(1f),
                color = colors.Text,
                fontSize = 10.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                letterSpacing = 0.8.sp,
            )
            StudioIconButton(
                onClick = onCreate,
                size = 20.dp,
                contentColor = colors.Text,
            ) { color ->
                StudioGlyph(StudioGlyphKind.Plus, color, Modifier.size(10.dp))
            }
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 8.dp),
        ) {
            ProjectSectionLabel("Game code", Modifier.padding(start = 10.dp, end = 8.dp, top = 9.dp, bottom = 4.dp))
            if (state.projectTree.isEmpty()) {
                ProjectEmptyRow("No game code yet")
            } else {
                state.projectTree.forEach { node ->
                    ProjectTreeItem(
                        node = node,
                        depth = 0,
                        selectedPath = state.activeSourceFile,
                        expandedPaths = expandedPaths,
                        gameSourceDirectory = gameSourceDirectory,
                        onToggle = onToggle,
                        onSelect = onSelect,
                        onRename = onRename,
                        onDelete = onDelete,
                    )
                }
            }

            ProjectSectionLabel(
                "Assets",
                Modifier.padding(start = 10.dp, end = 8.dp, top = 14.dp, bottom = 4.dp),
            )
            if (state.projectAssets.isEmpty()) {
                ProjectEmptyRow("No asset files")
            } else {
                state.projectAssets.forEach { asset ->
                    ProjectAssetItem(asset = asset, onOpen = { onAssetOpen(asset) })
                }
            }
        }
    }
}

@Composable
internal fun ProjectSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier,
        color = studioTheme.colors.TextMuted,
        fontSize = 10.sp,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        letterSpacing = 0.8.sp,
    )
}

@Composable
internal fun ProjectEmptyRow(text: String) {
    Text(
        text,
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
        color = studioTheme.colors.TextMuted,
        fontSize = 10.sp,
    )
}

internal fun expandedAncestors(nodes: List<ProjectTreeNode>, targetPath: String): Set<String> {
    if (targetPath.isBlank()) return emptySet()
    val ancestors = linkedSetOf<String>()
    fun visit(node: ProjectTreeNode, trail: List<String>): Boolean {
        if (!node.isDirectory) return node.path == targetPath
        val nextTrail = trail + node.path
        if (node.children.any { visit(it, nextTrail) }) {
            ancestors.addAll(nextTrail)
            return true
        }
        return false
    }
    nodes.forEach { visit(it, emptyList()) }
    return ancestors
}

@Composable
internal fun ProjectAssetItem(asset: ProjectAsset, onOpen: () -> Unit) {
    val colors = studioTheme.colors
    val interaction = remember(asset.path) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction)
    val down = press > 0.001f
    val hoverFace = androidx.compose.ui.graphics.lerp(colors.Panel, colors.BevelLight, 0.22f)
    val background = when {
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
                onClick = onOpen,
            )
            .padding(start = 10.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(4.dp).background(
                when (asset.kind) {
                    ProjectAssetKind.SPRITESHEET -> colors.Accent
                    ProjectAssetKind.TILEMAP -> colors.Info
                    ProjectAssetKind.TILEFLAGS -> colors.Success
                    ProjectAssetKind.PALETTE -> colors.TextMuted
                    ProjectAssetKind.PROPERTIES -> colors.TextFaint
                },
            ),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            asset.name,
            color = colors.Text,
            fontFamily = studioTheme.type.mono,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
