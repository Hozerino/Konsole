package ide.compose.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal enum class StudioButtonVariant { Primary, Secondary, Ghost, Danger }

/**
 * Classic K98 push button: gray bevel, black default outline for primary
 * actions, inverted bevel and a one-pixel content nudge while held.
 */
@Composable
internal fun StudioButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    variant: StudioButtonVariant = StudioButtonVariant.Secondary,
    compact: Boolean = false,
    leading: (@Composable (Color) -> Unit)? = null,
) {
    val colors = studioTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction, enabled)
    val down = enabled && press > 0.001f
    val height = if (compact) StudioMetric.ControlSmall else StudioMetric.Control
    val contentColor = when {
        !enabled -> colors.TextFaint
        variant == StudioButtonVariant.Danger -> colors.Error
        down -> colors.Text
        hovered -> colors.Text
        else -> colors.Text
    }
    val restingFace = when {
        hovered && enabled -> lerp(colors.Panel, colors.BevelLight, 0.22f)
        else -> colors.Panel
    }
    val surfaceModifier = when {
        down -> Modifier.studioSunkenBevel(colors.Pressed, colors)
        variant == StudioButtonVariant.Ghost && !hovered && enabled -> Modifier
        else -> Modifier.studioRaisedBevel(
            background = restingFace,
            colors = colors,
            enabled = enabled,
            outline = if (variant == StudioButtonVariant.Primary && enabled) colors.BorderStrong else null,
        )
    }

    Box(
        modifier
            .height(height)
            .then(surfaceModifier)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = if (compact) 8.dp else 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.offset(
                x = if (down) 1.dp else 0.dp,
                y = if (down) 1.dp else 0.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (leading != null) {
                leading(contentColor)
                Spacer(Modifier.width(6.dp))
            }
            Text(
                text,
                color = contentColor,
                fontFamily = studioTheme.type.ui,
                fontSize = 11.sp,
                fontWeight = if (variant == StudioButtonVariant.Primary) FontWeight.Bold else FontWeight.Normal,
                letterSpacing = 0.1.sp,
                maxLines = 1,
            )
        }
    }
}

/** Classic beveled gear plus label used by top chrome to open Settings. */
@Composable
internal fun StudioSettingsButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    StudioButton(
        text = "Settings",
        onClick = onClick,
        modifier = modifier,
        compact = true,
        leading = { color ->
            StudioGlyph(StudioGlyphKind.Gear, color, Modifier.size(12.dp))
        },
    )
}

/** Square icon control used by toolbars, inspectors, and tab strips. */
@Composable
internal fun StudioIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selected: Boolean = false,
    size: Dp = StudioMetric.ControlSmall,
    contentColor: Color? = null,
    content: @Composable (Color) -> Unit,
) {
    val colors = studioTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction, enabled)
    val down = enabled && press > 0.001f
    val color = contentColor ?: when {
        !enabled -> colors.TextFaint.copy(alpha = 0.55f)
        selected -> colors.OnSelection
        else -> colors.Text
    }
    val surfaceModifier = when {
        selected && down -> Modifier.studioSunkenBevel(colors.PressedStrong, colors)
        selected -> Modifier.studioRaisedBevel(
            background = colors.Selection,
            colors = colors,
            outline = colors.SelectionBorder,
        )
        down -> Modifier.studioSunkenBevel(colors.Pressed, colors)
        hovered && enabled -> Modifier.studioRaisedBevel(
            background = lerp(colors.Panel, colors.BevelLight, 0.22f),
            colors = colors,
        )
        else -> Modifier
    }
    Box(
        modifier
            .size(size)
            .then(surfaceModifier)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.offset(
                x = if (down && !selected) 1.dp else 0.dp,
                y = if (down && !selected) 1.dp else 0.dp,
            ),
        ) {
            content(color)
        }
    }
}
