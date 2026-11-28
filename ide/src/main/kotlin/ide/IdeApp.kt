package ide

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.InputMultiplexer
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.ui.ButtonGroup
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener
import com.badlogic.gdx.utils.viewport.ScreenViewport
import com.kotcrab.vis.ui.VisUI
import com.kotcrab.vis.ui.widget.VisLabel
import com.kotcrab.vis.ui.widget.VisScrollPane
import com.kotcrab.vis.ui.widget.VisTable
import com.kotcrab.vis.ui.widget.VisTextArea
import com.kotcrab.vis.ui.widget.VisTextButton
import java.io.BufferedReader
import java.io.InputStreamReader
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

class IdeApp : ApplicationAdapter() {
    private lateinit var stage: Stage
    private lateinit var editor: VisTextArea
    private lateinit var output: VisTextArea
    private lateinit var status: VisLabel
    private lateinit var zoomLabel: VisLabel
    private lateinit var spriteInfoLabel: VisLabel
    private lateinit var runButton: VisTextButton
    private lateinit var stopButton: VisTextButton
    private lateinit var spriteEditor: SpriteSheetEditor
    private lateinit var palettePixel: Texture
    private lateinit var projectRoot: Path
    private lateinit var sourcePath: Path
    private lateinit var sheetPath: Path
    private val swatches = mutableListOf<ColorSwatch>()
    private var warmupProcess: Process? = null
    private var gameProcess: Process? = null
    private var runQueued = false

