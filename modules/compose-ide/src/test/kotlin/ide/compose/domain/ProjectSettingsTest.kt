package ide.compose.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class ProjectSettingsTest {
    @Test
    fun defaultMapCoversOneScreenOfTiles() {
        assertEquals(8, ProjectSettings.defaultMapTiles(64))
        assertEquals(40, ProjectSettings.defaultMapTiles(320))
        assertEquals(23, ProjectSettings.defaultMapTiles(180))
    }
}
