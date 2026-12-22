package ide.compose.ui.shell

import ide.compose.application.controller.*
import ide.compose.ui.components.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.application.model.IdeUiState

@Composable
internal fun TitleBar(
    state: IdeUiState,
    hasUnsavedSprites: Boolean,
    onStartAnotherProject: () -> Unit,
    onOpenAnotherProject: () -> Unit,
    onExportCartridge: () -> Unit,
    onGenerateRelease: () -> Unit,
    onShowAbout: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val projectName = remember(state.projectPath) {
        state.projectPath.trimEnd('\\', '/')
            .substringAfterLast('\\')
            .substringAfterLast('/')
            .ifBlank { "Project" }
    }
    val hasChanges = state.sourceDirty || hasUnsavedSprites
    val colors = studioTheme.colors
    val aboutInteraction = remember { MutableInteractionSource() }
    val aboutHovered by aboutInteraction.collectIsHoveredAsState()
    val aboutPress = rememberStudioPressLevel(aboutInteraction)
    Row(
        Modifier.fillMaxWidth()
            .height(StudioMetric.TitleBar)
            .background(colors.TitleBar)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(8.dp)
                .studioThinRaised(colors, colors.BevelSoftLight),
        )
        Spacer(Modifier.width(7.dp))
        Text(
            "KONSOLE",
            color = colors.TitleBarText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.6.sp,
        )
        Box(
            Modifier.padding(horizontal = 9.dp)
                .width(1.dp)
                .height(13.dp)
                .background(colors.TitleBarText.copy(alpha = 0.45f)),
        )
        Text(
            projectName,
            color = colors.TitleBarText,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(10.dp))
        TopBarMenu(
            label = "File",
            enabled = !state.isBuilding,
            items = listOf(
                StudioMenuItem("Start another project", onStartAnotherProject),
                StudioMenuItem("Open another project", onOpenAnotherProject),
            ),
        )
        TopBarMenu(
            label = "Export",
            enabled = state.sourceLoaded && !state.isBuilding,
            items = listOf(
                StudioMenuItem(
                    "Export .kcart",
                    onExportCartridge,
                    enabled = state.sourceLoaded && !state.isBuilding,
                    description = "Exports a .kcart cartridge containing the compiled game, your Kotlin " +
                        "source files, spritesheet, palette, tile map, tile flags, settings, and extra " +
                        "runtime libraries. Players open or drag the .kcart onto the Konsole Runner to " +
                        "play; the Runner itself is not included.",
                ),
                StudioMenuItem("Standalone", onGenerateRelease, enabled = state.sourceLoaded && !state.isBuilding),
            ),
        )
        val aboutHoverColor = androidx.compose.ui.graphics.lerp(colors.TitleBar, colors.BevelLight, 0.24f)
        val aboutDownColor = colors.TitleBarInactive
        Text(
            "About",
            Modifier
                .background(
                    if (aboutPress > 0.001f) aboutDownColor
                    else if (aboutHovered) aboutHoverColor
                    else Color.Transparent,
                )
                .border(
                    1.dp,
                    if (aboutHovered || aboutPress > 0.001f) colors.TitleBarText.copy(alpha = 0.55f)
                    else Color.Transparent,
                )
                .studioPressedInset(aboutPress, colors.BevelDark, colors.BevelLight)
                .hoverable(aboutInteraction)
                .clickable(
                    interactionSource = aboutInteraction,
                    indication = null,
                    onClick = onShowAbout,
                )
                .padding(horizontal = 8.dp, vertical = 4.dp),
            color = colors.TitleBarText,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.width(6.dp))
        StudioSettingsButton(onClick = onOpenSettings)
        Spacer(Modifier.weight(1f))
        Text(
            if (hasChanges) "UNSAVED" else if (state.isBuilding) "WORKING" else "READY",
            color = when {
                hasChanges -> colors.SearchHighlight
                state.isBuilding -> colors.TitleBarText
                else -> colors.TitleBarTextInactive
            },
            fontSize = 10.sp,
            fontWeight = if (hasChanges || state.isBuilding) FontWeight.Bold else FontWeight.Normal,
            letterSpacing = 0.8.sp,
        )
    }
}

@Composable
internal fun TopBarMenu(
    label: String,
    enabled: Boolean,
    items: List<StudioMenuItem>,
) {
    var expanded by remember(label) { mutableStateOf(false) }
    var anchorHeight by remember(label) { mutableStateOf(0) }
    val colors = studioTheme.colors
    val interaction = remember(label) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction, enabled)
    val active = enabled && (hovered || press > 0.001f)
    val hoverColor = androidx.compose.ui.graphics.lerp(colors.TitleBar, colors.BevelLight, 0.24f)
    val background = when {
        press > 0.001f -> colors.TitleBarInactive
        hovered -> hoverColor
        else -> Color.Transparent
    }
    Box {
        Text(
            label,
            Modifier.background(background)
                .border(
                    1.dp,
                    if (active) colors.TitleBarText.copy(alpha = 0.55f) else Color.Transparent,
                )
                .studioPressedInset(press, colors.BevelDark, colors.BevelLight)
                .hoverable(interaction)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    onClick = { expanded = true },
                )
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .onSizeChanged { anchorHeight = it.height },
            color = if (enabled) colors.TitleBarText else colors.TitleBarText.copy(alpha = 0.4f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
        )
        StudioContextMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            items = items,
            popupAlignment = Alignment.TopStart,
            popupOffset = IntOffset(0, anchorHeight),
        )
    }
}
