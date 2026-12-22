package ide.compose.application.ports

import ide.compose.domain.ProjectSettings


interface ProjectConfiguration {
    fun readSettings(): ProjectSettings
    fun saveSettings(settings: ProjectSettings)
    fun saveProjectProperties(content: String): ProjectSettings
}
