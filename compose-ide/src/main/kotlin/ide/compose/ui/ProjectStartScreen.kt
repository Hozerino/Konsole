package ide.compose.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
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
import ide.compose.infrastructure.ProjectRepository
import java.nio.file.Files
import java.nio.file.Paths
import javax.swing.JColorChooser
import javax.swing.JFileChooser

private val StartBackground = Color(0xFF20252B)
private val StartCard = Color(0xFF2A3038)
private val StartCardInset = Color(0xFF252B32)
private val StartBorder = Color(0xFF414B57)
private val StartText = Color(0xFFF0F3F6)
private val StartMuted = Color(0xFFB2BBC5)
private val StartAccent = Color(0xFFFFB45C)
private val StartInput = Color(0xFF20252B)

private val defaultPalette = """
    000000FF
    1D2B53FF
    7E2553FF
    008751FF
    AB5236FF
    5F574FFF
    C2C3C7FF
    FFF1E8FF
    FF004DFF
    FFA300FF
    FFEC27FF
    00E436FF
    29ADFFFF
    83769CFF
    FF77A8FF
    FFCCAAFF
""".trimIndent()

@Composable
fun ProjectStartScreen(
    projectsDirectory: String,
    templateDirectory: String,
    onProjectReady: (ProjectRepository) -> Unit,
) {
    var projectsPath by remember(projectsDirectory) { mutableStateOf(projectsDirectory) }
    var projectName by remember { mutableStateOf("MyGame") }
    var screenWidth by remember { mutableStateOf("64") }
    var screenHeight by remember { mutableStateOf("64") }
    var sheetWidth by remember { mutableStateOf("128") }
    var sheetHeight by remember { mutableStateOf("128") }
    var paletteText by remember { mutableStateOf(defaultPalette) }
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

                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            StartSectionTitle("STARTER PALETTE")
                            Text("Opaque colors in RRGGBBAA format.", color = StartMuted, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                val picked = JColorChooser.showDialog(null, "Add Palette Color", java.awt.Color.WHITE)
                                if (picked != null) {
                                    val rgba = (picked.red shl 24) or (picked.green shl 16) or
                                        (picked.blue shl 8) or 0xff
                                    val colorLine = "%08X".format(rgba)
                                    paletteText = (paletteText.lines().filter(String::isNotBlank) + colorLine)
                                        .joinToString("\n")
                                    errorMessage = null
                                }
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StartAccent),
                        ) {
                            Text("Add color")
                        }
                    }
                    val palettePreview = remember(paletteText) {
                        runCatching { parsePalette(paletteText) }.getOrDefault(emptyList())
                    }
                    Row(
                        Modifier.fillMaxWidth()
                            .background(StartCardInset, RoundedCornerShape(6.dp))
                            .padding(8.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        palettePreview.take(32).forEach { rgba ->
                            val argb = (rgba ushr 8) or ((rgba and 0xff) shl 24)
                            Box(
                                Modifier.size(26.dp)
                                    .background(Color(argb), RoundedCornerShape(4.dp))
                                    .border(1.dp, StartBorder, RoundedCornerShape(4.dp)),
                            )
                        }
                        if (palettePreview.isEmpty()) {
                            Text("Add valid hex colors below to preview them.", color = StartMuted, fontSize = 12.sp)
                        }
                    }
                    OutlinedTextField(
                        value = paletteText,
                        onValueChange = { paletteText = it; errorMessage = null },
                        modifier = Modifier.fillMaxWidth().height(150.dp),
                        label = { Text("One color per line") },
                        supportingText = { Text("Use 6 or 8 hexadecimal digits; optional # prefix.") },
                        colors = startFieldColors(),
                    )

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
                                    val colors = parsePalette(paletteText)
                                    ProjectRepository.createProject(
                                        projectsDirectory = Paths.get(projectsPath.trim()),
                                        projectName = projectName,
                                        templateDirectory = Paths.get(templateDirectory),
                                        screenWidth = screenWidth.toInt(),
                                        screenHeight = screenHeight.toInt(),
                                        sheetWidth = sheetWidth.toInt(),
                                        sheetHeight = sheetHeight.toInt(),
                                        palette = colors,
                                    )
                                }.onSuccess(onProjectReady)
                                    .onFailure { errorMessage = it.message ?: "Could not create project." }
                            }
                        },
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

private fun parsePalette(text: String): List<Int> {
    val values = text.lineSequence()
        .map(String::trim)
        .filter(String::isNotEmpty)
        .mapIndexed { index, value ->
            val hex = value.removePrefix("#").removePrefix("0x")
            require(hex.length == 6 || hex.length == 8) {
                "Palette line ${index + 1} must contain 6 or 8 hexadecimal digits."
            }
            require(hex.all { it.digitToIntOrNull(16) != null }) {
                "Palette line ${index + 1} contains a non-hexadecimal character."
            }
            val rgba = if (hex.length == 6) "${hex}FF" else hex
            rgba.toLong(16).toInt()
        }
        .distinct()
        .toList()
    require(values.isNotEmpty()) { "Add at least one color to the initial palette." }
    require(values.size <= 256) { "A palette can contain at most 256 colors." }
    require(values.all { it and 0xff != 0 }) { "Palette colors must not be transparent." }
    return values
}
