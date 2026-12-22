package ide.compose.ui.shell

import ide.compose.application.controller.*
import ide.compose.ui.components.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.application.model.IdeUiState
import ide.compose.application.model.ProjectBuildStatus

@Composable
internal fun BuildOutput(
    state: IdeUiState,
    height: androidx.compose.ui.unit.Dp,
    hasUnsavedSprites: Boolean,
) {
    val colors = studioTheme.colors
    val outputScroll = rememberScrollState()
    LaunchedEffect(state.output, outputScroll.maxValue) {
        if (outputScroll.maxValue > 0) {
            outputScroll.scrollTo(outputScroll.maxValue)
        }
    }
    Column(
        Modifier.fillMaxWidth()
            .height(height)
            .background(colors.Window),
    ) {
        Row(
            Modifier.fillMaxWidth()
                .height(StudioMetric.SectionHeader)
                .background(colors.Panel)
                .drawBehind {
                    val t = 1.dp.toPx().coerceAtLeast(1f)
                    drawRect(colors.BevelShadow, Offset(0f, size.height - t), Size(size.width, t))
                    drawRect(colors.BevelLight, Offset(0f, size.height - t * 2f), Size(size.width, t))
                }
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "BUILD OUTPUT",
                Modifier.weight(1f),
                color = colors.Text,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
            )
            Text(
                "Build status: ${buildStatusLabel(effectiveBuildStatus(state, hasUnsavedSprites))}",
                color = buildStatusColor(effectiveBuildStatus(state, hasUnsavedSprites)),
                fontFamily = studioTheme.type.mono,
                fontSize = 11.sp,
                letterSpacing = 0.3.sp,
            )
        }
        Box(
            Modifier.fillMaxWidth()
                .weight(1f)
                .padding(start = 4.dp, end = 4.dp, bottom = 4.dp),
        ) {
            SelectionContainer(
                Modifier.fillMaxSize()
                    .studioSunkenBevel(colors.EditorBackground, colors)
                    .verticalScroll(outputScroll)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Text(
                    state.output.ifEmpty {
                        "No build output yet. Run the project or generate a release to see Gradle messages here."
                    },
                    color = if (state.output.isEmpty()) colors.TextFaint else colors.Text,
                    fontFamily = studioTheme.type.mono,
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                )
            }
        }
    }
}

internal fun effectiveBuildStatus(state: IdeUiState, hasUnsavedSprites: Boolean): ProjectBuildStatus = when {
    state.gameStatus == "Running" ->
        if (state.sourceDirty || hasUnsavedSprites) ProjectBuildStatus.PENDING_CHANGES
        else ProjectBuildStatus.COMPILED
    state.buildStatus == ProjectBuildStatus.COMPILING -> ProjectBuildStatus.COMPILING
    state.sourceDirty || hasUnsavedSprites -> ProjectBuildStatus.PENDING_CHANGES
    else -> state.buildStatus
}

internal fun buildStatusLabel(status: ProjectBuildStatus): String = when (status) {
    ProjectBuildStatus.PENDING_CHANGES -> "pending changes"
    ProjectBuildStatus.COMPILING -> "compiling"
    ProjectBuildStatus.COMPILED -> "compiled"
    ProjectBuildStatus.FAILED -> "failed"
}

@Composable
internal fun buildStatusColor(status: ProjectBuildStatus): Color = when (status) {
    ProjectBuildStatus.PENDING_CHANGES -> studioTheme.colors.Warning
    ProjectBuildStatus.COMPILING -> studioTheme.colors.Info
    ProjectBuildStatus.COMPILED -> studioTheme.colors.Success
    ProjectBuildStatus.FAILED -> studioTheme.colors.Error
}

@Composable
internal fun StatusBar(state: IdeUiState, caretLine: Int, caretColumn: Int) {
    val colors = studioTheme.colors
    Row(
        Modifier.fillMaxWidth()
            .height(StudioMetric.StatusBar)
            .background(colors.Window)
            .drawBehind {
                val t = 1.dp.toPx().coerceAtLeast(1f)
                drawRect(colors.BevelLight, Offset.Zero, Size(size.width, t))
                drawRect(colors.BevelShadow, Offset(0f, t), Size(size.width, t))
            }
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Box(
            Modifier.weight(1f)
                .fillMaxHeight()
                .studioThinSunken(colors)
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                state.projectPath.ifBlank { state.status },
                color = colors.TextMuted,
                fontFamily = studioTheme.type.mono,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier.fillMaxHeight()
                .studioThinSunken(colors)
                .padding(horizontal = 7.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                if (state.sourceLoaded) "Ln $caretLine, Col $caretColumn" else "Ln —, Col —",
                color = colors.TextMuted,
                fontFamily = studioTheme.type.mono,
                fontSize = 11.sp,
                letterSpacing = 0.2.sp,
            )
        }
    }
}
