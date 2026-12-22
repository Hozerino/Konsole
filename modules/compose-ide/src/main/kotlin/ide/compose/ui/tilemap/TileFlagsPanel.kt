package ide.compose.ui.tilemap

import ide.compose.application.model.*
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.application.model.TileMapEditorModel
import ide.compose.application.model.TileMapEditorState

/**
 * Flag inspector for the tile selected in the Map screen's tile picker.
 *
 * Flags belong to whole 8x8 spritesheet tiles, not to individual map cells, so
 * every map cell that uses a tile shares that tile's flags. The panel keeps the
 * tile context, the toggle list, and the rename form in one quiet surface; the
 * global primary action stays reserved for running the game.
 */
@Composable
internal fun TileFlagsContent(
    editor: TileMapEditorModel,
    state: TileMapEditorState,
    tileIndex: Int,
    modifier: Modifier = Modifier,
) {
    val validTile = tileIndex >= 0
    val enabled = if (validTile) state.tileFlags[tileIndex].orEmpty() else emptySet()
    var creating by remember(editor) { mutableStateOf(false) }
    var editingFlag by remember(editor) { mutableStateOf<String?>(null) }
    var deleteTarget by remember(editor) { mutableStateOf<String?>(null) }

    val colors = studioTheme.colors
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "TILE FLAGS",
                color = colors.Text,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
            )
            Spacer(Modifier.width(7.dp))
            Text(
                state.flagNames.size.toString().padStart(2, '0'),
                color = colors.Accent,
                fontFamily = studioTheme.type.mono,
                fontSize = 12.sp,
            )
            Spacer(Modifier.weight(1f))
            if (!creating) {
                StudioButton(
                    "New flag",
                    onClick = {
                        creating = true
                        editingFlag = null
                    },
                    enabled = validTile,
                    compact = true,
                    variant = StudioButtonVariant.Secondary,
                    leading = { color -> StudioGlyph(StudioGlyphKind.Plus, color, Modifier.size(9.dp)) },
                )
            }
        }

        when {
            !validTile -> Text(
                "Select a paint tile to toggle its flags.",
                color = colors.TextMuted,
                fontSize = 11.sp,
            )
            state.flagNames.isNotEmpty() -> Text(
                "${enabled.size} of ${state.flagNames.size} enabled on this tile",
                color = colors.TextMuted,
                fontSize = 11.sp,
            )
        }

        if (creating && validTile) {
            NewFlagEditor(
                editor = editor,
                tileIndex = tileIndex,
                onCancel = { creating = false },
                onCreated = { name ->
                    creating = false
                    editingFlag = name
                },
            )
        }

        if (state.flagNames.isNotEmpty() || !creating) {
            Column(
                Modifier.fillMaxWidth()
                    .studioThinSunken(colors, colors.InputBackground),
            ) {
                if (state.flagNames.isEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("No flags yet", color = colors.TextMuted, fontSize = 11.sp)
                        Spacer(Modifier.weight(1f))
                        StudioButton(
                            "Create one",
                            onClick = { creating = true },
                            enabled = validTile,
                            compact = true,
                            variant = StudioButtonVariant.Ghost,
                        )
                    }
                } else {
                    state.flagNames.forEachIndexed { index, name ->
                        if (index > 0) StudioDivider()
                        FlagRow(
                            name = name,
                            checked = name in enabled,
                            enabled = validTile,
                            usage = state.tileFlags.values.count { name in it },
                            editing = editingFlag == name,
                            onToggle = { checked -> editor.toggleFlag(name, checked, tileIndex) },
                            onEdit = {
                                creating = false
                                editingFlag = if (editingFlag == name) null else name
                            },
                        )
                        if (editingFlag == name) {
                            FlagDetails(
                                editor = editor,
                                name = name,
                                usage = state.tileFlags.values.count { name in it },
                                onRenamed = { renamed -> editingFlag = renamed },
                                onDeleteRequest = { deleteTarget = name },
                                onClose = { editingFlag = null },
                            )
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { name ->
        if (name in state.flagNames) {
            DeleteFlagDialog(
                name = name,
                usage = state.tileFlags.values.count { name in it },
                onDismiss = { deleteTarget = null },
                onConfirm = {
                    editor.deleteFlag(name)
                    deleteTarget = null
                    if (editingFlag == name) editingFlag = null
                },
            )
        }
    }
}

@Composable
internal fun FlagRow(
    name: String,
    checked: Boolean,
    enabled: Boolean,
    usage: Int,
    editing: Boolean,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
) {
    val colors = studioTheme.colors
    val interaction = remember(name) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction, enabled)
    val down = press > 0.001f
    val hoverFace = androidx.compose.ui.graphics.lerp(colors.Panel, colors.BevelLight, 0.22f)
    val background = when {
        !enabled -> Color.Transparent
        editing && down -> colors.PressedStrong
        editing -> colors.Selection
        down -> colors.Pressed
        hovered -> hoverFace
        else -> Color.Transparent
    }
    Row(
        Modifier.fillMaxWidth()
            .height(StudioMetric.ControlSmall + 2.dp)
            .background(background)
            .studioPressedInset(press, colors.BevelDark, colors.BevelLight)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = { onToggle(!checked) },
            )
            .padding(start = 8.dp, end = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.size(7.dp)
                .background(flagColor(name, colors.FlagColors)),
        )
        Box(
            Modifier.size(14.dp)
                .studioSunkenBevel(
                    background = if (checked) colors.Accent else colors.InputBackground,
                    colors = colors,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                StudioGlyph(StudioGlyphKind.Check, colors.AccentText, Modifier.size(10.dp))
            }
        }
        Text(
            name,
            Modifier.weight(1f),
            color = when {
                !enabled -> colors.TextMuted
                editing -> colors.OnSelection
                else -> colors.Text
            },
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (usage > 0) {
            Text(
                flagUsageLabel(usage),
                color = if (editing) colors.OnSelection.copy(alpha = 0.85f) else colors.TextMuted,
                fontFamily = studioTheme.type.mono,
                fontSize = 11.sp,
                maxLines = 1,
            )
        }
        StudioIconButton(
            onClick = onEdit,
            selected = editing,
            size = 21.dp,
            contentColor = if (editing) colors.OnSelection else colors.Text,
        ) { color ->
            StudioGlyph(StudioGlyphKind.Pencil, color, Modifier.size(10.dp))
        }
    }
}
