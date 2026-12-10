package konsole.runner

import konsole.runner.domain.FixedStepGameLoop
import kotlin.test.Test
import kotlin.test.assertEquals

class FixedStepGameLoopTest {
    @Test
    fun advancesOnlyForCompleteFixedSteps() {
        val loop = FixedStepGameLoop()
        var updates = 0

        assertEquals(1, loop.advance(1f / 60f) { updates++ })
        assertEquals(2, loop.advance(2f / 60f) { updates++ })
        assertEquals(3, updates)
    }

    @Test
    fun capsCatchUpUpdatesAndDropsExcessBacklog() {
        val loop = FixedStepGameLoop()
        var updates = 0

        assertEquals(5, loop.advance(1f) { updates++ })
        assertEquals(0, loop.advance(0f) { updates++ })
        assertEquals(5, updates)
    }
}
