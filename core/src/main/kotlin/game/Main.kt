package game

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.ScreenUtils
import com.badlogic.gdx.utils.viewport.FitViewport
import com.badlogic.gdx.utils.viewport.Viewport
import game.Game.K

class Main : ApplicationAdapter() {

    private val game = FakeGame()
    private lateinit var viewport: Viewport
    private lateinit var camera: OrthographicCamera

    companion object FPS {

        private val targetFps = 60
        private val fixedStepSeconds = 1f / targetFps
        private val fixedStepNanos = 1_000_000_000L / targetFps
        private var accumulator = 0f
    }

    private val shapeRenderer by lazy {
        ShapeRenderer().apply {
            // Allows switching between ShapeType.Filled and ShapeType.Line mid-frame
            setAutoShapeType(true)
        }
    }

    override fun create() {
        Game.renderer = shapeRenderer

        // 1. Use OrthographicCamera for 2D and pass it to FitViewport
        camera = OrthographicCamera()
        viewport = FitViewport(K.WIDTH, K.HEIGHT, camera)

        game.initialize()
    }

    override fun resize(width: Int, height: Int) {
        // 2. Pass the new window width & height; 'true' centers the camera at (128, 113)
        viewport.update(width, height, true)
    }

    override fun render() {
        val deltaTime = Gdx.graphics.deltaTime.coerceAtMost(0.25f)
        accumulator += deltaTime

        ScreenUtils.clear(Color.BLACK)

        viewport.apply()
        shapeRenderer.projectionMatrix = camera.combined

        shapeRenderer.begin(ShapeRenderer.ShapeType.Filled)

        while (accumulator >= fixedStepSeconds) {
            game.update()
            accumulator -= fixedStepSeconds
        }

        game.draw()

        shapeRenderer.end()
    }

    override fun dispose() {
        shapeRenderer.dispose()
    }
}

class FakeGame : Game {
    var dotX = (K.WIDTH/2).toInt()
    var dotY = (K.HEIGHT/2).toInt()

    var red = false

    override fun draw() {
        K.cls(Color.BLUE)
        K.dot(dotX, dotY, Color.RED)
        if (red) {
            K.circle(dotX, dotY, 5f, Color.RED)
        }
    }

    override fun update() {
        red = false
        if (K.btn(Game.Button.UP)) dotY++
        if (K.btn(Game.Button.DOWN)) dotY--
        if (K.btn(Game.Button.LEFT)) dotX--
        if (K.btn(Game.Button.RIGHT)) dotX++

        if (K.btn(Game.Button.A)) {
            red = true
        }
    }

    override fun initialize() {
        println("inits")
    }
}
