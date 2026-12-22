package ide.compose.application.ports

import ide.compose.domain.ProjectSettings

/** Project resolution, map-size, and properties-file configuration. */
interface ProjectConfiguration {
    fun readSettings(): ProjectSettings
    fun saveSettings(settings: ProjectSettings)
    fun saveProjectProperties(content: String): ProjectSettings
}
