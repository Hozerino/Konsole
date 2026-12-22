package ide.compose.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ide.compose.domain.ProjectPropertiesDocument

internal enum class SettingsTab(val label: String) {
    Theme("Theme"),
    Colors("Colors"),
    Fonts("Fonts"),
    Preview("Preview"),
    Project("Project"),
}

/**
 * Shared theme customization dialog opened from the top Settings button on
 * both the start screen and the editor window. Edits stay in a local draft
 * with a live preview until Apply; Cancel discards them.
 */
@Composable
internal fun ThemeSettingsDialog(
    currentSettings: StudioThemeSettings,
    onCancel: () -> Unit,
    onApply: (StudioThemeSettings) -> Unit,
    projectProperties: ProjectPropertiesDocument? = null,
    onSaveProjectProperties: ((String) -> String?)? = null,
    projectNeedsUpdate: Boolean = false,
    onForceUpdateProject: (() -> String?)? = null,
) {
    var draft by remember { mutableStateOf(currentSettings.sanitized()) }
    var tab by remember { mutableStateOf(SettingsTab.Theme) }
    var advancedColors by remember { mutableStateOf(false) }
    var projectDraft by remember(projectProperties?.path) {
        mutableStateOf(projectProperties?.content.orEmpty())
    }
    var projectError by remember { mutableStateOf<String?>(null) }
    var confirmingForceUpdate by remember(projectProperties?.path) { mutableStateOf(false) }
    var forceUpdateError by remember(projectProperties?.path) { mutableStateOf<String?>(null) }
    val base = StudioThemes.resolve(draft.baseId)
    val previewTheme = remember(draft) { StudioThemeResolver.resolve(draft) }
    val tabs = if (projectProperties != null) {
        SettingsTab.entries
    } else {
        SettingsTab.entries.filter { it != SettingsTab.Project }
    }
    val currentTab = if (tab == SettingsTab.Project && projectProperties == null) {
        SettingsTab.Theme
    } else {
        tab
    }

    StudioDialog(
        title = "Settings",
        onDismissRequest = onCancel,
        width = 860.dp,
        actions = {
            StudioButton(
                "Reset",
                onClick = {
                    if (currentTab == SettingsTab.Project) {
                        projectDraft = projectProperties?.content.orEmpty()
                        projectError = null
                        confirmingForceUpdate = false
                        forceUpdateError = null
                    } else {
                        draft = draft.resetToPresetDefaults()
                    }
                },
                variant = StudioButtonVariant.Ghost,
            )
            Spacer(Modifier.weight(1f))
            StudioButton("Cancel", onClick = onCancel, variant = StudioButtonVariant.Ghost)
            StudioButton(
                "Apply",
                onClick = {
                    val document = projectProperties
                    val saveError = if (document != null && projectDraft != document.content) {
                        onSaveProjectProperties?.invoke(projectDraft)
                    } else {
                        null
                    }
                    if (saveError != null) {
                        projectError = saveError
                    } else {
                        onApply(draft.sanitized())
                    }
                },
                variant = StudioButtonVariant.Primary,
            )
        },
    ) {
        StudioSegmentedControl(
            labels = tabs.map { it.label },
            selectedIndex = tabs.indexOf(currentTab).coerceAtLeast(0),
            onSelect = { tab = tabs[it] },
        )
        Row(
            Modifier.fillMaxWidth().height(430.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (currentTab) {
                    SettingsTab.Theme -> ThemeSettingsTab(
                        draft = draft,
                        previewTheme = previewTheme,
                        onDraftChange = { draft = it },
                    )
                    SettingsTab.Colors -> ColorsSettingsTab(
                        draft = draft,
                        base = base,
                        previewTheme = previewTheme,
                        advanced = advancedColors,
                        onModeChange = { advancedColors = it },
                        onDraftChange = { draft = it },
                    )
                    SettingsTab.Fonts -> FontsSettingsTab(
                        draft = draft,
                        onDraftChange = { draft = it },
                    )
                    SettingsTab.Preview -> PreviewSettingsTab(
                        draft = draft,
                        base = base,
                        previewTheme = previewTheme,
                    )
                    SettingsTab.Project -> {
                        val document = projectProperties
                        if (document != null) {
                            ProjectSettingsTab(
                                document = document,
                                content = projectDraft,
                                error = projectError,
                                projectNeedsUpdate = projectNeedsUpdate,
                                forceUpdateAvailable = onForceUpdateProject != null,
                                forceUpdateError = forceUpdateError,
                                confirmingForceUpdate = confirmingForceUpdate,
                                onContentChange = { content ->
                                    projectDraft = content
                                    projectError = null
                                },
                                onRequestForceUpdate = {
                                    confirmingForceUpdate = true
                                    forceUpdateError = null
                                },
                                onCancelForceUpdate = {
                                    confirmingForceUpdate = false
                                    forceUpdateError = null
                                },
                                onConfirmForceUpdate = {
                                    val updateError = onForceUpdateProject?.invoke()
                                    confirmingForceUpdate = false
                                    forceUpdateError = updateError
                                },
                            )
                        }
                    }
                }
            }
            Column(Modifier.width(272.dp).fillMaxHeight()) {
                ThemePreviewPanel(
                    theme = previewTheme,
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                )
            }
        }
    }
}
