package ide.compose.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.infrastructure.ProjectRepository
import konsole.PaletteEntry
import konsole.PaletteFormat
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import javax.swing.JFileChooser

private class NewProjectDraft(projectsDirectory: String) {
    var name by mutableStateOf("MyGame")
    var projectsPath by mutableStateOf(projectsDirectory)
    var screenWidth by mutableStateOf("64")
    var screenHeight by mutableStateOf("64")
    var mapWidth by mutableStateOf("24")
    var mapHeight by mutableStateOf("24")
    var sheetWidth by mutableStateOf("128")
    var sheetHeight by mutableStateOf("128")
    var paletteEntries by mutableStateOf(PaletteFormat.DEFAULT.toList())
    var selectedPaletteIndex by mutableStateOf(0)
    var errorMessage by mutableStateOf<String?>(null)
    var openErrorMessage by mutableStateOf<String?>(null)
    var pendingOpenPath by mutableStateOf<String?>(null)
    var showOpenDialog by mutableStateOf(false)
    var showMigrationDialog by mutableStateOf(false)
    var showMapSizeDialog by mutableStateOf(false)
}

@Composable
fun ProjectStartScreen(
    projectsDirectory: String,
    templateDirectory: String,
    onProjectReady: (ProjectRepository) -> Unit,
) {
    val draft = remember(projectsDirectory) { NewProjectDraft(projectsDirectory) }

    fun openProject(path: Path, migrateLegacy: Boolean = false) {
        runCatching {
            if (!migrateLegacy && ProjectRepository.requiresMigration(path)) {
                draft.pendingOpenPath = path.toString()
                draft.showMigrationDialog = true
                return
            }
            ProjectRepository.openProject(
                projectPath = path,
                migrateLegacy = migrateLegacy,
                bundledEngineLibrary = Paths.get(templateDirectory).resolve("libs/konsole_runner.jar"),
            )
        }
            .onSuccess { project ->
                val (mapWidth, mapHeight) = project.readMapSize()
                draft.mapWidth = mapWidth.toString()
                draft.mapHeight = mapHeight.toString()
                draft.pendingOpenPath = path.toString()
                draft.openErrorMessage = null
                draft.showMapSizeDialog = true
            }
            .onFailure { draft.openErrorMessage = it.message ?: "Could not open this project." }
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
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val wide = maxWidth >= 980.dp
                if (wide) {
                    Column(Modifier.fillMaxSize()) {
                        Row(Modifier.weight(1f).fillMaxWidth()) {
                            StartSidebar(
                                draft = draft,
                                onOpenProject = ::openProject,
                                modifier = Modifier.width(320.dp).fillMaxHeight(),
                                showRule = true,
                            )
                            Box(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState())) {
                                CreateProjectForm(
                                    draft = draft,
                                    templateDirectory = templateDirectory,
                                    onProjectReady = onProjectReady,
                                    modifier = Modifier
                                        .widthIn(max = 760.dp)
                                        .fillMaxWidth()
                                        .padding(horizontal = 34.dp, vertical = 30.dp),
                                )
                            }
                        }
                        StartStatusBar()
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        Column(
                            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                        ) {
                            StartSidebar(
                                draft = draft,
                                onOpenProject = ::openProject,
                                modifier = Modifier.fillMaxWidth(),
                                showRule = false,
                            )
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                                CreateProjectForm(
                                    draft = draft,
                                    templateDirectory = templateDirectory,
                                    onProjectReady = onProjectReady,
                                    modifier = Modifier
                                        .widthIn(max = 700.dp)
                                        .fillMaxWidth()
                                        .padding(horizontal = 22.dp, vertical = 24.dp),
                                )
                            }
                        }
                        StartStatusBar()
                    }
                }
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

        if (draft.showMapSizeDialog) {
            val width = draft.mapWidth.toIntOrNull()
            val height = draft.mapHeight.toIntOrNull()
            val sizeError = when {
                width == null || height == null -> "Enter whole numbers."
                width !in 1..4096 || height !in 1..4096 ->
                    "Map dimensions must be between 1 and 4096 tiles."
                else -> null
            }
            StudioDialog(
                title = "Map size",
                onDismissRequest = {
                    draft.showMapSizeDialog = false
                    draft.pendingOpenPath = null
                    draft.openErrorMessage = null
                },
                actions = {
                    StudioButton(
                        "Cancel",
                        onClick = {
                            draft.showMapSizeDialog = false
                            draft.pendingOpenPath = null
                            draft.openErrorMessage = null
                        },
                        variant = StudioButtonVariant.Ghost,
                    )
                    StudioButton(
                        "Open project",
                        onClick = {
                            runCatching {
                                val path = Paths.get(requireNotNull(draft.pendingOpenPath))
                                val project = ProjectRepository.openProject(path)
                                val current = project.readSettings()
                                val currentMapSize = project.readMapSize()
                                val updated = current.copy(
                                    mapWidth = requireNotNull(width),
                                    mapHeight = requireNotNull(height),
                                )
                                if (updated.mapWidth != currentMapSize.first ||
                                    updated.mapHeight != currentMapSize.second
                                ) {
                                    project.resizeMap(updated)
                                }
                                project
                            }.onSuccess {
                                draft.showMapSizeDialog = false
                                draft.pendingOpenPath = null
                                draft.openErrorMessage = null
                                onProjectReady(it)
                            }.onFailure {
                                draft.openErrorMessage = it.message ?: "Could not open this project."
                            }
                        },
                        enabled = sizeError == null,
                        variant = StudioButtonVariant.Primary,
                    )
                },
            ) {
                Text(
                    "Choose the map dimensions for this project. Existing cells are kept where they fit; " +
                        "new cells are empty and cells outside a smaller map are removed.",
                    color = StudioTheme.Text,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NumericField(
                        label = "Width (tiles)",
                        value = draft.mapWidth,
                        onValueChange = { draft.mapWidth = it },
                        modifier = Modifier.weight(1f),
                        maxDigits = 4,
                        maxValue = 4096,
                    )
                    NumericField(
                        label = "Height (tiles)",
                        value = draft.mapHeight,
                        onValueChange = { draft.mapHeight = it },
                        modifier = Modifier.weight(1f),
                        maxDigits = 4,
                        maxValue = 4096,
                    )
                }
                draft.openErrorMessage?.let {
                    Text(it, color = StudioTheme.Error, fontSize = 10.sp, lineHeight = 14.sp)
                }
                sizeError?.let { Text(it, color = StudioTheme.Error, fontSize = 10.sp) }
            }
        }
    }
}

