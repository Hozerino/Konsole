package konsole.runner

import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GameResolutionTest {
    @Test
    fun usesProjectResolutionAndSupportsSystemPropertyOverrides() {
        val configuration = Properties().apply {
            setProperty("screen.width", "320")
            setProperty("screen.height", "180")
        }

        assertEquals(320 to 180, Main.resolveGameResolution(configuration))
        assertEquals(640 to 360, Main.resolveGameResolution(configuration, "640", "360"))
    }

    @Test
    fun usesDefaultResolutionAndRejectsInvalidConfiguration() {
        assertEquals(64 to 64, Main.resolveGameResolution(Properties()))
        assertFailsWith<IllegalArgumentException> {
            Main.resolveGameResolution(Properties().apply { setProperty("screen.width", "wide") })
        }
        assertFailsWith<IllegalArgumentException> {
            Main.resolveGameResolution(Properties().apply { setProperty("screen.width", "9000") })
        }
    }
}
