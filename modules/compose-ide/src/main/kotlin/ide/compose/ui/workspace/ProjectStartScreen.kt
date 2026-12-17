package ide.compose.ui.workspace

import ide.compose.ui.components.*
import ide.compose.ui.palette.PaletteEditor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.application.controller.ProjectStartController
import ide.compose.application.ports.ProjectWorkspace
import ide.compose.domain.RecentProject
import ide.compose.ui.palette.PaletteEditorItem
import ide.compose.ui.palette.StudioPaletteStyle
import konsole.PaletteEntry
import konsole.PaletteFormat
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ProjectStartMode {
    CHOOSE,
    CREATE,
    OPEN,
}

private class NewProjectDraft(projectsDirectory: String) {
    var mode by mutableStateOf(ProjectStartMode.CHOOSE)
    var name by mutableStateOf("MyGame")
    var projectsPath by mutableStateOf(projectsDirectory)
    var screenWidth by mutableStateOf("64")
    var screenHeight by mutableStateOf("64")
    var sheetWidth by mutableStateOf("128")
    var sheetHeight by mutableStateOf("128")
    var paletteEntries by mutableStateOf(PaletteFormat.DEFAULT.toList())
    var selectedPaletteIndex by mutableStateOf(0)
    var errorMessage by mutableStateOf<String?>(null)
    var openErrorMessage by mutableStateOf<String?>(null)
    var pendingOpenPath by mutableStateOf<String?>(null)
    var showOpenDialog by mutableStateOf(false)
    var showMigrationDialog by mutableStateOf(false)
    var isPickingProject by mutableStateOf(false)
}

@Composable
fun ProjectStartScreen(
    projectsDirectory: String,
    controller: ProjectStartController,
    releaseVersion: String,
    initialMode: ProjectStartMode = ProjectStartMode.CHOOSE,
    onProjectReady: (ProjectWorkspace) -> Unit,
) {
    val draft = remember(projectsDirectory, initialMode) {
        NewProjectDraft(projectsDirectory).apply {
            mode = if (initialMode == ProjectStartMode.CREATE) ProjectStartMode.CREATE else ProjectStartMode.CHOOSE
        }
    }
    val scope = rememberCoroutineScope()

    fun openProject(path: Path, migrateLegacy: Boolean = false) {
        runCatching {
            val requiresUpdate = controller.requiresMigration(path)
            if (!migrateLegacy && requiresUpdate) {
                draft.pendingOpenPath = path.toString()
                draft.showMigrationDialog = true
                return
            }
            controller.openProject(path, migrateLegacy)
        }
            .onSuccess { project ->
                draft.openErrorMessage = null
                onProjectReady(project)
            }
            .onFailure { draft.openErrorMessage = it.message ?: "Could not open this project." }
    }

    fun pickProject() {
        if (draft.isPickingProject) return
        draft.openErrorMessage = null
        draft.isPickingProject = true
        scope.launch {
            val initial = runCatching { Paths.get(draft.projectsPath.trim()) }.getOrNull()
            try {
                val path = withContext(Dispatchers.IO) { NativeFolderPicker.choose(initial) }
                if (path != null) openProject(path)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                draft.openErrorMessage = error.message ?: "Could not open the system folder picker."
            } finally {
                draft.isPickingProject = false
            }
        }
    }

    LaunchedEffect(initialMode) {
        if (initialMode == ProjectStartMode.OPEN) pickProject()
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = StudioTheme.Window,
            surface = StudioTheme.Panel,
            primary = StudioTheme.Accent,
            onBackground = StudioTheme.Text,
            onSurface = StudioTheme.Text,
        ),
    ) {
        Surface(Modifier.fillMaxSize(), color = StudioTheme.Window) {
            Column(Modifier.fillMaxSize()) {
                if (draft.mode == ProjectStartMode.CHOOSE) {
                    val recentProjects = remember(controller) { controller.recentProjects() }
                    StartChoiceScreen(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        releaseVersion = releaseVersion,
                        recentProjects = recentProjects,
                        onCreate = { draft.mode = ProjectStartMode.CREATE },
                        onOpen = ::pickProject,
                        onOpenRecent = { path -> openProject(Paths.get(path)) },
                        errorMessage = draft.openErrorMessage,
                    )
                } else {
                    Box(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        StartFlowContent(
                            draft = draft,
                            controller = controller,
                            onProjectReady = onProjectReady,
                            modifier = Modifier
                                .widthIn(max = 760.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp, vertical = 30.dp),
                        )
                    }
                }
                StartStatusBar()
            }
        }

        if (draft.showOpenDialog) {
            StudioDialog(
                title = "Project already exists",
                onDismissRequest = { draft.showOpenDialog = false },
                actions = {
                    StudioButton(
                        "Cancel",
                        onClick = { draft.showOpenDialog = false },
                        variant = StudioButtonVariant.Ghost,
                    )
                    StudioButton(
                        "Open project",
                        onClick = {
                            draft.showOpenDialog = false
                            draft.pendingOpenPath?.let { openProject(Paths.get(it)) }
                        },
                        variant = StudioButtonVariant.Primary,
                    )
                },
            ) {
                Text(
                    "A valid Konsole project already exists at this location. Open it instead?",
                    color = StudioTheme.Text,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }
        }

        if (draft.showMigrationDialog) {
            StudioDialog(
                title = "Update older project?",
                onDismissRequest = {
                    draft.showMigrationDialog = false
                    draft.pendingOpenPath = null
                },
                actions = {
                    StudioButton(
                        "Not now",
                        onClick = {
                            draft.showMigrationDialog = false
                            draft.pendingOpenPath = null
                        },
                        variant = StudioButtonVariant.Ghost,
                    )
                    StudioButton(
                        "Update and open",
                        onClick = {
                            val path = draft.pendingOpenPath?.let { Paths.get(it) }
                            draft.showMigrationDialog = false
                            draft.pendingOpenPath = null
                            if (path != null) openProject(path, migrateLegacy = true)
                        },
                        variant = StudioButtonVariant.Primary,
                    )
                },
            ) {
                Text(
                    "This project uses an older format. The IDE will add missing project files " +
                        "and settings while keeping existing code, assets, and configuration. Continue?",
                    color = StudioTheme.Text,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }
        }

    }
}

@Composable
private fun StartChoiceScreen(
    modifier: Modifier,
    releaseVersion: String,
    recentProjects: List<RecentProject>,
    onCreate: () -> Unit,
    onOpen: () -> Unit,
    onOpenRecent: (String) -> Unit,
    errorMessage: String?,
) {
    Column(
        modifier.padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            "KONSOLE",
            color = StudioTheme.TextBright,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.2.sp,
        )
        Text(
            versionLabel(releaseVersion),
            Modifier.padding(top = 3.dp),
            color = StudioTheme.TextFaint,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            letterSpacing = 0.8.sp,
        )
        Text(
            "What would you like to do?",
            Modifier.padding(top = 10.dp, bottom = 22.dp),
            color = StudioTheme.TextMuted,
            fontSize = 13.sp,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudioButton(
                "Create a project",
                onClick = onCreate,
                variant = StudioButtonVariant.Primary,
                modifier = Modifier.width(190.dp).height(44.dp),
            )
            StudioButton(
                "Open an existing project",
                onClick = onOpen,
                variant = StudioButtonVariant.Secondary,
                modifier = Modifier.width(220.dp).height(44.dp),
            )
        }
        errorMessage?.let {
            Text(
                it,
                Modifier.padding(top = 12.dp).widthIn(max = 720.dp),
                color = StudioTheme.Error,
                fontSize = 10.sp,
                lineHeight = 14.sp,
            )
        }
        if (recentProjects.isNotEmpty()) {
            RecentProjectsList(
                projects = recentProjects,
                onOpen = onOpenRecent,
                modifier = Modifier.padding(top = 24.dp),
            )
        }
    }
}