@Composable
private fun StartSidebar(
    draft: NewProjectDraft,
    onOpenProject: (Path) -> Unit,
    modifier: Modifier,
    showRule: Boolean,
) {
    Column(
        modifier
            .background(StudioTheme.Panel)
            .let { if (showRule) it.rightRule() else it }
            .padding(horizontal = 22.dp, vertical = 26.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(9.dp).background(StudioTheme.Accent))
            Spacer(Modifier.width(9.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    "KONSOLE",
                    color = StudioTheme.TextBright,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.2.sp,
                )
                Text(
                    "FANTASY CONSOLE IDE",
                    color = StudioTheme.TextMuted,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.5.sp,
                )
            }
        }

        StudioDivider()

        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            StudioSectionLabel("Open existing")
            Text(
                "Load a project folder that already contains a Gradle build.",
                color = StudioTheme.TextMuted,
                fontSize = 11.sp,
                lineHeight = 16.sp,
            )
            StudioButton(
                "Browse projects…",
                onClick = {
                    val initial = runCatching { Paths.get(draft.projectsPath.trim()).toFile() }
                        .getOrNull()
                        ?.takeIf { it.isDirectory }
                    val chooser = JFileChooser(initial).apply {
                        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                        dialogTitle = "Open Konsole Project"
                    }
                    if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                        chooser.selectedFile?.toPath()?.let(onOpenProject)
                    }
                },
                variant = StudioButtonVariant.Secondary,
                modifier = Modifier.fillMaxWidth().height(32.dp),
                leading = { color -> StudioGlyph(StudioGlyphKind.Folder, color, Modifier.size(12.dp)) },
            )
        }

        StudioDivider()

        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            StudioSectionLabel("Projects directory")
            StudioTextField(
                value = draft.projectsPath,
                onValueChange = {
                    draft.projectsPath = it
                    draft.errorMessage = null
                },
                monospace = true,
                placeholder = "Projects folder",
            )
            StudioButton(
                "Change folder…",
                onClick = {
                    val initial = runCatching { Paths.get(draft.projectsPath.trim()).toFile() }
                        .getOrNull()
                        ?.takeIf { it.isDirectory }
                    val chooser = JFileChooser(initial).apply {
                        fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                        dialogTitle = "Choose Projects Folder"
                    }
                    if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                        chooser.selectedFile?.let { draft.projectsPath = it.absolutePath }
                    }
                },
                compact = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            StudioSectionLabel("Build runtime")
            Text(
                "Projects build with the IDE's bundled JDK and Gradle cache. " +
                    "Dependencies stay inside the installation folder.",
                color = StudioTheme.TextFaint,
                fontSize = 10.sp,
                lineHeight = 15.sp,
            )
        }
    }
}

