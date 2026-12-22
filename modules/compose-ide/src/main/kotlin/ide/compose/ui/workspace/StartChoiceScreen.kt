package ide.compose.ui.workspace

import ide.compose.ui.components.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.domain.RecentProject

@Composable
internal fun StartChoiceScreen(
    modifier: Modifier,
    releaseVersion: String,
    recentProjects: List<RecentProject>,
    onCreate: () -> Unit,
    onOpen: () -> Unit,
    onOpenRecent: (String) -> Unit,
    errorMessage: String?,
    onOpenSettings: () -> Unit,
) {
    val colors = studioTheme.colors
    Column(
        modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Column(
            Modifier.widthIn(max = 760.dp)
                .fillMaxWidth()
                .studioRaisedBevel(colors.Window, colors, outline = colors.BorderStrong)
                .padding(3.dp),
        ) {
            Row(
                Modifier.fillMaxWidth()
                    .height(28.dp)
                    .background(colors.TitleBar)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(8.dp).studioThinRaised(colors, colors.BevelSoftLight))
                Spacer(Modifier.width(7.dp))
                Text(
                    "KONSOLE",
                    color = colors.TitleBarText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.8.sp,
                )
                Spacer(Modifier.weight(1f))
                StudioSettingsButton(onClick = onOpenSettings)
                Spacer(Modifier.width(8.dp))
                Text(
                    versionLabel(releaseVersion),
                    color = colors.TitleBarTextInactive,
                    fontFamily = studioTheme.type.mono,
                    fontSize = 11.sp,
                    letterSpacing = 0.4.sp,
                )
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "What would you like to do?",
                    Modifier.padding(bottom = 14.dp),
                    color = colors.Text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StudioButton(
                        "Create a project",
                        onClick = onCreate,
                        variant = StudioButtonVariant.Primary,
                        modifier = Modifier.width(190.dp),
                    )
                    StudioButton(
                        "Open an existing project",
                        onClick = onOpen,
                        variant = StudioButtonVariant.Secondary,
                        modifier = Modifier.width(220.dp),
                    )
                }
                errorMessage?.let {
                    Text(
                        it,
                        Modifier.padding(top = 12.dp).widthIn(max = 720.dp),
                        color = colors.Error,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                    )
                }
                if (recentProjects.isNotEmpty()) {
                    RecentProjectsList(
                        projects = recentProjects,
                        onOpen = onOpenRecent,
                        modifier = Modifier.padding(top = 18.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun RecentProjectsList(
    projects: List<RecentProject>,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = studioTheme.colors
    Column(
        modifier.widthIn(max = 720.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            "RECENT PROJECTS",
            Modifier.padding(start = 1.dp),
            color = colors.Text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
        )
        Column(
            Modifier.fillMaxWidth()
                .studioSunkenBevel(colors.InputBackground, colors)
                .padding(3.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            projects.forEach { project ->
                val interaction = remember(project.path) { MutableInteractionSource() }
                val hovered by interaction.collectIsHoveredAsState()
                val press = rememberStudioPressLevel(interaction)
                val active = hovered || press > 0.001f
                val rowBackground = when {
                    press > 0.001f -> colors.PressedStrong
                    hovered -> colors.Selection
                    else -> Color.Transparent
                }
                Column(
                    Modifier.fillMaxWidth()
                        .background(rowBackground)
                        .studioPressedInset(press, colors.BevelDark, colors.BevelLight)
                        .hoverable(interaction)
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            onClick = { onOpen(project.path) },
                        )
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            project.name,
                            Modifier.weight(1f),
                            color = if (active) colors.OnSelection else colors.Text,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            versionLabel(project.version),
                            color = if (active) colors.OnSelection.copy(alpha = 0.85f) else colors.TextMuted,
                            fontFamily = studioTheme.type.mono,
                            fontSize = 11.sp,
                            maxLines = 1,
                        )
                    }
                    Text(
                        project.path,
                        color = if (active) colors.OnSelection.copy(alpha = 0.85f) else colors.TextMuted,
                        fontFamily = studioTheme.type.mono,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

internal fun versionLabel(version: String): String = when {
    version.isBlank() || version == "—" -> "—"
    version.startsWith("v", ignoreCase = true) -> version
    else -> "v$version"
}
