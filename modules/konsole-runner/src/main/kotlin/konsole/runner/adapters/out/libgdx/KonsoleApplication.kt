package konsole.runner.adapters.out.libgdx

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.utils.ScreenUtils
import com.badlogic.gdx.utils.viewport.FitViewport
import com.badlogic.gdx.utils.viewport.Viewport
import konsole.Framebuffer
import konsole.Graphics
import konsole.runner.application.GameSession
import konsole.runner.application.ports.GameContentPort
import konsole.runner.domain.FixedStepGameLoop
import konsole.runner.domain.GameConfiguration

/** LibGDX adapter that hosts a game session and presents its framebuffer. */
internal class KonsoleApplication(
    private val content: GameContentPort,
    configuration: GameConfiguration,
) : ApplicationAdapter() {
    private val framebuffer = Framebuffer(configuration.width, configuration.height)
    private val gameLoop = FixedStepGameLoop()
    private val input = KeyboardInput()
    private var session: GameSession? = null
    private var batch: SpriteBatch? = null
    private var renderer: FramebufferRenderer? = null
    private var viewport: Viewport? = null
    private var camera: OrthographicCamera? = null

    override fun create() {
        val gameCamera = OrthographicCamera()
        val gameViewport = FitViewport(framebuffer.width.toFloat(), framebuffer.height.toFloat(), gameCamera)
        val gameBatch = SpriteBatch()
        val gameRenderer = FramebufferRenderer(framebuffer)
        camera = gameCamera
        viewport = gameViewport
        batch = gameBatch
        renderer = gameRenderer

        val sheet = SpriteSheetLoader.load("game/sprites.png", assetsDirectory = content.assetsDirectory())
        val map = TileMapLoader.load(content.assetsDirectory(), content.gameProperties())
        TileFlagsLoader.load(content.assetsDirectory())
        val graphics = Graphics(framebuffer, sheet, map)
        val gameSession = GameSession.open(content, graphics, input)
        session = gameSession
        gameSession.game.initialize()
    }

    override fun resize(width: Int, height: Int) {
        viewport?.update(width, height, true)
    }

    override fun render() {
        val activeSession = checkNotNull(session) { "Game session has not been initialized." }
        val activeBatch = checkNotNull(batch)
        val activeRenderer = checkNotNull(renderer)
        val activeViewport = checkNotNull(viewport)
        val activeCamera = checkNotNull(camera)

        gameLoop.advance(Gdx.graphics.deltaTime) { activeSession.game.update() }
        activeSession.game.draw()
        ScreenUtils.clear(Color.BLACK)
        activeViewport.apply()
        activeBatch.projectionMatrix = activeCamera.combined
        activeRenderer.upload()
        activeRenderer.render(activeBatch)
    }

    override fun dispose() {
        batch?.dispose()
        renderer?.dispose()
        val activeSession = session
        if (activeSession != null) {
            activeSession.close()
        } else {
            content.close()
        }
    }
}
