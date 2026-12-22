package ide.compose.ui.tilemap

import ide.compose.application.model.*
import ide.compose.ui.components.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.application.model.TileMapEditorModel
import konsole.TileFlagsFormat

@Composable
internal fun FlagDetails(
    editor: TileMapEditorModel,
    name: String,
    usage: Int,
    onRenamed: (String) -> Unit,
    onDeleteRequest: () -> Unit,
    onClose: () -> Unit,
) {
    var draft by remember(name) { mutableStateOf(name) }
    val trimmed = draft.trim()
    val validationError = TileFlagsFormat.nameError(trimmed)
        ?: if (trimmed != name && trimmed in editor.state.value.flagNames) {
            "Another flag already uses '$trimmed'."
        } else {
            null
        }
    val canApply = validationError == null && trimmed != name
    val focusRequester = remember { FocusRequester() }

    val colors = studioTheme.colors
    Column(
        Modifier.fillMaxWidth()
            .background(colors.Panel)
            .topRule(colors.BevelShadow)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "RENAME FLAG",
                Modifier.weight(1f),
                color = colors.Text,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.7.sp,
            )
            Text(
                flagUsageLabel(usage),
                color = colors.TextMuted,
                fontFamily = studioTheme.type.mono,
                fontSize = 11.sp,
            )
        }

        StudioTextField(
            value = draft,
            onValueChange = { draft = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "SOLID",
            isError = validationError != null,
            supportingText = validationError ?: "Game code keeps the old name until you update it.",
            supportingColor = if (validationError != null) colors.Error else colors.TextMuted,
            onDone = { if (canApply && editor.renameFlag(name, trimmed)) onRenamed(trimmed) },
            onCancel = onClose,
            focusRequester = focusRequester,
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
            Spacer(Modifier.weight(1f))
            StudioButton(
                "Delete",
                onClick = onDeleteRequest,
                variant = StudioButtonVariant.Danger,
                compact = true,
                leading = { color -> StudioGlyph(StudioGlyphKind.Trash, color, Modifier.size(10.dp)) },
            )
        }
    }

    LaunchedEffect(name) { focusRequester.requestFocus() }
}

@Composable
internal fun NewFlagEditor(
    editor: TileMapEditorModel,
    tileIndex: Int,
    onCancel: () -> Unit,
    onCreated: (String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    val trimmed = name.trim()
    val validationError = TileFlagsFormat.nameError(trimmed)
        ?: if (trimmed in editor.state.value.flagNames) "A flag with this name already exists." else null
    val canCreate = validationError == null
    val focusRequester = remember { FocusRequester() }

    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "NEW FLAG",
                Modifier.weight(1f),
                color = studioTheme.colors.Text,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.7.sp,
            )
            Text(
                "TILE $tileIndex",
                color = studioTheme.colors.Accent,
                fontFamily = studioTheme.type.mono,
                fontSize = 11.sp,
            )
        }
        StudioTextField(
            value = name,
            onValueChange = { name = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "SOLID",
            isError = validationError != null,
            supportingText = validationError ?: "Letters, numbers, and underscores.",
            supportingColor = if (validationError != null) studioTheme.colors.Error else studioTheme.colors.TextMuted,
            onDone = { if (canCreate && editor.createFlag(trimmed, tileIndex)) onCreated(trimmed) },
            onCancel = onCancel,
            focusRequester = focusRequester,
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioButton(
                "Create",
                onClick = { if (editor.createFlag(trimmed, tileIndex)) onCreated(trimmed) },
                enabled = canCreate,
                variant = StudioButtonVariant.Primary,
                compact = true,
            )
            StudioButton(
                "Cancel",
                onClick = onCancel,
                variant = StudioButtonVariant.Ghost,
                compact = true,
            )
        }
    }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }
}

@Composable
internal fun DeleteFlagDialog(
    name: String,
    usage: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    StudioDialog(
        title = "Delete '$name'?",
        onDismissRequest = onDismiss,
        actions = {
            StudioButton("Cancel", onClick = onDismiss, variant = StudioButtonVariant.Ghost, compact = true)
            StudioButton("Delete flag", onClick = onConfirm, variant = StudioButtonVariant.Danger, compact = true)
        },
    ) {
        Text(
            if (usage == 0) {
                "No tiles use this flag."
            } else {
                "This flag is enabled on ${flagUsageLabel(usage)}."
            },
            color = studioTheme.colors.Text,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        Text(
            "Game code that reads '$name' will fail until it is updated.",
            color = studioTheme.colors.TextMuted,
            fontSize = 11.sp,
            lineHeight = 16.sp,
        )
    }
}
