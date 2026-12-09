package konsole.runner

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.utils.ScreenUtils
import com.badlogic.gdx.utils.viewport.FitViewport
import com.badlogic.gdx.utils.viewport.Viewport
import konsole.Framebuffer
import konsole.Game
import konsole.Graphics
import konsole.Input
import konsole.Palette
import kotlin.math.min
import java.util.Properties

/**
 * libGDX adapter for the fantasy console.
 *
 * It owns the platform-independent [Framebuffer], runs the fixed-step game
 * loop, and hands the pixel matrix to [FramebufferRenderer] once per frame.
 */
class Main internal constructor(private val cartridge: GameCartridge? = null) : ApplicationAdapter() {
    private val gameResolution = readGameResolution(cartridge?.classLoader)
    private val framebuffer = Framebuffer(gameResolution.first, gameResolution.second)
    private lateinit var graphics: Graphics
    private lateinit var game: Game
    private val input = KeyboardInput()

    private lateinit var viewport: Viewport
    private lateinit var camera: OrthographicCamera
    private lateinit var batch: SpriteBatch
    private lateinit var renderer: FramebufferRenderer

    private var accumulator = 0f

    private fun createGame(graphics: Graphics, input: Input): Game {
        if (cartridge != null) {
            cartridge.loadPalette()
            return cartridge.createGame(graphics, input)
        }
        Palette.loadFromClasspath("/game/palette.txt")
        val gameClassName = System.getProperty("konsole.gameClass", "game.FakeGame")
        val gameClass = Class.forName(gameClassName)
        val constructor = try {
            gameClass.getDeclaredConstructor(Graphics::class.java, Input::class.java)
        } catch (error: NoSuchMethodException) {
            throw IllegalArgumentException(
                "$gameClassName must declare a constructor with (Graphics, Input) parameters.",
                error,
            )
        }
        return constructor.newInstance(graphics, input) as? Game
            ?: throw IllegalArgumentException("$gameClassName does not implement konsole.Game")
    }

    companion object {
        const val DEFAULT_WIDTH = 64
        const val DEFAULT_HEIGHT = 64

        private const val TARGET_FPS = 60
        private const val FIXED_STEP_SECONDS = 1f / TARGET_FPS
        private const val MAX_FRAME_TIME = 0.25f
        private const val MAX_UPDATES_PER_FRAME = 5

        private fun readGameResolution(classLoader: ClassLoader? = null): Pair<Int, Int> {
            val configuration = Properties()
            (classLoader?.getResourceAsStream("game/konsole.properties")
                ?: Main::class.java.getResourceAsStream("/game/konsole.properties"))?.use {
                configuration.load(it)
            }
            return resolveGameResolution(
                configuration,
                System.getProperty("konsole.width"),
                System.getProperty("konsole.height"),
            )
        }

        internal fun resolveGameResolution(
            configuration: Properties,
            widthOverride: String? = null,
            heightOverride: String? = null,
        ): Pair<Int, Int> {
            val width = (widthOverride ?: configuration.getProperty("screen.width") ?: DEFAULT_WIDTH.toString())
                .toIntOrNull()
                ?: throw IllegalArgumentException("Game resolution width must be an integer.")
            val height = (heightOverride ?: configuration.getProperty("screen.height") ?: DEFAULT_HEIGHT.toString())
                .toIntOrNull()
                ?: throw IllegalArgumentException("Game resolution height must be an integer.")
            require(width in 1..8192 && height in 1..8192) {
                "Game resolution must be between 1 and 8192 pixels."
            }
            return width to height
        }
    }

    override fun create() {
        camera = OrthographicCamera()
        viewport = FitViewport(framebuffer.width.toFloat(), framebuffer.height.toFloat(), camera)
        batch = SpriteBatch()
        renderer = FramebufferRenderer(framebuffer)
        graphics = Graphics(framebuffer, SpriteSheetLoader.load("game/sprites.png"))
        game = createGame(graphics, input)
        game.initialize()
    }

    override fun resize(width: Int, height: Int) {
        viewport.update(width, height, true)
    }

    override fun render() {
        accumulator += min(Gdx.graphics.deltaTime, MAX_FRAME_TIME)

        var updates = 0
        while (accumulator >= FIXED_STEP_SECONDS && updates < MAX_UPDATES_PER_FRAME) {
            game.update()
            accumulator -= FIXED_STEP_SECONDS
            updates++
        }
        if (updates == MAX_UPDATES_PER_FRAME) {
            // Drop the backlog instead of spiralling on a slow frame.
            accumulator = 0f
        }

        game.draw()

        ScreenUtils.clear(Color.BLACK)
        viewport.apply()
        batch.projectionMatrix = camera.combined
        renderer.upload()
        renderer.render(batch)
    }

    override fun dispose() {
        batch.dispose()
        renderer.dispose()
        cartridge?.close()
    }
}
