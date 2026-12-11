package ide.compose.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.application.TileMapEditorModel
import ide.compose.application.TileMapEditorState
import konsole.TileFlagsFormat

/**
 * Flag inspector for the tile selected in the Map screen's tile picker.
 *
 * Flags belong to whole 8x8 spritesheet tiles, not to individual map cells, so
 * every map cell that uses a tile shares that tile's flags. The Spritesheet
 * screen stays focused on pixels; the Map screen owns the logical tile setup.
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
    var selectedFlag by remember(editor) { mutableStateOf<String?>(null) }
    var showCreateDialog by remember(editor) { mutableStateOf(false) }

    Column(
        modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    "TILE FLAGS",
                    color = StudioTheme.TextMuted,
                    fontSize = 9.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    letterSpacing = 0.9.sp,
                )
                Text(
                    state.flagNames.size.toString().padStart(2, '0'),
                    color = StudioTheme.Accent,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                )
            }
            StudioButton(
                "+ New flag",
                onClick = { showCreateDialog = true },
                enabled = validTile,
                compact = true,
                variant = StudioButtonVariant.Primary,
            )
        }

        Column(
            Modifier.fillMaxWidth()
                .background(StudioTheme.Panel)
                .border(1.dp, StudioTheme.Border)
                .padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (validTile) {
                Text(
                    "TILE $tileIndex",
                    color = StudioTheme.TextBright,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                )
                Text(
                    "${enabled.size} of ${state.flagNames.size} flags enabled",
                    color = StudioTheme.TextMuted,
                    fontSize = 9.sp,
                )
            } else {
                Text(
                    "NO TILE SELECTED",
                    color = StudioTheme.TextBright,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                )
                Text(
                    "Choose a tile from the picker to edit its flags.",
                    color = StudioTheme.TextMuted,
                    fontSize = 9.sp,
                )
            }
        }

        Text(
            "Flags belong to a spritesheet tile. Every map cell using this tile shares them.",
            color = StudioTheme.TextMuted,
            fontSize = 10.sp,
            lineHeight = 15.sp,
        )

        if (state.flagNames.isEmpty()) {
            Box(
                Modifier.fillMaxWidth()
                    .background(StudioTheme.Panel)
                    .border(1.dp, StudioTheme.Border)
                    .padding(horizontal = 12.dp, vertical = 18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "No flags yet. Create one to mark the selected tile.",
                    color = StudioTheme.TextMuted,
                    fontSize = 10.sp,
                )
            }
        } else {
            state.flagNames.forEach { name ->
                FlagRow(
                    name = name,
                    checked = name in enabled,
                    enabled = validTile,
                    usage = state.tileFlags.values.count { name in it },
                    selectedForEdit = selectedFlag == name,
                    onCheckedChange = { checked -> editor.toggleFlag(name, checked, tileIndex) },
                    onSelect = { selectedFlag = name },
                )
            }
        }

        selectedFlag?.let { name ->
            if (name in state.flagNames) {
                FlagDetails(
                    editor = editor,
                    name = name,
                    usage = state.tileFlags.values.count { name in it },
                    onRenamed = { renamed -> selectedFlag = renamed },
                    onDeleted = { selectedFlag = null },
                )
            }
        }

        if (state.status.isNotBlank()) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(Modifier.padding(top = 5.dp).size(4.dp).background(StudioTheme.Accent))
                Text(state.status, color = StudioTheme.TextMuted, fontSize = 9.sp, lineHeight = 13.sp)
            }
        }

        Text(
            "Renaming or deleting a flag does not change game code.\n" +
                "Saved in tileflags.txt from the Map screen.",
            color = StudioTheme.TextFaint,
            fontFamily = FontFamily.Monospace,
            fontSize = 8.sp,
            lineHeight = 12.sp,
        )
    }

    if (showCreateDialog && validTile) {
        NewFlagDialog(
            editor = editor,
            tileIndex = tileIndex,
            onDismiss = { showCreateDialog = false },
            onCreated = { name ->
                showCreateDialog = false
                selectedFlag = name
            },
        )
    }
}

@Composable
private fun FlagRow(
    name: String,
    checked: Boolean,
    enabled: Boolean,
    usage: Int,
    selectedForEdit: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onSelect: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .background(if (selectedForEdit) StudioTheme.Selection else Color.Transparent)
            .border(1.dp, if (selectedForEdit) StudioTheme.SelectionBorder else Color.Transparent)
            .padding(horizontal = 4.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.size(4.dp).background(flagColor(name)))
        StudioCheckbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            label = name,
            enabled = enabled,
            modifier = Modifier.weight(1f),
        )
        Text(
            if (usage == 1) "1 tile" else "$usage tiles",
            color = StudioTheme.TextFaint,
            fontFamily = FontFamily.Monospace,
            fontSize = 8.sp,
        )
        StudioButton(
            "Edit",
            onClick = onSelect,
            compact = true,
            variant = StudioButtonVariant.Ghost,
        )
    }
}

@Composable
private fun FlagDetails(
    editor: TileMapEditorModel,
    name: String,
    usage: Int,
    onRenamed: (String) -> Unit,
    onDeleted: () -> Unit,
) {
    var draft by remember(name) { mutableStateOf(name) }
    val trimmed = draft.trim()
    val validationError = TileFlagsFormat.nameError(trimmed)
        ?: if (trimmed != name && trimmed in editor.state.value.flagNames) {
            "Another flag already uses the name '$trimmed'."
        } else {
            null
        }
    val canApply = validationError == null && trimmed != name

    Column(
        Modifier.fillMaxWidth()
            .background(StudioTheme.Panel)
            .border(1.dp, StudioTheme.Border)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(10.dp).background(flagColor(name)))
            Text(
                name,
                Modifier.weight(1f),
                color = StudioTheme.TextBright,
                fontSize = 12.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            )
            Text(
                if (usage == 1) "1 tile" else "$usage tiles",
                color = StudioTheme.TextFaint,
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
            )
        }

        StudioTextField(
            value = draft,
            onValueChange = { draft = it },
            modifier = Modifier.fillMaxWidth(),
            label = "Flag name",
            placeholder = "SOLID",
            isError = validationError != null,
            supportingText = validationError ?: "Use this name with graphics.fget(tile, name).",
            supportingColor = if (validationError != null) StudioTheme.Error else StudioTheme.TextMuted,
            onDone = { if (canApply && editor.renameFlag(name, trimmed)) onRenamed(trimmed) },
        )

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioButton(
                "Rename",
                onClick = { if (editor.renameFlag(name, trimmed)) onRenamed(trimmed) },
                enabled = canApply,
                variant = StudioButtonVariant.Primary,
                compact = true,
            )
            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            StudioButton(
                "Delete",
                onClick = {
                    editor.deleteFlag(name)
                    onDeleted()
                },
                variant = StudioButtonVariant.Danger,
                compact = true,
            )
        }
    }
}

@Composable
private fun NewFlagDialog(
    editor: TileMapEditorModel,
    tileIndex: Int,
    onDismiss: () -> Unit,
    onCreated: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    val trimmed = name.trim()
    val validationError = TileFlagsFormat.nameError(trimmed)
        ?: if (trimmed in editor.state.value.flagNames) "A flag with this name already exists." else null
    val canCreate = validationError == null

    StudioDialog(
        title = "New tile flag",
        onDismissRequest = onDismiss,
        actions = {
            StudioButton("Cancel", onClick = onDismiss, variant = StudioButtonVariant.Ghost, compact = true)
            StudioButton(
                "Create",
                onClick = {
                    if (editor.createFlag(trimmed, tileIndex)) onCreated(trimmed)
                },
                enabled = canCreate,
                variant = StudioButtonVariant.Primary,
                compact = true,
            )
        },
    ) {
        Text(
            "Name the flag, then enable it on tile $tileIndex. The same flag can be " +
                "reused on any other spritesheet tile.",
            color = StudioTheme.Text,
            fontSize = 12.sp,
            lineHeight = 18.sp,
        )
        StudioTextField(
            value = name,
            onValueChange = { name = it },
            modifier = Modifier.fillMaxWidth(),
            label = "Flag name",
            placeholder = "SOLID",
            isError = validationError != null,
            supportingText = validationError ?: "Letters, numbers, and underscores.",
            supportingColor = if (validationError != null) StudioTheme.Error else StudioTheme.TextMuted,
            onDone = { if (canCreate && editor.createFlag(trimmed, tileIndex)) onCreated(trimmed) },
        )
    }
}

/** Stable color used to mark a flag in the tile corners and inspector. */
internal fun flagColor(name: String): Color {
    val palette = listOf(
        Color(0xFFE0A458),
        Color(0xFF6FB3D9),
        Color(0xFF8FBF7A),
        Color(0xFFE06C6C),
        Color(0xFFB58AD6),
        Color(0xFFE0B44C),
        Color(0xFF6FAFD4),
        Color(0xFFD6C68A),
    )
    return palette[(name.hashCode() and Int.MAX_VALUE) % palette.size]
}
