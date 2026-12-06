package konsole.runner

import konsole.Game
import kotlin.test.Test
import kotlin.test.assertEquals

class GameConstructionTest {
    @Test
    fun gameLifecycleMethodsTakeNoDependencies() {
        for (name in listOf("initialize", "update", "draw")) {
            val method = Game::class.java.getMethod(name)
            assertEquals(0, method.parameterCount, "$name should not declare parameters")
        }
    }
}
