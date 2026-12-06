package game

import konsole.Game
import konsole.Graphics
import konsole.Input
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FakeGameConstructionTest {
    @Test
    fun starterGameAcceptsInjectedGraphicsAndInput() {
        val gameClass = FakeGame::class.java

        assertTrue(Game::class.java.isAssignableFrom(gameClass))
        val constructor = gameClass.getDeclaredConstructor(Graphics::class.java, Input::class.java)
        assertEquals(
            listOf(Graphics::class.java, Input::class.java),
            constructor.parameterTypes.toList(),
        )
    }
}
