package ide.compose.ui.workspace

import ide.compose.ui.components.*
import ide.compose.ui.palette.PaletteEditor
import androidx.compose.foundation.background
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.application.controller.ProjectStartController
import ide.compose.application.ports.ProjectWorkspace
import ide.compose.ui.palette.PaletteEditorItem
import ide.compose.ui.palette.studioPaletteStyle
import konsole.PaletteEntry
import java.nio.file.Files
import java.nio.file.Paths

@Composable
internal fun StartFlowContent(
    draft: NewProjectDraft,
    controller: ProjectStartController,
    onProjectReady: (ProjectWorkspace, Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier,
) {
    val colors = studioTheme.colors
    val title = if (draft.mode == ProjectStartMode.CREATE) "New project" else "Open project"
    Column(
        modifier.studioRaisedBevel(colors.Window, colors, outline = colors.BorderStrong).padding(3.dp),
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
                title,
                color = colors.TitleBarText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
            )
            Spacer(Modifier.weight(1f))
            StudioSettingsButton(onClick = onOpenSettings)
        }
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StudioButton(
                    "Back",
                    onClick = {
                        draft.mode = ProjectStartMode.CHOOSE
                        draft.errorMessage = null
                        draft.openErrorMessage = null
                    },
                    variant = StudioButtonVariant.Secondary,
                    compact = true,
                )
            }
            when (draft.mode) {
                ProjectStartMode.CREATE -> CreateProjectForm(
                    draft = draft,
                    controller = controller,
                    onProjectReady = onProjectReady,
                    modifier = Modifier.fillMaxWidth(),
                )
                ProjectStartMode.OPEN -> Unit
                ProjectStartMode.CHOOSE -> Unit
            }
        }
    }
}

