package konsole.runner.domain

import kotlin.math.min

/** Advances game logic at a fixed rate while bounding catch-up work per frame. */
class FixedStepGameLoop(
    targetFps: Int = DEFAULT_TARGET_FPS,
    private val maxFrameTime: Float = DEFAULT_MAX_FRAME_TIME,
    private val maxUpdatesPerFrame: Int = DEFAULT_MAX_UPDATES_PER_FRAME,
) {
    private val fixedStepSeconds: Float
    private var accumulator = 0f

    init {
        require(targetFps > 0) { "Target FPS must be positive." }
        require(maxFrameTime > 0f) { "Maximum frame time must be positive." }
        require(maxUpdatesPerFrame > 0) { "Maximum updates per frame must be positive." }
        fixedStepSeconds = 1f / targetFps
    }

    fun advance(deltaSeconds: Float, update: () -> Unit): Int {
        accumulator += min(deltaSeconds.coerceAtLeast(0f), maxFrameTime)
        var updates = 0
        while (accumulator >= fixedStepSeconds && updates < maxUpdatesPerFrame) {
            update()
            accumulator -= fixedStepSeconds
            updates++
        }
        if (updates == maxUpdatesPerFrame) {
            accumulator = 0f
        }
        return updates
    }

    private companion object {
        const val DEFAULT_TARGET_FPS = 60
        const val DEFAULT_MAX_FRAME_TIME = 0.25f
        const val DEFAULT_MAX_UPDATES_PER_FRAME = 5
    }
}