@Composable
private fun CreateProjectForm(
    draft: NewProjectDraft,
    templateDirectory: String,
    onProjectReady: (ProjectRepository) -> Unit,
    modifier: Modifier,
) {
    val paletteValidation = validatePalette(draft.paletteEntries)
    val formValidation = listOfNotNull(
        projectNameError(draft.name),
        dimensionError("Width", draft.screenWidth),
        dimensionError("Height", draft.screenHeight),
        dimensionError("Map width", draft.mapWidth, maxValue = 4096),
        dimensionError("Map height", draft.mapHeight, maxValue = 4096),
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
                "Set the console, map, spritesheet, and starter palette.",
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
                        val oldDefault = draft.screenWidth.toIntOrNull()
                            ?.let { ide.compose.domain.ProjectSettings.defaultMapTiles(it) }
                        val nextWidth = it.toIntOrNull()
                        if (oldDefault != null && draft.mapWidth.toIntOrNull() == oldDefault &&
                            nextWidth != null
                        ) {
                            draft.mapWidth = ide.compose.domain.ProjectSettings.defaultMapTiles(nextWidth).toString()
                        }
                        draft.screenWidth = it
                        draft.errorMessage = null
                    },
                    modifier = Modifier.weight(1f),
                )
                NumericField(
                    label = "Height (px)",
                    value = draft.screenHeight,
                    onValueChange = {
                        val oldDefault = draft.screenHeight.toIntOrNull()
                            ?.let { ide.compose.domain.ProjectSettings.defaultMapTiles(it) }
                        val nextHeight = it.toIntOrNull()
                        if (oldDefault != null && draft.mapHeight.toIntOrNull() == oldDefault &&
                            nextHeight != null
                        ) {
                            draft.mapHeight = ide.compose.domain.ProjectSettings.defaultMapTiles(nextHeight).toString()
                        }
                        draft.screenHeight = it
                        draft.errorMessage = null
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        FormSection("03", "Tile map") {
            Text(
                "Map dimensions are measured in 8 × 8 tiles.",
                color = StudioTheme.TextMuted,
                fontSize = 10.sp,
                lineHeight = 15.sp,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NumericField(
                    label = "Width (tiles)",
                    value = draft.mapWidth,
                    onValueChange = { draft.mapWidth = it; draft.errorMessage = null },
                    modifier = Modifier.weight(1f),
                    maxDigits = 4,
                    maxValue = 4096,
                )
                NumericField(
                    label = "Height (tiles)",
                    value = draft.mapHeight,
                    onValueChange = { draft.mapHeight = it; draft.errorMessage = null },
                    modifier = Modifier.weight(1f),
                    maxDigits = 4,
                    maxValue = 4096,
                )
            }
        }

        FormSection("04", "Spritesheet") {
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

        FormSection("05", "Starter palette") {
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
                        val validationError = ProjectRepository.validateProjectRoot(destination)
                        if (validationError == null) {
                            draft.pendingOpenPath = destination.toString()
                            draft.showOpenDialog = true
                        } else {
                            draft.errorMessage = "That folder exists, but it is not a valid Konsole project."
                        }
                    } else {
                        runCatching {
                            ProjectRepository.createProject(
                                projectsDirectory = root,
                                projectName = draft.name.trim(),
                                templateDirectory = Paths.get(templateDirectory),
                                screenWidth = draft.screenWidth.toInt(),
                                screenHeight = draft.screenHeight.toInt(),
                                sheetWidth = draft.sheetWidth.toInt(),
                                sheetHeight = draft.sheetHeight.toInt(),
                                palette = draft.paletteEntries,
                                mapWidth = draft.mapWidth.toInt(),
                                mapHeight = draft.mapHeight.toInt(),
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
