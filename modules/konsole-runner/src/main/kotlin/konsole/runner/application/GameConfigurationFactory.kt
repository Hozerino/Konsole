package konsole.runner.application

import konsole.runner.domain.GameConfiguration
import java.util.Properties

internal object GameConfigurationFactory {
    fun from(
        properties: Properties,
        widthOverride: String? = null,
        heightOverride: String? = null,
    ): GameConfiguration {
        val width = (widthOverride ?: properties.getProperty("screen.width")
            ?: GameConfiguration.DEFAULT_WIDTH.toString()).toIntOrNull()
            ?: throw IllegalArgumentException("Game resolution width must be an integer.")
        val height = (heightOverride ?: properties.getProperty("screen.height")
            ?: GameConfiguration.DEFAULT_HEIGHT.toString()).toIntOrNull()
            ?: throw IllegalArgumentException("Game resolution height must be an integer.")
        return GameConfiguration(width, height)
    }
}
