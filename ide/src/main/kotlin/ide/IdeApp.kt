package ide

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.InputMultiplexer
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.NinePatch
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.ui.ButtonGroup
import com.badlogic.gdx.scenes.scene2d.ui.Dialog
import com.badlogic.gdx.scenes.scene2d.ui.Stack
import com.badlogic.gdx.scenes.scene2d.utils.Drawable
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener
import com.badlogic.gdx.scenes.scene2d.InputEvent
import com.badlogic.gdx.scenes.scene2d.InputListener
import com.badlogic.gdx.utils.viewport.ScreenViewport
import com.kotcrab.vis.ui.VisUI
import com.kotcrab.vis.ui.widget.VisLabel
import com.kotcrab.vis.ui.widget.VisScrollPane
import com.kotcrab.vis.ui.widget.VisTable
import com.kotcrab.vis.ui.widget.VisTextArea
import com.kotcrab.vis.ui.widget.VisTextField
import com.kotcrab.vis.ui.widget.VisTextButton
import konsole.Colors
import java.io.BufferedReader
import java.io.InputStreamReader
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.Locale
import java.util.Properties

class IdeApp : ApplicationAdapter() {
    private lateinit var stage: Stage
    private lateinit var editor: VisTextArea
    private lateinit var codeScrollPane: VisScrollPane
    private lateinit var output: VisTextArea
    private lateinit var status: VisLabel
    private lateinit var zoomLabel: VisLabel
    private lateinit var spriteInfoLabel: VisLabel
    private lateinit var paletteInfoLabel: VisLabel
    private lateinit var removePaletteColorButton: VisTextButton
    private lateinit var runButton: VisTextButton
    private lateinit var stopButton: VisTextButton
    private lateinit var releaseButton: VisTextButton
    private lateinit var spriteEditor: SpriteSheetEditor
    private lateinit var palettePixel: Texture
    private lateinit var projectRoot: Path
    private lateinit var sourcePath: Path
    private lateinit var sheetPath: Path
    private lateinit var palettePath: Path
    private lateinit var paletteGrid: VisTable
    private val swatches = mutableListOf<ColorSwatch>()
    private val paletteColors = mutableListOf<Int>()
    private val uiTextures = mutableListOf<Texture>()
    private var editorPreferredRows = 0
    private var paletteDirty = false
    private var stagedSpritesheetPath: Path? = null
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
        palettePath = projectRoot.resolve("core/src/main/resources/game/palette.txt")
        require(Files.isRegularFile(sourcePath)) {
            "No Konsole project found at $projectRoot (expected ${sourcePath.fileName})"
        }
        require(Files.isRegularFile(sheetPath)) {
            "No sprite sheet found at $sheetPath"
        }