@Composable
private fun RecentProjectsList(
    projects: List<RecentProject>,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.widthIn(max = 720.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            "RECENT PROJECTS",
            Modifier.padding(start = 2.dp, bottom = 1.dp),
            color = StudioTheme.TextMuted,
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.8.sp,
        )
        projects.forEach { project ->
            val interaction = remember(project.path) { MutableInteractionSource() }
            val hovered by interaction.collectIsHoveredAsState()
            val press = rememberStudioPressLevel(interaction)
            val baseBackground = if (hovered) StudioTheme.PanelRaised else StudioTheme.Panel
            val pressedBackground = pressColor(StudioTheme.PressedStrong, StudioTheme.Accent, 0.20f)
            val baseBorder = if (hovered) StudioTheme.BorderStrong else StudioTheme.Border
            Column(
                Modifier.fillMaxWidth()
                    .background(pressColor(baseBackground, pressedBackground, press))
                    .border(1.dp, pressColor(baseBorder, StudioTheme.Accent, press))
                    .studioPressLeftBar(press, StudioTheme.Accent, 3.dp)
                    .studioPressedInset(press, highlightColor = StudioTheme.Accent)
                    .hoverable(interaction)
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = { onOpen(project.path) },
                    )
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        project.name,
                        Modifier.weight(1f),
                        color = StudioTheme.TextBright,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        versionLabel(project.version),
                        color = pressColor(StudioTheme.TextMuted, StudioTheme.TextBright, press),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        maxLines = 1,
                    )
                }
                Text(
                    project.path,
                    color = pressColor(StudioTheme.TextFaint, StudioTheme.Text, press),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun versionLabel(version: String): String = when {
    version.isBlank() || version == "—" -> "—"
    version.startsWith("v", ignoreCase = true) -> version
    else -> "v$version"
}

@Composable
private fun StartFlowContent(
    draft: NewProjectDraft,
    controller: ProjectStartController,
    onProjectReady: (ProjectWorkspace) -> Unit,
    modifier: Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StudioButton(
                "Back",
                onClick = {
                    draft.mode = ProjectStartMode.CHOOSE
                    draft.errorMessage = null
                    draft.openErrorMessage = null
                },
                variant = StudioButtonVariant.Ghost,
                compact = true,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                if (draft.mode == ProjectStartMode.CREATE) "Create project" else "Open project",
                color = StudioTheme.TextBright,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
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

@Composable
private fun CreateProjectForm(
    draft: NewProjectDraft,
    controller: ProjectStartController,
    onProjectReady: (ProjectWorkspace) -> Unit,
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

    Column(modifier, verticalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(
                "New project",
                color = StudioTheme.TextBright,
                fontSize = 23.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp,
            )
            Text(
                "Set the console, spritesheet, and starter palette. The map starts at " +
                    "one full screen of 8×8 tiles and can be resized in the editor.",
                color = StudioTheme.TextMuted,
                fontSize = 11.sp,
                lineHeight = 16.sp,
            )
        }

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
                    color = StudioTheme.TextMuted,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.7.sp,
                )
                Text(
                    targetPath.ifBlank { "—" },
                    color = StudioTheme.TextFaint,
                    fontFamily = FontFamily.Monospace,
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
                color = StudioTheme.TextMuted,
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
                style = StudioPaletteStyle,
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
                Text(message, color = StudioTheme.Error, fontSize = 10.sp, lineHeight = 15.sp)
            }
        }

        val blockingError = formValidation ?: paletteValidation
        draft.errorMessage?.let { message ->
            Text(message, color = StudioTheme.Error, fontSize = 11.sp, lineHeight = 16.sp)
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        }.onSuccess(onProjectReady)
                            .onFailure {
                                draft.errorMessage = it.message ?: "Could not create the project."
                            }
                    }
                },
                enabled = blockingError == null,
                variant = StudioButtonVariant.Primary,
                modifier = Modifier.fillMaxWidth().height(34.dp),
            )
            Text(
                "The project is created from the Gradle starter and opened immediately.",
                color = StudioTheme.TextFaint,
                fontSize = 9.sp,
                lineHeight = 14.sp,
            )
        }
    }
}

