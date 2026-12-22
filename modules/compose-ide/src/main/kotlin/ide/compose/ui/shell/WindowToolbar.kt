package ide.compose.ui.shell

import ide.compose.application.controller.*
import ide.compose.ui.components.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import ide.compose.application.model.IdeScreen
import ide.compose.application.model.IdeUiState
import ide.compose.application.model.ProjectBuildStatus
import java.awt.Cursor
import kotlin.math.roundToInt

@Composable
internal fun Toolbar(
    state: IdeUiState,
    hasUnsavedSprites: Boolean,
    onSave: () -> Unit,
    onRun: () -> Unit,
    onStop: () -> Unit,
    onOpenProjectFolder: () -> Unit,
) {
    val colors = studioTheme.colors
    Row(
        Modifier.fillMaxWidth()
            .height(StudioMetric.Toolbar)
            .background(colors.Panel)
            .drawBehind {
                val t = 1.dp.toPx().coerceAtLeast(1f)
                drawRect(colors.BevelLight, Offset.Zero, Size(size.width, t))
                drawRect(colors.BevelShadow, Offset(0f, size.height - t), Size(size.width, t))
            }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        StudioButton(
            "Save",
            onClick = onSave,
            enabled = !state.isBuilding &&
                ((state.sourceLoaded && state.sourceDirty) || hasUnsavedSprites),
            compact = true,
            leading = { color -> StudioGlyph(StudioGlyphKind.Save, color, Modifier.size(11.dp)) },
        )
        ToolbarSeparator()
        StudioButton(
            when {
                state.runQueued -> "Queued…"
                !state.isBuilding || state.isProjectBuild -> "Run"
                state.gameStatus in setOf("Starting", "Running", "Stopping") -> "Running…"
                else -> "Building…"
            },
            onClick = onRun,
            enabled = state.sourceLoaded && (!state.isBuilding || state.isProjectBuild),
            variant = StudioButtonVariant.Primary,
            compact = true,
            leading = { color -> StudioGlyph(StudioGlyphKind.Play, color, Modifier.size(10.dp)) },
        )
        StudioButton(
            "Stop",
            onClick = onStop,
            enabled = state.isBuilding,
            compact = true,
            leading = { color -> StudioGlyph(StudioGlyphKind.Stop, color, Modifier.size(9.dp)) },
        )
        ToolbarSeparator()
        val currentBuildStatus = effectiveBuildStatus(state, hasUnsavedSprites)
        ToolbarStatusGear(
            label = "BUILD",
            description = when (currentBuildStatus) {
                ProjectBuildStatus.PENDING_CHANGES -> "Build: pending changes"
                ProjectBuildStatus.COMPILING -> "Build: compiling"
                ProjectBuildStatus.COMPILED -> "Build: compiled"
                ProjectBuildStatus.FAILED -> "Build: failed"
            },
            color = when (currentBuildStatus) {
                ProjectBuildStatus.PENDING_CHANGES -> studioTheme.colors.Warning
                ProjectBuildStatus.COMPILING -> studioTheme.colors.StatusBuilding
                ProjectBuildStatus.COMPILED -> studioTheme.colors.StatusRunning
                ProjectBuildStatus.FAILED -> studioTheme.colors.StatusCrashed
            },
            spinning = currentBuildStatus == ProjectBuildStatus.COMPILING,
        )
        Spacer(Modifier.width(2.dp))
        ToolbarStatusGear(
            label = "RUNNER",
            description = "Game ${state.gameStatus.lowercase()}",
            color = when (state.gameStatus) {
                "Running" -> studioTheme.colors.StatusRunning
                "Starting" -> studioTheme.colors.StatusBuilding
                "Stopping" -> studioTheme.colors.Warning
                "Failed" -> studioTheme.colors.StatusCrashed
                else -> studioTheme.colors.TextFaint
            },
            spinning = state.gameStatus == "Starting" || state.gameStatus == "Running",
        )
        ToolbarSeparator()
        StudioButton(
            "Explorer",
            onClick = onOpenProjectFolder,
            compact = true,
            leading = { color -> StudioGlyph(StudioGlyphKind.Folder, color, Modifier.size(11.dp)) },
        )
    }
}

