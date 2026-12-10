package konsole.runner.domain

data class GameConfiguration(val width: Int, val height: Int) {
    init {
        require(width in MIN_RESOLUTION..MAX_RESOLUTION && height in MIN_RESOLUTION..MAX_RESOLUTION) {
            "Game resolution must be between $MIN_RESOLUTION and $MAX_RESOLUTION pixels."
        }
    }

    companion object {
        const val DEFAULT_WIDTH = 64
        const val DEFAULT_HEIGHT = 64
        private const val MIN_RESOLUTION = 1
        private const val MAX_RESOLUTION = 8192
    }
}