@Composable
private fun FormSection(
    index: String,
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                index,
                color = StudioTheme.Accent,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.width(9.dp))
            Text(
                title.uppercase(),
                color = StudioTheme.Text,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.sp,
            )
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f).height(1.dp).background(StudioTheme.Border))
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
private fun NumericField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier,
    multipleOfEight: Boolean = false,
    maxDigits: Int = 4,
    maxValue: Int = Int.MAX_VALUE,
) {
    val error = dimensionError(
        label.substringBefore(' '),
        value,
        multipleOfEight = multipleOfEight,
        maxValue = maxValue,
    )
    StudioTextField(
        value = value,
        onValueChange = { input -> onValueChange(input.filter(Char::isDigit).take(maxDigits)) },
        modifier = modifier,
        label = label,
        monospace = true,
        isError = error != null,
        supportingText = error,
    )
}

@Composable
private fun StartStatusBar() {
    Row(
        Modifier.fillMaxWidth()
            .height(StudioMetric.StatusBar)
            .background(StudioTheme.Window)
            .topRule()
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(5.dp).background(StudioTheme.Success))
        Spacer(Modifier.width(7.dp))
        Text("READY", color = StudioTheme.TextMuted, fontSize = 9.sp, letterSpacing = 0.8.sp)
        Spacer(Modifier.weight(1f))
        Text(
            "GRADLE TOOLCHAIN",
            color = StudioTheme.TextFaint,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            letterSpacing = 0.5.sp,
        )
    }
}

private fun projectNameError(name: String): String? {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return "Enter a project name."
    if (trimmed.any { it in "<>:\"/\\|?*" }) return "Project names cannot contain : / \\ or reserved characters."
    if (trimmed == "." || trimmed == "..") return "Choose a different project name."
    return null
}

private fun dimensionError(
    label: String,
    value: String,
    multipleOfEight: Boolean = false,
    maxValue: Int = Int.MAX_VALUE,
): String? {
    val number = value.toIntOrNull() ?: return "$label must be a number."
    if (number <= 0) return "$label must be greater than zero."
    if (number > maxValue) return "$label must be no greater than $maxValue."
    if (multipleOfEight && number % 8 != 0) return "$label must be a multiple of 8."
    return null
}

private fun validatePalette(entries: List<PaletteEntry>): String? {
    if (entries.isEmpty()) return "Add at least one color to the starter palette."
    if (entries.size > 256) return "A palette can contain at most 256 colors."
    entries.forEachIndexed { index, entry ->
        if (entry.color and 0xff == 0) {
            return "Palette color ${index + 1} is transparent. Choose an opaque color."
        }
        if (entry.alias.isBlank()) {
            return "Name every starter color so game code can reference it."
        }
        PaletteFormat.aliasError(entry.alias)?.let { error ->
            return "Palette name '${entry.alias}': $error"
        }
    }
    val duplicate = entries.groupBy { it.alias }.entries.firstOrNull { it.value.size > 1 }
    if (duplicate != null) {
        return "Palette name '${duplicate.key}' is used more than once."
    }
    return null
}