    override fun create() {
        VisUI.load()
        stage = Stage(ScreenViewport())
        val configuredRoot = System.getProperty("konsole.projectDir")
        projectRoot = Paths.get(configuredRoot ?: System.getProperty("user.dir"))
            .toAbsolutePath()
            .normalize()
        sourcePath = projectRoot.resolve("core/src/main/kotlin/game/FakeGame.kt")
        sheetPath = projectRoot.resolve("core/src/main/resources/game/sprites.png")
        require(Files.isRegularFile(sourcePath)) {
            "No Konsole project found at $projectRoot (expected ${sourcePath.fileName})"
        }
        require(Files.isRegularFile(sheetPath)) {
            "No sprite sheet found at $sheetPath"
        }

        editor = VisTextArea(Files.readString(sourcePath))
        output = VisTextArea("Ready. Save your code, then click Compile & Run.\n").apply {
            isDisabled = true
        }
        status = VisLabel("Editing ${sourcePath.fileName}")
        zoomLabel = VisLabel("Zoom 1x")
        spriteInfoLabel = VisLabel("Pixel X: - Y: - | Tile X: - Y: -")
        palettePixel = createUiPixel()
        spriteEditor = SpriteSheetEditor(
            Gdx.files.absolute(sheetPath.toString()),
            onZoomChanged = { zoom -> zoomLabel.setText("Zoom ${zoom}x") },
            onPixelHovered = { pixelX, pixelY ->
                spriteInfoLabel.setText(
                    if (pixelX == null || pixelY == null) {
                        "Pixel X: - Y: - | Tile X: - Y: -"
                    } else {
                        "Pixel X: $pixelX Y: $pixelY | Tile X: ${pixelX / 8} Y: ${pixelY / 8}"
                    }
                )
            }
        )
        spriteEditor.color = spriteEditor.paletteColors().firstOrNull() ?: 0x000000FF

        val saveButton = VisTextButton("Save")
        runButton = VisTextButton("Compile & Run")
        stopButton = VisTextButton("Stop").apply { isDisabled = true }
        val toolbar = VisTable()
        toolbar.add(saveButton).padRight(8f)
        toolbar.add(runButton).padRight(8f)
        toolbar.add(stopButton).padRight(16f)
        toolbar.add(status).growX().left()

        val codeTab = VisTextButton("Code", "toggle")
        val sheetTab = VisTextButton("Spritesheet", "toggle")
        val tabGroup = ButtonGroup<VisTextButton>()
        tabGroup.setMinCheckCount(1)
        tabGroup.setMaxCheckCount(1)
        tabGroup.add(codeTab)
        tabGroup.add(sheetTab)

        val editorScroll = VisScrollPane(editor).apply {
            setFadeScrollBars(false)
            setScrollbarsVisible(true)
            setForceScroll(false, true)
        }
        val codePanel = VisTable()
        codePanel.add(editorScroll).grow()

        val spritePanel = buildSpritePanel()
        spritePanel.isVisible = false

        val tabContent = Stack()
        tabContent.add(codePanel)
        tabContent.add(spritePanel)

        codeTab.addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) {
                if (codeTab.isChecked) {
                    codePanel.isVisible = true
                    spritePanel.isVisible = false
                    stage.scrollFocus = null
                }
            }
        })
        sheetTab.addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) {
                if (sheetTab.isChecked) {
                    codePanel.isVisible = false
                    spritePanel.isVisible = true
                    stage.keyboardFocus = null
                    stage.scrollFocus = null
                }
            }
        })

        val tabBar = VisTable()
        tabBar.left()
        tabBar.add(codeTab).padRight(4f)
        tabBar.add(sheetTab)

        val outputScroll = VisScrollPane(output).apply {
            setFadeScrollBars(false)
            setScrollbarsVisible(true)
            setForceScroll(false, true)
        }

        val content = VisTable()
        content.setFillParent(true)
        content.pad(12f)
        content.add(toolbar).growX().height(42f).row()
        content.add(VisLabel(sourcePath.toString())).left().growX().padTop(8f).row()
        content.add(tabBar).left().growX().padTop(8f).row()
        content.add(tabContent).grow().padTop(6f).row()
        content.add(VisLabel("Build output")).left().growX().padTop(8f).row()
        content.add(outputScroll).growX().height(190f).padTop(6f)
        stage.addActor(content)

        saveButton.addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) {
                saveAll()
            }
        })
        runButton.addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) {
                compileAndRun()
            }
        })
        stopButton.addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) {
                stopGame()
            }
        })

        Gdx.input.inputProcessor = InputMultiplexer(stage)
        warmProject()
    }

    private fun buildSpritePanel(): VisTable {
        val panel = VisTable()
        val tools = VisTable()
        tools.left()
        val toolGroup = ButtonGroup<VisTextButton>()
        toolGroup.setMinCheckCount(1)
        toolGroup.setMaxCheckCount(1)

        fun addTool(label: String, tool: SpriteSheetEditor.Tool) {
            val button = VisTextButton(label, "toggle")
            toolGroup.add(button)
            button.addListener(object : ChangeListener() {
                override fun changed(event: ChangeEvent?, actor: Actor?) {
                    if (button.isChecked) spriteEditor.tool = tool
                }
            })
            tools.add(button).padRight(4f)
        }

        addTool("Pencil", SpriteSheetEditor.Tool.PENCIL)
        addTool("Fill", SpriteSheetEditor.Tool.FILL)
        addTool("Line", SpriteSheetEditor.Tool.LINE)
        addTool("Circle", SpriteSheetEditor.Tool.CIRCLE)

        val fitButton = VisTextButton("Fit")
        fitButton.addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) {
                spriteEditor.fitToView()
            }
        })
        tools.add(fitButton).padLeft(12f)
        tools.add(zoomLabel).padLeft(12f).padRight(8f)
        tools.add(spriteInfoLabel).padLeft(8f)

        val body = VisTable()
        body.add(spriteEditor).grow().padRight(10f)
        body.add(buildPalettePanel()).width(180f).growY()

        panel.add(tools).growX().row()
        panel.add(body).grow().padTop(6f)
        return panel
    }

    private fun buildPalettePanel(): VisTable {
        val panel = VisTable()
        panel.top()
        panel.add(VisLabel("Palette")).left().padBottom(6f).row()

        val grid = VisTable()
        var column = 0
        for (color in spriteEditor.paletteColors()) {
            val swatch = ColorSwatch(color, palettePixel, ::selectColor)
            swatches.add(swatch)
            grid.add(swatch).size(28f).pad(2f)
            column++
            if (column % 4 == 0) grid.row()
        }
        val eraser = ColorSwatch(0, palettePixel, ::selectColor)
        swatches.add(eraser)
        grid.add(eraser).size(28f).pad(2f)
        column++
        if (column % 4 == 0) grid.row()

        val scroll = VisScrollPane(grid).apply {
            setFadeScrollBars(false)
            setScrollbarsVisible(true)
            setScrollingDisabled(true, false)
        }
        panel.add(scroll).grow().row()
        panel.add(VisLabel("Wheel: zoom\nSpace + drag: pan")).left().padTop(8f)

        selectColor(spriteEditor.color)
        return panel
    }

    private fun selectColor(color: Int) {
        spriteEditor.color = color
        swatches.forEach { swatch -> swatch.selected = swatch.color == color }
    }

    private fun saveAll(): Boolean {
        var saved = true
        var sheetSaved = false
        try {
            Files.writeString(sourcePath, editor.text)
        } catch (error: Exception) {
            status.setText("Could not save source")
            appendOutput("Save failed: ${error.message}\n")
            saved = false
        }

        if (spriteEditor.isDirty) {
            val sheetError = spriteEditor.save()
            if (sheetError != null) {
                status.setText("Could not save spritesheet")
                appendOutput("Spritesheet save failed: ${sheetError.message}\n")
                saved = false
            } else {
                sheetSaved = true
            }
        }

        if (saved) {
            status.setText(
                if (sheetSaved) "Saved ${sourcePath.fileName} and ${sheetPath.fileName}"
                else "Saved ${sourcePath.fileName}"
            )
        }
        return saved
    }

    private fun compileAndRun() {
        if (gameProcess != null || runQueued) return
        if (!saveAll()) return

        if (warmupProcess != null) {
            runQueued = true
            runButton.isDisabled = true
            status.setText("Run queued; preparing project...")
            appendOutput("Run queued until the initial compile finishes.\n")
            return
        }

        launchGame()
    }

    private fun warmProject() {
        status.setText("Preparing project in background...")
        appendOutput("Starting background compile while you edit.\n")
        startGradle(
            task = ":lwjgl3:compileKotlin",
            processName = "konsole-gradle-warmup",
            onStarted = { warmupProcess = it },
            onFinished = { process, exitCode ->
                if (warmupProcess !== process) return@startGradle
                warmupProcess = null
                status.setText(if (exitCode == 0) "Project ready" else "Preparation failed (exit $exitCode)")
                appendOutput(
                    if (exitCode == 0) "Project is ready to run.\n"
                    else "Background compile failed (exit $exitCode).\n"
                )
                if (runQueued) {
                    runQueued = false
                    runButton.isDisabled = false
                    launchGame()
                }
            }
        )
    }

    private fun launchGame() {
        if (!saveAll()) {
            runButton.isDisabled = false
            return
        }
        output.text = "Starting Gradle: compile and run game...\n"
        status.setText("Building and launching...")
        runButton.isDisabled = true
        stopButton.isDisabled = false

        startGradle(
            task = ":lwjgl3:run",
            processName = "konsole-gradle-run",
            onStarted = { gameProcess = it },
            onFinished = { process, exitCode ->
                if (gameProcess === process) {
                    gameProcess = null
                    runButton.isDisabled = false
                    stopButton.isDisabled = true
                    status.setText(if (exitCode == 0) "Game closed" else "Build/run failed (exit $exitCode)")
                }
            }
        )
    }

    private fun startGradle(
        task: String,
        processName: String,
        onStarted: (Process?) -> Unit,
        onFinished: (Process?, Int) -> Unit
    ) {
        val command = if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
            mutableListOf("cmd.exe", "/c", "gradlew.bat", task, "--console=plain")
        } else {
            mutableListOf("./gradlew", task, "--console=plain")
        }
        if (java.lang.Boolean.getBoolean("konsole.offline")) {
            command.add("--offline")
        }
        try {
            val processBuilder = ProcessBuilder(command)
                .directory(projectRoot.toFile())
                .redirectErrorStream(true)
            System.getProperty("konsole.gradleUserHome")?.let {
                processBuilder.environment()["GRADLE_USER_HOME"] = it
            }
            val process = processBuilder.start()
            onStarted(process)
            Thread({
                val exitCode = try {
                    BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
                        while (true) {
                            val line = reader.readLine() ?: break
                            Gdx.app.postRunnable { appendOutput("$line\n") }
                        }
                    }
                    process.waitFor()
                } catch (error: Exception) {
                    Gdx.app.postRunnable { appendOutput("Build process failed: ${error.message}\n") }
                    -1
                }
                Gdx.app.postRunnable { onFinished(process, exitCode) }
            }, processName).apply {
                isDaemon = true
                start()
            }
        } catch (error: Exception) {
            status.setText("Could not start Gradle")
            appendOutput("Could not start Gradle: ${error.message}\n")
            onStarted(null)
            onFinished(null, -1)
        }
    }

    private fun stopGame() {
        val process = gameProcess ?: return
        status.setText("Stopping game...")
        process.toHandle().descendants().forEach { child -> child.destroy() }
        process.destroy()
        stopButton.isDisabled = true
    }

    private fun appendOutput(text: String) {
        val combined = output.text + text
        output.text = if (combined.length > MAX_OUTPUT_LENGTH) {
            combined.takeLast(MAX_OUTPUT_LENGTH)
        } else {
            combined
        }
        output.cursorPosition = output.text.length
    }

    private fun createUiPixel(): Texture {
        val pixmap = Pixmap(1, 1, Pixmap.Format.RGBA8888)
        pixmap.drawPixel(0, 0, 0xFFFFFFFF.toInt())
        val texture = Texture(pixmap)
        pixmap.dispose()
        return texture
    }

    override fun render() {
        Gdx.gl.glClearColor(0.12f, 0.13f, 0.16f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        stage.act(Gdx.graphics.deltaTime)
        stage.draw()
    }

    override fun resize(width: Int, height: Int) {
        stage.viewport.update(width, height, true)
    }

    override fun dispose() {
        listOfNotNull(warmupProcess, gameProcess).forEach { process ->
            process.toHandle().descendants().forEach { child -> child.destroy() }
            process.destroy()
        }
        if (::spriteEditor.isInitialized) spriteEditor.dispose()
        if (::palettePixel.isInitialized) palettePixel.dispose()
        stage.dispose()
        VisUI.dispose()
    }

    private companion object {
        const val MAX_OUTPUT_LENGTH = 50_000
    }
}