        editor = VisTextArea(Files.readString(sourcePath))
        applyDarkTextStyle(editor)
        output = VisTextArea("Ready. Save your code, then click Compile & Run.\n").apply {
            isDisabled = true
        }
        applyDarkTextStyle(output)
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
            },
            onPixelsChanged = ::updatePaletteInfo
        )
        val palette = PaletteStore.load(palettePath, spriteEditor.usedColors())
        paletteColors.addAll(palette.colors)
        paletteDirty = palette.needsSave
        spriteEditor.setAllowedColors(paletteColors)
        spriteEditor.color = paletteColors.firstOrNull() ?: Colors.BLACK
        if (palette.addedSheetColors > 0) {
            appendOutput("Added ${palette.addedSheetColors} existing spritesheet color(s) to the palette.\n")
        }

        val saveButton = VisTextButton("Save")
        runButton = VisTextButton("Compile & Run")
        stopButton = VisTextButton("Stop").apply { isDisabled = true }
        releaseButton = VisTextButton("Generate Release")
        val toolbar = VisTable()
        toolbar.background(panelDrawable("1B2430", "354354"))
        toolbar.pad(6f)
        toolbar.add(saveButton).padRight(8f)
        toolbar.add(runButton).padRight(8f)
        toolbar.add(stopButton).padRight(16f)
        toolbar.add(status).growX().left()
        toolbar.add(releaseButton).right()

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
            setForceScroll(false, false)
            setScrollingDisabled(true, false)
        }
        codeScrollPane = editorScroll
        focusScrollOnHover(editorScroll)
        updateCodeEditorHeight()
        val codePanel = VisTable()
        codePanel.background(panelDrawable("151B23", "354354"))
        codePanel.pad(8f)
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
        tabBar.background(panelDrawable("1B2430", "354354"))
        tabBar.pad(5f)
        tabBar.add(codeTab).padRight(4f)
        tabBar.add(sheetTab)

        val outputScroll = VisScrollPane(output).apply {
            setFadeScrollBars(false)
            setScrollbarsVisible(true)
            setForceScroll(false, true)
        }
        focusScrollOnHover(outputScroll)

        val outputPanel = VisTable()
        outputPanel.background(panelDrawable("151B23", "354354"))
        outputPanel.pad(8f)
        outputPanel.add(outputScroll).grow()

        val content = VisTable()
        content.setFillParent(true)
        content.pad(12f)
        content.background(panelDrawable("10151C", "263341"))
        content.add(toolbar).growX().height(42f).row()
        val projectLocation = VisTable()
        projectLocation.background(panelDrawable("151B23", "354354"))
        projectLocation.pad(8f)
        projectLocation.add(VisLabel("PROJECT")).left().padRight(12f)
        projectLocation.add(VisLabel(sourcePath.toString())).left().growX()
        content.add(projectLocation).growX().padTop(8f).row()
        content.add(tabBar).left().growX().padTop(8f).row()
        content.add(tabContent).grow().padTop(6f).row()
        content.add(VisLabel("BUILD OUTPUT")).left().growX().padTop(8f).row()
        content.add(outputPanel).growX().height(190f).padTop(6f)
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
        releaseButton.addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) {
                confirmGenerateRelease()
            }
        })

        Gdx.input.inputProcessor = InputMultiplexer(stage)
        warmProject()
    }

    private fun buildSpritePanel(): VisTable {
        val panel = VisTable()
        panel.background(panelDrawable("151B23", "354354"))
        panel.pad(8f)
        val tools = VisTable()
        tools.background(panelDrawable("1B2430", "354354"))
        tools.pad(6f)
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
        addTool("Select", SpriteSheetEditor.Tool.SELECT)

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
        body.background(panelDrawable("151B23", "354354"))
        body.pad(8f)
        body.add(spriteEditor).grow().padRight(10f)
        body.add(buildPalettePanel()).width(180f).growY()

        panel.add(tools).growX().row()
        panel.add(body).grow().padTop(6f)
        return panel
    }

    private fun buildPalettePanel(): VisTable {
        val panel = VisTable()
        panel.background(panelDrawable("111820", "354354"))
        panel.pad(8f)
        panel.top()
        panel.add(VisLabel("Palette")).left().padBottom(6f).row()

        paletteGrid = VisTable()
        refreshPaletteGrid()

        val scroll = VisScrollPane(paletteGrid).apply {
            setFadeScrollBars(false)
            setScrollbarsVisible(true)
            setScrollingDisabled(true, false)
        }

        val colorInput = VisTextField("")
        val addButton = VisTextButton("Add")
        addButton.addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) {
                val color = PaletteStore.parseColor(colorInput.text)
                if (color == null) {
                    status.setText("Enter a color as RRGGBB or RRGGBBAA")
                    return
                }
                if (paletteColors.contains(color)) {
                    status.setText("That color is already in the palette")
                    return
                }
                paletteColors.add(color)
                paletteDirty = true
                spriteEditor.setAllowedColors(paletteColors)
                refreshPaletteGrid()
                selectColor(color)
                colorInput.text = ""
            }
        })
        removePaletteColorButton = VisTextButton("Remove selected")
        removePaletteColorButton.addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) {
                val color = spriteEditor.color
                if (paletteColors.size <= 1 || color !in paletteColors) {
                    status.setText("Select a palette color to remove; keep at least one")
                    return
                }
                if (color in spriteEditor.usedColors()) {
                    status.setText("Recolor the selected color's pixels before removing it")
                    return
                }
                paletteColors.remove(color)
                paletteDirty = true
                spriteEditor.setAllowedColors(paletteColors)
                refreshPaletteGrid()
                selectColor(paletteColors.first())
            }
        })

        panel.add(scroll).grow().row()
        panel.add(colorInput).growX().padTop(6f).row()
        panel.add(addButton).growX().padTop(4f).row()
        panel.add(removePaletteColorButton).growX().padTop(4f).row()
        paletteInfoLabel = VisLabel("")
        panel.add(paletteInfoLabel).growX().left().padTop(4f).row()
        panel.add(VisLabel("Add RRGGBB or RRGGBBAA")).left().padTop(4f).row()
        panel.add(VisLabel("Wheel: zoom\nSpace + drag: pan\nCtrl+Z/Y: undo/redo\nCtrl+X/C/V: cut/copy/paste")).left().padTop(8f)

        selectColor(spriteEditor.color)
        return panel
    }

    private fun refreshPaletteGrid() {
        swatches.clear()
        paletteGrid.clearChildren()
        paletteColors.forEachIndexed { index, color ->
            val swatch = ColorSwatch(color, palettePixel, ::selectColor)
            swatches.add(swatch)
            paletteGrid.add(swatch).size(28f).pad(2f)
            if ((index + 1) % 4 == 0) paletteGrid.row()
        }
        val eraser = ColorSwatch(Colors.TRANSPARENT, palettePixel, ::selectColor)
        swatches.add(eraser)
        paletteGrid.add(eraser).size(28f).pad(2f)
    }

    private fun selectColor(color: Int) {
        spriteEditor.color = color
        swatches.forEach { swatch -> swatch.selected = swatch.color == color }
        updatePaletteInfo()
    }

    private fun updatePaletteInfo() {
        if (!::paletteInfoLabel.isInitialized || !::removePaletteColorButton.isInitialized) return
        val color = spriteEditor.color
        val pixelCount = spriteEditor.pixelCount(color)
        val colorName = "#${String.format(Locale.ROOT, "%08X", color)}"
        paletteInfoLabel.setText(
            when {
                color == Colors.TRANSPARENT -> "Eraser (not removable)"
                color !in paletteColors -> "Select a palette color to remove"
                pixelCount > 0 -> "$colorName: $pixelCount pixels; recolor them first"
                paletteColors.size <= 1 -> "$colorName: keep at least one paint color"
                else -> "$colorName: unused and removable"
            }
        )
        removePaletteColorButton.isDisabled =
            color == Colors.TRANSPARENT ||
                color !in paletteColors ||
                pixelCount > 0 ||
                paletteColors.size <= 1
    }

    private fun saveAll(saveProjectAssets: Boolean = true): Boolean {
        var saved = true
        var sheetSaved = false
        try {
            Files.writeString(sourcePath, editor.text)
        } catch (error: Exception) {
            status.setText("Could not save source")
            appendOutput("Save failed: ${error.message}\n")
            saved = false
        }

        if (saveProjectAssets) {
            val sheetError = spriteEditor.save()
            if (sheetError != null) {
                status.setText("Could not save spritesheet")
                appendOutput("Spritesheet save failed: ${sheetError.message}\n")
                saved = false
            } else {
                sheetSaved = true
            }
        }

        if (saveProjectAssets && paletteDirty) {
            try {
                PaletteStore.save(palettePath, paletteColors)
                paletteDirty = false
            } catch (error: Exception) {
                status.setText("Could not save palette")
                appendOutput("Palette save failed: ${error.message}\n")
                saved = false
            }
        }

        if (saved) {
            status.setText(
                when {
                    sheetSaved -> "Saved ${sourcePath.fileName}, ${sheetPath.fileName}, and palette"
                    saveProjectAssets -> "Saved ${sourcePath.fileName} and palette"
                    spriteEditor.isDirty || paletteDirty ->
                        "Saved ${sourcePath.fileName}; spritesheet and palette changes remain staged"
                    else -> "Saved ${sourcePath.fileName} and palette"
                }
            )
        }
        return saved
    }

    private fun compileAndRun() {
        if (gameProcess != null || runQueued) return
        if (!saveAll(saveProjectAssets = false)) return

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
        if (!saveAll(saveProjectAssets = false)) {
            runButton.isDisabled = false
            return
        }
        val stagedSheet = try {
            Files.createTempFile("fantasykonsole-staged-spritesheet-", ".png")
        } catch (error: Exception) {
            status.setText("Could not stage spritesheet")
            appendOutput("Could not create staged spritesheet: ${error.message}\n")
            runButton.isDisabled = false
            return
        }
        val sheetError = spriteEditor.exportTo(Gdx.files.absolute(stagedSheet.toString()))
        if (sheetError != null) {
            try {
                Files.deleteIfExists(stagedSheet)
            } catch (cleanupError: Exception) {
                appendOutput("Could not remove temporary spritesheet: ${cleanupError.message}\n")
            }
            status.setText("Could not stage spritesheet")
            appendOutput("Could not stage spritesheet: ${sheetError.message}\n")
            runButton.isDisabled = false
            return
        }
        stagedSpritesheetPath = stagedSheet
        output.text = "Starting Gradle: compile and run game...\n"
        appendOutput("Using the current editor spritesheet for this run; Save to persist it.\n")
        status.setText("Building and launching...")
        runButton.isDisabled = true
        stopButton.isDisabled = false

        startGradle(
            task = ":lwjgl3:run",
            processName = "konsole-gradle-run",
            environment = mapOf("KONSOLE_SPRITESHEET" to stagedSheet.toString()),
            onStarted = { gameProcess = it },
            onFinished = { process, exitCode ->
                deleteStagedSpritesheet()
                if (gameProcess === process) {
                    gameProcess = null
                    runButton.isDisabled = false
                    stopButton.isDisabled = true
                    status.setText(if (exitCode == 0) "Game closed" else "Build/run failed (exit $exitCode)")
                }
            }
        )
    }

    private fun confirmGenerateRelease() {
        val dialog = object : Dialog("Generate Release", VisUI.getSkin()) {
            override fun result(obj: Any?) {
                if (obj == true) generateRelease()
            }
        }
        dialog.text("Generate a runnable JAR from the current game code and spritesheet?")
        dialog.button("Generate", true)
        dialog.button("Cancel", false)
        dialog.show(stage)
    }

    private fun generateRelease() {
        if (gameProcess != null || runQueued || warmupProcess != null) {
            status.setText("Wait for the current Gradle task or game to finish")
            return
        }
        if (!saveAll(saveProjectAssets = false)) return

        val stagedSheet = try {
            Files.createTempFile("fantasykonsole-release-spritesheet-", ".png")
        } catch (error: Exception) {
            status.setText("Could not stage spritesheet")
            appendOutput("Could not create staged spritesheet: ${error.message}\n")
            return
        }
        val sheetError = spriteEditor.exportTo(Gdx.files.absolute(stagedSheet.toString()))
        if (sheetError != null) {
            try {
                Files.deleteIfExists(stagedSheet)
            } catch (cleanupError: Exception) {
                appendOutput("Could not remove temporary spritesheet: ${cleanupError.message}\n")
            }
            status.setText("Could not stage spritesheet")
            appendOutput("Could not stage spritesheet: ${sheetError.message}\n")
            return
        }

        stagedSpritesheetPath = stagedSheet
        releaseButton.isDisabled = true
        runButton.isDisabled = true
        output.text = "Generating game JAR...\n"
        status.setText("Generating release...")
        startGradle(
            task = ":lwjgl3:jar",
            processName = "konsole-gradle-release",
            environment = mapOf("KONSOLE_SPRITESHEET" to stagedSheet.toString()),
            onStarted = {},
            onFinished = { _, exitCode ->
                deleteStagedSpritesheet()
                releaseButton.isDisabled = false
                runButton.isDisabled = false
                if (exitCode == 0) {
                    try {
                        val releaseJar = copyReleaseJar()
                        status.setText("Release JAR copied to ${releaseJar.parent.fileName}")
                        appendOutput("Release JAR copied to $releaseJar\n")
                    } catch (error: Exception) {
                        status.setText("Could not copy release JAR")
                        appendOutput("JAR built, but copying it to the project releases folder failed: ${error.message}\n")
                    }
                } else {
                    status.setText("Release generation failed (exit $exitCode)")
                    appendOutput("Release generation failed (exit $exitCode).\n")
                }
            }
        )
    }

    private fun copyReleaseJar(): Path {
        val properties = Properties()
        Files.newInputStream(projectRoot.resolve("gradle.properties")).use(properties::load)
        val version = properties.getProperty("projectVersion")
            ?: error("projectVersion is missing from gradle.properties")
        val jarFile = projectRoot.resolve("lwjgl3/build/libs/Konsole-$version.jar")
        check(Files.isRegularFile(jarFile)) { "Generated JAR was not found at $jarFile" }

        val releasesDirectory = projectRoot.resolve("releases")
        Files.createDirectories(releasesDirectory)
        val destination = releasesDirectory.resolve(jarFile.fileName)
        Files.copy(jarFile, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        return destination
    }

    private fun startGradle(
        task: String,
        processName: String,
        environment: Map<String, String> = emptyMap(),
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
            processBuilder.environment().putAll(environment)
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

    private fun deleteStagedSpritesheet() {
        val path = stagedSpritesheetPath ?: return
        stagedSpritesheetPath = null
        try {
            Files.deleteIfExists(path)
        } catch (error: Exception) {
            appendOutput("Could not remove temporary spritesheet: ${error.message}\n")
        }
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

    private fun applyDarkTextStyle(textArea: VisTextArea) {
        val style = VisTextField.VisTextFieldStyle(textArea.style)
        style.fontColor = Color.valueOf("D8DEE9")
        style.cursor = panelDrawable("8AB4F8", "8AB4F8")
        style.selection = panelDrawable("3B5878", "3B5878")
        style.background = panelDrawable("111820", "293746")
        style.focusedBackground = panelDrawable("111820", "5A8CCB")
        textArea.style = style
    }

    private fun focusScrollOnHover(scrollPane: VisScrollPane) {
        scrollPane.addListener(object : InputListener() {
            override fun enter(
                event: InputEvent?,
                x: Float,
                y: Float,
                pointer: Int,
                fromActor: Actor?
            ) {
                stage.scrollFocus = scrollPane
            }

            override fun exit(
                event: InputEvent?,
                x: Float,
                y: Float,
                pointer: Int,
                toActor: Actor?
            ) {
                if (stage.scrollFocus === scrollPane) stage.scrollFocus = null
            }

            override fun mouseMoved(event: InputEvent?, x: Float, y: Float): Boolean {
                stage.scrollFocus = scrollPane
                return false
            }
        })
    }

    private fun updateCodeEditorHeight() {
        val rows = maxOf(
            editor.getLines(),
            editor.text.count { it == '\n' } + 1
        )
        if (rows == editorPreferredRows) return
        editorPreferredRows = rows
        editor.setPrefRows(rows.toFloat())
        if (::codeScrollPane.isInitialized) codeScrollPane.invalidateHierarchy()
    }

    private fun panelDrawable(fillHex: String, borderHex: String): Drawable {
        val fill = Color.rgba8888(Color.valueOf(fillHex))
        val border = Color.rgba8888(Color.valueOf(borderHex))
        val pixmap = Pixmap(3, 3, Pixmap.Format.RGBA8888)
        for (y in 0 until 3) {
            for (x in 0 until 3) {
                pixmap.drawPixel(x, y, if (x == 1 && y == 1) fill else border)
            }
        }
        val texture = Texture(pixmap).apply {
            setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
        }
        pixmap.dispose()
        uiTextures.add(texture)
        return NinePatchDrawable(NinePatch(texture, 1, 1, 1, 1))
    }

    override fun render() {
        Gdx.gl.glClearColor(0.06f, 0.08f, 0.11f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        stage.act(Gdx.graphics.deltaTime)
        updateCodeEditorHeight()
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
        deleteStagedSpritesheet()
        if (::spriteEditor.isInitialized) spriteEditor.dispose()
        if (::palettePixel.isInitialized) palettePixel.dispose()
        stage.dispose()
        uiTextures.forEach(Texture::dispose)
        VisUI.dispose()
    }

    private companion object {
        const val MAX_OUTPUT_LENGTH = 50_000
    }
}
