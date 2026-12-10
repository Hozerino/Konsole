package konsole.runner

import java.util.Properties
import konsole.runner.application.GameConfigurationFactory
import konsole.runner.domain.GameConfiguration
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

        assertEquals(GameConfiguration(320, 180), GameConfigurationFactory.from(configuration))
        assertEquals(
            GameConfiguration(640, 360),
            GameConfigurationFactory.from(configuration, "640", "360"),
        )
    }

    @Test
    fun usesDefaultResolutionAndRejectsInvalidConfiguration() {
        assertEquals(GameConfiguration(64, 64), GameConfigurationFactory.from(Properties()))
        assertFailsWith<IllegalArgumentException> {
            GameConfigurationFactory.from(Properties().apply { setProperty("screen.width", "wide") })
        }
        assertFailsWith<IllegalArgumentException> {
            GameConfigurationFactory.from(Properties().apply { setProperty("screen.width", "9000") })
        }
    }
}
