package ide.compose.ui.workspace

import ide.compose.ui.components.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ide.compose.application.controller.ProjectStartController
import ide.compose.application.ports.ProjectWorkspace
import java.nio.file.Path
import java.nio.file.Paths
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ProjectStartScreen(
    projectsDirectory: String,
    controller: ProjectStartController,
    releaseVersion: String,
    initialMode: ProjectStartMode = ProjectStartMode.CHOOSE,
    onProjectReady: (ProjectWorkspace, Boolean) -> Unit,
    onOpenSettings: () -> Unit = {},
) {
    val draft = remember(projectsDirectory, initialMode) {
        NewProjectDraft(projectsDirectory).apply {
            mode = if (initialMode == ProjectStartMode.CREATE) ProjectStartMode.CREATE else ProjectStartMode.CHOOSE
        }
    }
    val scope = rememberCoroutineScope()

    fun openProject(
        path: Path,
        migrateLegacy: Boolean = false,
        openWithoutUpdating: Boolean = false,
    ) {
        runCatching {
            val requiresUpdate = controller.requiresMigration(path)
            if (!migrateLegacy && !openWithoutUpdating && requiresUpdate) {
                draft.pendingOpenPath = path.toString()
                draft.showMigrationDialog = true
                return
            }
            controller.openProject(path, migrateLegacy, openWithoutUpdating)
        }
            .onSuccess { project ->
                draft.openErrorMessage = null
                onProjectReady(project, migrateLegacy)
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

    Box(Modifier.fillMaxSize().background(studioTheme.colors.Desktop)) {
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
                    onOpenSettings = onOpenSettings,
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
                        onOpenSettings = onOpenSettings,
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 28.dp),
                    )
                }
            }
            StartStatusBar()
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
                    color = studioTheme.colors.Text,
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
                width = 480.dp,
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
                        "Open without updating",
                        onClick = {
                            val path = draft.pendingOpenPath?.let { Paths.get(it) }
                            draft.showMigrationDialog = false
                            draft.pendingOpenPath = null
                            if (path != null) openProject(path, openWithoutUpdating = true)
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
                    "This project uses an older format. Updating adds missing project files and " +
                        "settings while keeping existing code, assets, and configuration. It does " +
                        "not compile the game, so code that needs fixes for newer APIs can be " +
                        "edited after opening. You can also open it without updating and leave " +
                        "its files unchanged.",
                    color = studioTheme.colors.Text,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
            }
        }

    }
}
