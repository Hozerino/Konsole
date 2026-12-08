package ide.compose.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.widthIn
import ide.compose.domain.ProjectType
import ide.compose.infrastructure.ProjectRepository
import konsole.PaletteEntry
import konsole.PaletteFormat
import java.nio.file.Files
import java.nio.file.Paths
import javax.swing.JFileChooser

private val StartBackground = Color(0xFF20252B)
private val StartCard = Color(0xFF2A3038)
private val StartCardInset = Color(0xFF252B32)
private val StartBorder = Color(0xFF414B57)
private val StartText = Color(0xFFF0F3F6)
private val StartMuted = Color(0xFFB2BBC5)
private val StartAccent = Color(0xFFFFB45C)
private val StartInput = Color(0xFF20252B)

private val startPaletteStyle = PaletteEditorStyle(
    tile = StartCardInset,
    tileRaised = Color(0xFF303741),
    input = StartInput,
    border = StartBorder,
    text = StartText,
    muted = StartMuted,
    accent = StartAccent,
    onAccent = Color(0xFF25211B),
    selection = Color(0xFF4B6EAF),
    error = Color(0xFFFF8A80),
    success = Color(0xFF7CCB7C),
)

@Composable
fun ProjectStartScreen(
    projectsDirectory: String,
    fatTemplateDirectory: String,
    liteTemplateDirectory: String,
    onProjectReady: (ProjectRepository) -> Unit,
) {
    var projectsPath by remember(projectsDirectory) { mutableStateOf(projectsDirectory) }
    var projectName by remember { mutableStateOf("MyGame") }
    var projectType by remember { mutableStateOf(ProjectType.LITE) }
    var screenWidth by remember { mutableStateOf("64") }
    var screenHeight by remember { mutableStateOf("64") }
    var sheetWidth by remember { mutableStateOf("128") }
    var sheetHeight by remember { mutableStateOf("128") }
    var paletteEntries by remember { mutableStateOf(PaletteFormat.DEFAULT.toList()) }
    var selectedPaletteIndex by remember { mutableStateOf(0) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showOpenExistingProjectDialog by remember { mutableStateOf(false) }
    var pendingProjectPath by remember { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxSize()
            .background(StartBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.fillMaxWidth().widthIn(max = 880.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("KONSOLE", color = StartAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("Welcome to your next game.", color = StartText, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text("Open a project or set up a new one.", color = StartMuted, fontSize = 15.sp)
            }

            StartCard {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("Open a project", color = StartText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Text("Continue working on an existing Konsole game.", color = StartMuted, fontSize = 13.sp)
                    }
                    Spacer(Modifier.width(16.dp))
                    Button(
                        onClick = {
                            val initial = runCatching { Paths.get(projectsPath).toFile() }
                                .getOrNull()
                                ?.takeIf { it.isDirectory }
                            val chooser = JFileChooser(initial).apply {
                                fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                                dialogTitle = "Open Konsole Project"
                            }
                            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                                val selected = chooser.selectedFile?.toPath() ?: return@Button
                                runCatching { ProjectRepository.openProject(selected) }
                                    .onSuccess(onProjectReady)
                                    .onFailure { errorMessage = it.message ?: "Could not open this project." }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StartAccent,
                            contentColor = Color(0xFF25211B),
                        ),
                    ) {
                        Text("Browse projects")
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(Modifier.weight(1f).height(1.dp).background(StartBorder))
                Text("OR CREATE A NEW PROJECT", color = StartMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Box(Modifier.weight(1f).height(1.dp).background(StartBorder))
            }

            StartCard {
                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Create a new project", color = StartText, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                        Text("Choose a name, game size, and starter colors.", color = StartMuted, fontSize = 13.sp)
                    }

                    StartSectionTitle("PROJECT")
                    OutlinedTextField(
                        value = projectName,
                        onValueChange = { projectName = it; errorMessage = null },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Project name") },
                        singleLine = true,
                        colors = startFieldColors(),
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = projectsPath,
                            onValueChange = { projectsPath = it; errorMessage = null },
                            modifier = Modifier.weight(1f),
                            label = { Text("Projects location") },
                            singleLine = true,
                            colors = startFieldColors(),
                        )
                        OutlinedButton(
                            onClick = {
                                val initial = runCatching { Paths.get(projectsPath).toFile() }
                                    .getOrNull()
                                    ?.takeIf { it.isDirectory }
                                val chooser = JFileChooser(initial).apply {
                                    fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                                    dialogTitle = "Choose Projects Folder"
                                }
                                if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                                    chooser.selectedFile?.let { projectsPath = it.absolutePath }
                                }
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StartAccent),
                        ) {
                            Text("Change")
                        }
                    }
                    Text(
                        "Will be created in: ${projectsPath.trimEnd('\\', '/')}${java.io.File.separator}$projectName",
                        color = StartMuted,
                        fontSize = 12.sp,
                    )

                    StartSectionTitle("BUILD TYPE")
                    Text(
                        "LITE builds directly with the bundled tools. FAT adds Gradle so you can declare extra dependencies.",
                        color = StartMuted,
                        fontSize = 12.sp,
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ProjectTypeCard(
                            type = ProjectType.LITE,
                            selected = projectType == ProjectType.LITE,
                            onSelect = { projectType = it },
                            modifier = Modifier.weight(1f),
                        )
                        ProjectTypeCard(
                            type = ProjectType.FAT,
                            selected = projectType == ProjectType.FAT,
                            onSelect = { projectType = it },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    StartSectionTitle("GAME DISPLAY")
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        NumericField("Width", screenWidth, { screenWidth = it; errorMessage = null }, Modifier.weight(1f))
                        NumericField("Height", screenHeight, { screenHeight = it; errorMessage = null }, Modifier.weight(1f))
                    }

                    StartSectionTitle("SPRITESHEET")
                    Text("Each dimension must be a multiple of 8 pixels.", color = StartMuted, fontSize = 12.sp)
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        NumericField("Width", sheetWidth, { sheetWidth = it; errorMessage = null }, Modifier.weight(1f))
                        NumericField("Height", sheetHeight, { sheetHeight = it; errorMessage = null }, Modifier.weight(1f))
                    }

                    val paletteItems = paletteEntries.mapIndexed { index, entry ->
                        PaletteEditorItem(
                            key = "entry:$index",
                            color = entry.color,
                            alias = entry.alias,
                            usage = if (entry.alias.isBlank()) "Name this color to use it in code." else null,
                            removable = paletteEntries.size > 1,
                            removeHint = if (paletteEntries.size <= 1) {
                                "A project needs at least one color."
                            } else {
                                null
                            },
                        )
                    }
                    val selectedPaletteKey = paletteItems.getOrNull(selectedPaletteIndex)?.key
                    val paletteValidation = validatePalette(paletteEntries)

                    PaletteEditor(
                        items = paletteItems,
                        selectedKey = selectedPaletteKey,
                        style = startPaletteStyle,
                        title = "STARTER PALETTE",
                        subtitle = "Name each color once, then use that name in code: graphics.cls(\"BLUE\").",
                        addLabel = "Add color",
                        allowEmptyAliases = false,
                        onSelect = { key ->
                            key.removePrefix("entry:").toIntOrNull()?.let { index ->
                                if (index in paletteEntries.indices) selectedPaletteIndex = index
                            }
                        },
                        onAddColor = { color ->
                            val used = paletteEntries.map { it.alias }.toSet()
                            var index = 1
                            while ("COLOR_$index" in used) index++
                            val updated = paletteEntries + PaletteEntry("COLOR_$index", color)
                            paletteEntries = updated
                            selectedPaletteIndex = updated.lastIndex
                            errorMessage = null
                        },
                        onRename = { key, alias ->
                            val index = key.removePrefix("entry:").toIntOrNull()
                            if (index != null && index in paletteEntries.indices) {
                                paletteEntries = paletteEntries.toMutableList().also {
                                    it[index] = it[index].copy(alias = alias.trim())
                                }
                                errorMessage = null
                            }
                        },
                        onChangeColor = { key, color ->
                            val index = key.removePrefix("entry:").toIntOrNull()
                            if (index != null && index in paletteEntries.indices) {
                                paletteEntries = paletteEntries.toMutableList().also {
                                    it[index] = it[index].copy(color = color)
                                }
                                errorMessage = null
                            }
                        },
                        onRemove = { key ->
                            val index = key.removePrefix("entry:").toIntOrNull()
                            if (index != null && index in paletteEntries.indices && paletteEntries.size > 1) {
                                val updated = paletteEntries.filterIndexed { position, _ -> position != index }
                                paletteEntries = updated
                                selectedPaletteIndex = index.coerceIn(0, updated.lastIndex)
                                errorMessage = null
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (paletteValidation != null) {
                        Text(paletteValidation, color = Color(0xFFFF8A80), fontSize = 12.sp)
                    }

                    errorMessage?.let { message ->
                        Text(message, color = Color(0xFFFF8A80), fontSize = 13.sp)
                    }
                    Button(
                        onClick = {
                            errorMessage = null
                            val targetPath = Paths.get(projectsPath.trim()).resolve(projectName).normalize()
                            if (Files.exists(targetPath)) {
                                val validationError = ProjectRepository.validateProjectRoot(targetPath)
                                if (validationError == null) {
                                    pendingProjectPath = targetPath.toString()
                                    showOpenExistingProjectDialog = true
                                } else {
                                    errorMessage = "Directory already exists and is not a valid Konsole project."
                                }
                            } else {
                                runCatching {
                                    ProjectRepository.createProject(
                                        projectsDirectory = Paths.get(projectsPath.trim()),
                                        projectName = projectName,
                                        templateDirectory = Paths.get(
                                            if (projectType == ProjectType.LITE) {
                                                liteTemplateDirectory
                                            } else {
                                                fatTemplateDirectory
                                            },
                                        ),
                                        screenWidth = screenWidth.toInt(),
                                        screenHeight = screenHeight.toInt(),
                                        sheetWidth = sheetWidth.toInt(),
                                        sheetHeight = sheetHeight.toInt(),
                                        palette = paletteEntries,
                                        projectType = projectType,
                                    )
                                }.onSuccess(onProjectReady)
                                    .onFailure { errorMessage = it.message ?: "Could not create project." }
                            }
                        },
                        enabled = paletteValidation == null,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StartAccent,
                            contentColor = Color(0xFF25211B),
                        ),
                    ) {
                        Text("Create project", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (showOpenExistingProjectDialog) {
        AlertDialog(
            onDismissRequest = { showOpenExistingProjectDialog = false },
            title = { Text("Project detected") },
            text = { Text("A valid Konsole project already exists at this location. Do you want to open it?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showOpenExistingProjectDialog = false
                        pendingProjectPath?.let { path ->
                            runCatching { ProjectRepository.openProject(Paths.get(path)) }
                                .onSuccess(onProjectReady)
                                .onFailure { errorMessage = it.message ?: "Could not open this project." }
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = StartAccent),
                ) {
                    Text("Open")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showOpenExistingProjectDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = StartText),
                ) {
                    Text("Cancel")
                }
            },
            containerColor = StartCard,
            titleContentColor = StartText,
            textContentColor = StartMuted,
        )
    }
}

@Composable
private fun NumericField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input -> onValueChange(input.filter(Char::isDigit)) },
        modifier = modifier,
        label = { Text(label) },
        singleLine = true,
        colors = startFieldColors(),
    )
}

@Composable
private fun ProjectTypeCard(
    type: ProjectType,
    selected: Boolean,
    onSelect: (ProjectType) -> Unit,
    modifier: Modifier,
) {
    val borderColor = if (selected) StartAccent else StartBorder
    val title = when (type) {
        ProjectType.LITE -> "LITE"
        ProjectType.FAT -> "FAT"
    }
    val tagline = when (type) {
        ProjectType.LITE -> "No build tool"
        ProjectType.FAT -> "Gradle + dependencies"
    }
    val description = when (type) {
        ProjectType.LITE ->
            "Compiles instantly with the bundled Kotlin compiler. Add extra jars by dropping them in libs/."
        ProjectType.FAT ->
            "Uses the Gradle wrapper, so you can declare extra dependencies. The default engine jar stays in libs/."
    }
    Column(
        modifier
            .background(StartCardInset, RoundedCornerShape(8.dp))
            .border(if (selected) 2.dp else 1.dp, borderColor, RoundedCornerShape(8.dp))
            .clickable { onSelect(type) }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                title,
                color = if (selected) StartAccent else StartText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(tagline, color = StartMuted, fontSize = 11.sp)
        }
        Text(description, color = StartMuted, fontSize = 12.sp)
    }
}

@Composable
private fun StartCard(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .background(StartCard, RoundedCornerShape(12.dp))
            .border(1.dp, StartBorder, RoundedCornerShape(12.dp))
            .padding(22.dp),
    ) {
        content()
    }
}

@Composable
private fun StartSectionTitle(title: String) {
    Text(title, color = StartAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun startFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = StartText,
    unfocusedTextColor = StartText,
    focusedContainerColor = StartInput,
    unfocusedContainerColor = StartInput,
    focusedBorderColor = StartAccent,
    unfocusedBorderColor = StartBorder,
    focusedLabelColor = StartAccent,
    unfocusedLabelColor = StartMuted,
    cursorColor = StartAccent,
    focusedSupportingTextColor = StartMuted,
    unfocusedSupportingTextColor = StartMuted,
)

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
