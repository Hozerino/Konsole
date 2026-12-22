package ide.compose.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.domain.ProjectPropertiesDocument

@Composable
internal fun ProjectSettingsTab(
    document: ProjectPropertiesDocument,
    content: String,
    error: String?,
    projectNeedsUpdate: Boolean,
    forceUpdateAvailable: Boolean,
    forceUpdateError: String?,
    confirmingForceUpdate: Boolean,
    onContentChange: (String) -> Unit,
    onRequestForceUpdate: () -> Unit,
    onCancelForceUpdate: () -> Unit,
    onConfirmForceUpdate: () -> Unit,
) {
    val colors = studioTheme.colors
    StudioSectionLabel("Project update")
    Text(
        if (projectNeedsUpdate) {
            "This project was opened without updating. Update it to install this IDE's current " +
                "engine library, build script, and project metadata."
        } else {
            "Force an update to reinstall this IDE's engine library, build script, and project " +
                "metadata even when the project already reports the current release."
        },
        color = colors.TextMuted,
        fontSize = 10.sp,
        lineHeight = 15.sp,
    )
    if (forceUpdateError != null) {
        Text(
            forceUpdateError,
            color = colors.Error,
            fontSize = 10.sp,
            lineHeight = 15.sp,
        )
    }
    if (confirmingForceUpdate) {
        Column(
            Modifier.fillMaxWidth()
                .studioRaisedBevel(
                    background = colors.Panel,
                    colors = colors,
                    outline = colors.Warning,
                )
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                "Update this project now?",
                color = colors.Text,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "The current engine library and build script are installed, project metadata is " +
                    "updated, and missing configuration files are created. Game source code and " +
                    "existing art assets are kept. No build is started.",
                color = colors.TextMuted,
                fontSize = 10.sp,
                lineHeight = 15.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StudioButton(
                    "Update project",
                    onClick = onConfirmForceUpdate,
                    variant = StudioButtonVariant.Primary,
                    compact = true,
                )
                StudioButton(
                    "Back",
                    onClick = onCancelForceUpdate,
                    variant = StudioButtonVariant.Ghost,
                    compact = true,
                )
            }
        }
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StudioButton(
                "Force update project",
                onClick = onRequestForceUpdate,
                enabled = forceUpdateAvailable && content == document.content,
                compact = true,
            )
            if (content != document.content) {
                Text(
                    "Apply or reset property edits before updating.",
                    color = colors.Warning,
                    fontSize = 10.sp,
                    lineHeight = 15.sp,
                )
            }
        }
    }
    StudioDivider()
    StudioSectionLabel("Project settings")
    Text(
        "Shows the project's konsole.properties file. Changes are written when you click Apply.",
        color = colors.TextMuted,
        fontSize = 10.sp,
        lineHeight = 15.sp,
    )
    Row(
        Modifier.fillMaxWidth()
            .studioSunkenBevel(colors.Panel, colors)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            document.path,
            Modifier.weight(1f),
            color = colors.Text,
            fontFamily = studioTheme.type.mono,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            if (document.exists) "FILE" else "NEW FILE",
            color = if (document.exists) colors.TextFaint else colors.Warning,
            fontSize = 8.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
        )
    }
    Box(
        Modifier.fillMaxWidth()
            .height(220.dp)
            .studioSunkenBevel(
                background = colors.InputBackground,
                colors = colors,
                accent = if (error != null) colors.Error else null,
            )
            .padding(6.dp),
    ) {
        BasicTextField(
            value = content,
            onValueChange = onContentChange,
            textStyle = TextStyle(
                color = colors.Text,
                fontFamily = studioTheme.type.mono,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            ),
            cursorBrush = SolidColor(colors.Accent),
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        )
    }
    if (error != null) {
        Text(
            error,
            color = colors.Error,
            fontSize = 10.sp,
            lineHeight = 15.sp,
        )
    }
    Text(
        "Properties use key=value lines. screen.width, screen.height, tilemap.width, and " +
            "tilemap.height control the game window and tile map size.",
        color = colors.TextMuted,
        fontSize = 10.sp,
        lineHeight = 15.sp,
    )
}
