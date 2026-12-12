package ide.compose.ui.tilemap

import org.junit.Test
import kotlin.test.assertEquals

class TileFlagsPanelTest {
    @Test
    fun usageLabelsStayReadableInTheInspector() {
        assertEquals("0 tiles", flagUsageLabel(0))
        assertEquals("1 tile", flagUsageLabel(1))
        assertEquals("3 tiles", flagUsageLabel(3))
    }
}
