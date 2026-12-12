package konsole.runner.application

import konsole.runner.domain.GameConfiguration
import java.util.Properties

internal object GameConfigurationFactory {
    fun from(
        properties: Properties,
    ): GameConfiguration {
        val width = (properties.getProperty("screen.width")
            ?: GameConfiguration.DEFAULT_WIDTH.toString()).toIntOrNull()
            ?: throw IllegalArgumentException("Game resolution width must be an integer.")
        val height = (properties.getProperty("screen.height")
            ?: GameConfiguration.DEFAULT_HEIGHT.toString()).toIntOrNull()
            ?: throw IllegalArgumentException("Game resolution height must be an integer.")
        return GameConfiguration(width, height)
    }
}
