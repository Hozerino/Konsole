package game

import konsole.Framebuffer
import konsole.Game
import konsole.Graphics
import konsole.Input
import konsole.Palette
import konsole.PaletteFormat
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

    @Test
    fun starterGameDrawsPlayerWithoutASpritesheet() {
        Palette.load(PaletteFormat.DEFAULT)
        try {
            val framebuffer = Framebuffer(64, 64)
            val game = FakeGame(Graphics(framebuffer), Input { false })

            game.initialize()
            game.draw()

            assertEquals(Palette.resolve("BACKGROUND"), framebuffer.getPixel(0, 0))
            assertEquals(Palette.resolve("PLAYER"), framebuffer.getPixel(31, 31))
        } finally {
            Palette.reset()
        }
    }
}