@Composable
internal fun ToolbarStatusGear(
    label: String,
    description: String,
    color: Color,
    spinning: Boolean = false,
) {
    var pointer by remember { mutableStateOf<Offset?>(null) }
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(spinning) {
        if (spinning) {
            rotation.snapTo(0f)
            rotation.animateTo(
                360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 900, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart,
                ),
            )
        } else {
            rotation.snapTo(0f)
        }
    }
    Box(
        Modifier.height(24.dp)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        when (event.type) {
                            PointerEventType.Enter, PointerEventType.Move -> {
                                event.changes.lastOrNull()?.let { pointer = it.position }
                            }
                            PointerEventType.Exit -> pointer = null
                        }
                    }
                }
            }
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            StudioGlyph(
                StudioGlyphKind.Gear,
                color,
                Modifier.size(15.dp).graphicsLayer { rotationZ = rotation.value },
            )
            Text(
                label,
                color = if (pointer != null) studioTheme.colors.Text else studioTheme.colors.TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                maxLines = 1,
            )
        }
        pointer?.let { cursor ->
            val offsetDp = with(LocalDensity.current) { 12.dp.roundToPx() }
            Popup(
                alignment = Alignment.TopStart,
                offset = IntOffset(
                    (cursor.x + offsetDp).roundToInt(),
                    (cursor.y + offsetDp).roundToInt(),
                ),
                onDismissRequest = {},
                properties = PopupProperties(focusable = false),
            ) {
                Text(
                    description,
                    Modifier.studioRaisedBevel(
                        background = studioTheme.colors.Panel,
                        colors = studioTheme.colors,
                        outline = studioTheme.colors.BorderStrong,
                    ).padding(horizontal = 9.dp, vertical = 5.dp),
                    color = studioTheme.colors.Text,
                    fontFamily = studioTheme.type.mono,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
internal fun ToolbarSeparator() {
    val colors = studioTheme.colors
    Box(
        Modifier.padding(horizontal = 3.dp)
            .width(2.dp)
            .height(18.dp)
            .drawBehind {
                val t = 1.dp.toPx().coerceAtLeast(1f)
                drawRect(colors.BevelShadow, Offset.Zero, Size(t, size.height))
                drawRect(colors.BevelLight, Offset(t, 0f), Size(t, size.height))
            },
    )
}

@Composable
internal fun ScreenTabs(state: IdeUiState, onSelect: (IdeScreen) -> Unit) {
    val colors = studioTheme.colors
    Row(
        Modifier.fillMaxWidth()
            .height(StudioMetric.TabStrip)
            .background(colors.Window)
            .bottomRule(colors.BevelShadow)
            .padding(start = 6.dp, top = 3.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        IdeScreen.entries.forEach { screen ->
            val selected = state.screen == screen
            val interaction = remember(screen) { MutableInteractionSource() }
            val hovered by interaction.collectIsHoveredAsState()
            val press = rememberStudioPressLevel(interaction)
            val hoverFace = androidx.compose.ui.graphics.lerp(colors.Panel, colors.BevelLight, 0.22f)
            val surfaceModifier = when {
                selected && press > 0.001f -> Modifier.studioSunkenBevel(colors.Pressed, colors)
                selected -> Modifier.studioRaisedBevel(colors.Panel, colors)
                press > 0.001f -> Modifier.studioSunkenBevel(colors.Pressed, colors)
                hovered -> Modifier.studioRaisedBevel(hoverFace, colors)
                else -> Modifier
            }
            Box(
                Modifier.fillMaxHeight()
                    .then(surfaceModifier)
                    .hoverable(interaction)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = { onSelect(screen) },
                    )
                    .padding(horizontal = 17.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    screen.label.uppercase(),
                    color = if (selected || hovered || press > 0.001f) colors.Text else colors.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    letterSpacing = 0.9.sp,
                )
            }
        }
    }
}

@Composable
internal fun ResizeGutter(onDrag: (Float) -> Unit) {
    val colors = studioTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    Box(
        Modifier.fillMaxWidth()
            .height(6.dp)
            .background(colors.Window)
            .drawBehind {
                val t = 1.dp.toPx().coerceAtLeast(1f)
                drawRect(colors.BevelLight, Offset.Zero, Size(size.width, t))
                drawRect(colors.BevelShadow, Offset(0f, size.height - t), Size(size.width, t))
                if (hovered) {
                    drawRect(
                        colors.Accent,
                        Offset(0f, size.height / 2f - t / 2f),
                        Size(size.width, t),
                    )
                }
            }
            .pointerHoverIcon(
                PointerIcon(Cursor.getPredefinedCursor(Cursor.N_RESIZE_CURSOR)),
            )
            .hoverable(interaction)
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState(onDrag),
            ),
    )
}
