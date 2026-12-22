package ide.compose.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/** Square modal used for file operations and close prompts. */
@Composable
internal fun StudioDialog(
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 420.dp,
    actions: @Composable RowScope.() -> Unit,
    body: @Composable ColumnScope.() -> Unit,
) {
    val colors = studioTheme.colors
    Dialog(onDismissRequest = onDismissRequest) {
        Column(
            modifier
                .width(width)
                .studioRaisedBevel(colors.Panel, colors, outline = colors.BorderStrong)
                .padding(3.dp),
        ) {
            Row(
                Modifier.fillMaxWidth()
                    .height(26.dp)
                    .background(colors.TitleBar)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title,
                    color = colors.TitleBarText,
                    fontFamily = studioTheme.type.ui,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Column(
                Modifier.fillMaxWidth().padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { body() }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
        }
    }
}

/** Small bold label used to title sections without visual weight. */
@Composable
internal fun StudioSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = studioTheme.colors
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text.uppercase(),
            Modifier.weight(1f),
            color = colors.Text,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
        )
        trailing?.invoke()
    }
}

/** Two-or-more quiet buttons used inside inspectors and side panels. */
@Composable
internal fun StudioSegmentedControl(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = studioTheme.colors
    Row(
        modifier.fillMaxWidth()
            .height(StudioMetric.ControlSmall)
            .background(colors.Panel)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val interaction = remember(label) { MutableInteractionSource() }
            val hovered by interaction.collectIsHoveredAsState()
            val press = rememberStudioPressLevel(interaction)
            val down = press > 0.001f
            val surfaceModifier = when {
                selected && down -> Modifier.studioSunkenBevel(colors.PressedStrong, colors)
                selected -> Modifier.studioRaisedBevel(
                    background = colors.Selection,
                    colors = colors,
                    outline = colors.SelectionBorder,
                )
                down -> Modifier.studioSunkenBevel(colors.Pressed, colors)
                hovered -> Modifier.studioRaisedBevel(
                    background = lerp(colors.Panel, colors.BevelLight, 0.22f),
                    colors = colors,
                )
                else -> Modifier.studioRaisedBevel(colors.PanelRaised, colors)
            }
            Box(
                Modifier.weight(1f)
                    .fillMaxHeight()
                    .then(surfaceModifier)
                    .hoverable(interaction)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = { onSelect(index) },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label.uppercase(),
                    color = when {
                        selected -> colors.OnSelection
                        else -> colors.Text
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp,
                )
            }
        }
    }
}