@Composable
internal fun CreateProjectForm(
    draft: NewProjectDraft,
    controller: ProjectStartController,
    onProjectReady: (ProjectWorkspace, Boolean) -> Unit,
    modifier: Modifier,
) {
    val paletteValidation = validatePalette(draft.paletteEntries)
    val formValidation = listOfNotNull(
        projectNameError(draft.name),
        dimensionError("Width", draft.screenWidth),
        dimensionError("Height", draft.screenHeight),
        dimensionError("Spritesheet width", draft.sheetWidth, multipleOfEight = true),
        dimensionError("Spritesheet height", draft.sheetHeight, multipleOfEight = true),
    ).firstOrNull()
    val targetPath = remember(draft.projectsPath, draft.name) {
        runCatching {
            Paths.get(draft.projectsPath.trim()).resolve(draft.name.trim()).normalize().toString()
        }.getOrNull().orEmpty()
    }

    val colors = studioTheme.colors
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Set the console, spritesheet, and starter palette. The map starts at " +
                "one full screen of 8×8 tiles and can be resized in the editor.",
            color = colors.TextMuted,
            fontSize = 11.sp,
            lineHeight = 16.sp,
        )

        FormSection("01", "Project") {
            StudioTextField(
                value = draft.name,
                onValueChange = {
                    draft.name = it
                    draft.errorMessage = null
                },
                label = "Project name",
                placeholder = "MyGame",
                isError = projectNameError(draft.name) != null,
                supportingText = projectNameError(draft.name),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "CREATED AT",
                    color = studioTheme.colors.Text,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp,
                )
                Text(
                    targetPath.ifBlank { "—" },
                    color = studioTheme.colors.TextFaint,
                    fontFamily = studioTheme.type.mono,
                    fontSize = 10.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        FormSection("02", "Game display") {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumericField(
                    label = "Width (px)",
                    value = draft.screenWidth,
                    onValueChange = {
                        draft.screenWidth = it
                        draft.errorMessage = null
                    },
                    modifier = Modifier.weight(1f),
                )
                NumericField(
                    label = "Height (px)",
                    value = draft.screenHeight,
                    onValueChange = {
                        draft.screenHeight = it
                        draft.errorMessage = null
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        FormSection("03", "Spritesheet") {
            Text(
                "Each dimension must be a multiple of 8 pixels. Tiles are 8 × 8.",
                color = studioTheme.colors.TextMuted,
                fontSize = 10.sp,
                lineHeight = 15.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumericField(
                    label = "Width (px)",
                    value = draft.sheetWidth,
                    onValueChange = { draft.sheetWidth = it; draft.errorMessage = null },
                    modifier = Modifier.weight(1f),
                    multipleOfEight = true,
                )
                NumericField(
                    label = "Height (px)",
                    value = draft.sheetHeight,
                    onValueChange = { draft.sheetHeight = it; draft.errorMessage = null },
                    modifier = Modifier.weight(1f),
                    multipleOfEight = true,
                )
            }
        }

        FormSection("04", "Starter palette") {
            val paletteItems = draft.paletteEntries.mapIndexed { index, entry ->
                PaletteEditorItem(
                    key = "entry:$index",
                    color = entry.color,
                    alias = entry.alias,
                    usage = if (entry.alias.isBlank()) "Name this color to use it in code." else null,
                    removable = draft.paletteEntries.size > 1,
                    removeHint = if (draft.paletteEntries.size <= 1) {
                        "A project needs at least one color."
                    } else {
                        null
                    },
                )
            }
            PaletteEditor(
                items = paletteItems,
                selectedKey = paletteItems.getOrNull(draft.selectedPaletteIndex)?.key,
                style = studioPaletteStyle(),
                title = "COLORS",
                subtitle = "Name each color, then use that name in code: graphics.cls(\"BLUE\").",
                addLabel = "Add color",
                allowEmptyAliases = false,
                onSelect = { key ->
                    key.removePrefix("entry:").toIntOrNull()?.let { index ->
                        if (index in draft.paletteEntries.indices) draft.selectedPaletteIndex = index
                    }
                },
                onAddColor = { color ->
                    val used = draft.paletteEntries.map { it.alias }.toSet()
                    var index = 1
                    while ("COLOR_$index" in used) index++
                    val updated = draft.paletteEntries + PaletteEntry("COLOR_$index", color)
                    draft.paletteEntries = updated
                    draft.selectedPaletteIndex = updated.lastIndex
                    draft.errorMessage = null
                },
                onRename = { key, alias ->
                    val index = key.removePrefix("entry:").toIntOrNull()
                    if (index != null && index in draft.paletteEntries.indices) {
                        draft.paletteEntries = draft.paletteEntries.toMutableList().also {
                            it[index] = it[index].copy(alias = alias.trim())
                        }
                        draft.errorMessage = null
                    }
                },
                onChangeColor = { key, color ->
                    val index = key.removePrefix("entry:").toIntOrNull()
                    if (index != null && index in draft.paletteEntries.indices) {
                        draft.paletteEntries = draft.paletteEntries.toMutableList().also {
                            it[index] = it[index].copy(color = color)
                        }
                        draft.errorMessage = null
                    }
                },
                onRemove = { key ->
                    val index = key.removePrefix("entry:").toIntOrNull()
                    if (index != null &&
                        index in draft.paletteEntries.indices &&
                        draft.paletteEntries.size > 1
                    ) {
                        val updated = draft.paletteEntries.filterIndexed { position, _ -> position != index }
                        draft.paletteEntries = updated
                        draft.selectedPaletteIndex = index.coerceIn(0, updated.lastIndex)
                        draft.errorMessage = null
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            paletteValidation?.let { message ->
                Text(message, color = studioTheme.colors.Error, fontSize = 10.sp, lineHeight = 15.sp)
            }
        }

        val blockingError = formValidation ?: paletteValidation
        draft.errorMessage?.let { message ->
            Text(message, color = studioTheme.colors.Error, fontSize = 11.sp, lineHeight = 16.sp)
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                StudioButton(
                    "Create project",
                    onClick = {
                        draft.errorMessage = null
                        if (blockingError != null) {
                            draft.errorMessage = blockingError
                            return@StudioButton
                        }
                        val root = runCatching { Paths.get(draft.projectsPath.trim()) }.getOrNull()
                        if (root == null) {
                            draft.errorMessage = "The projects directory is not a valid path."
                            return@StudioButton
                        }
                        val destination = root.resolve(draft.name.trim()).normalize()
                        if (Files.exists(destination)) {
                            val validationError = controller.validateProjectRoot(destination)
                            if (validationError == null) {
                                draft.pendingOpenPath = destination.toString()
                                draft.showOpenDialog = true
                            } else {
                                draft.errorMessage = "That folder exists, but it is not a valid Konsole project."
                            }
                        } else {
                            runCatching {
                                controller.createProject(
                                    projectsDirectory = root,
                                    projectName = draft.name.trim(),
                                    screenWidth = draft.screenWidth.toInt(),
                                    screenHeight = draft.screenHeight.toInt(),
                                    sheetWidth = draft.sheetWidth.toInt(),
                                    sheetHeight = draft.sheetHeight.toInt(),
                                    palette = draft.paletteEntries,
                                )
                            }.onSuccess { project -> onProjectReady(project, false) }
                                .onFailure {
                                    draft.errorMessage = it.message ?: "Could not create the project."
                                }
                        }
                    },
                    enabled = blockingError == null,
                    variant = StudioButtonVariant.Primary,
                    modifier = Modifier.width(176.dp),
                )
            }
            Text(
                "The project is created from the Gradle starter and opened immediately.",
                color = colors.TextMuted,
                fontSize = 10.sp,
                lineHeight = 14.sp,
            )
        }
    }
}
