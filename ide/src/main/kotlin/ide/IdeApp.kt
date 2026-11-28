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
import com.badlogic.gdx.scenes.scene2d.ui.Cell
import com.badlogic.gdx.scenes.scene2d.ui.Dialog
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener
import com.badlogic.gdx.scenes.scene2d.utils.Drawable
import com.badlogic.gdx.scenes.scene2d.utils.Layout
import com.badlogic.gdx.scenes.scene2d.utils.NinePatchDrawable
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
import ide.sections.api.ApiSection
import ide.sections.code.CodeSection
import ide.sections.spritesheet.SpriteSheetSection
import java.io.BufferedReader
import java.io.InputStreamReader
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.Properties

class IdeApp : ApplicationAdapter() {
    private lateinit var stage: Stage
    private lateinit var editor: VisTextArea
    private lateinit var rootTable: VisTable
    private lateinit var headerTable: VisTable
    private lateinit var headerLayer: VisTable
    private lateinit var buildOutputLayer: VisTable
    private lateinit var outputPanelCell: Cell<VisTable>
    private lateinit var toolbar: VisTable
    private lateinit var toolbarCell: Cell<VisTable>
    private lateinit var output: VisTextArea
    private lateinit var status: VisLabel
    private lateinit var saveButton: VisTextButton
    private lateinit var runButton: VisTextButton
    private lateinit var stopButton: VisTextButton
    private lateinit var releaseButton: VisTextButton
    private lateinit var spriteSheetSection: SpriteSheetSection
    private lateinit var apiSection: ApiSection
    private lateinit var projectRoot: Path
    private lateinit var sourcePath: Path
    private lateinit var sheetPath: Path
    private lateinit var palettePath: Path
    private val uiTextures = mutableListOf<Texture>()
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

        editor = VisTextArea(Files.readString(sourcePath)).apply { setPrefRows(20f) }
        applyDarkTextStyle(editor)
        output = VisTextArea("Ready. Save your code, then click Compile & Run.\n").apply {
            isDisabled = true
        }
        applyDarkTextStyle(output)
        status = VisLabel("Editing ${sourcePath.fileName}").apply { setEllipsis(true) }
        spriteSheetSection = SpriteSheetSection(
            Gdx.files.absolute(sheetPath.toString()),
            palettePath,
            ::panelDrawable,
            { message -> status.setText(message) },
            ::appendOutput
        )

        saveButton = VisTextButton("Save")
        runButton = VisTextButton("Compile & Run")
        stopButton = VisTextButton("Stop").apply { isDisabled = true }
        releaseButton = VisTextButton("Generate Release")
        toolbar = VisTable()
        toolbar.background(panelDrawable("1B2430", "354354"))
        toolbar.pad(6f)

        val codeTab = VisTextButton("Code", "toggle")
        val sheetTab = VisTextButton("Spritesheet", "toggle")
        val apiTab = VisTextButton("API", "toggle")
        val tabGroup = ButtonGroup<VisTextButton>()
        tabGroup.setMinCheckCount(1)
        tabGroup.setMaxCheckCount(1)
        tabGroup.add(codeTab)
        tabGroup.add(sheetTab)
        tabGroup.add(apiTab)

        val codeSection = CodeSection(editor, ::panelDrawable, ::focusScrollOnHover)
        apiSection = ApiSection(
            onInsertExample = {
                insertApiExample(it)
                codeTab.isChecked = true
            },
            panelDrawable = ::panelDrawable,
            applyDarkTextStyle = ::applyDarkTextStyle
        ).apply { isVisible = false }
        spriteSheetSection.isVisible = false

        val sectionContainer = VisTable()
        fun showSection(section: VisTable) {
            codeSection.isVisible = section === codeSection
            spriteSheetSection.isVisible = section === spriteSheetSection
            apiSection.isVisible = section === apiSection
            sectionContainer.clearChildren()
            sectionContainer.add(section).grow().minWidth(0f).minHeight(0f)
            sectionContainer.invalidateHierarchy()
            rootTable.invalidateHierarchy()
        }

        codeTab.addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) {
                if (codeTab.isChecked) {
                    stage.scrollFocus = null
                    showSection(codeSection)
                }
            }
        })
        sheetTab.addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) {
                if (sheetTab.isChecked) {
                    stage.keyboardFocus = null
                    stage.scrollFocus = null
                    showSection(spriteSheetSection)
                }
            }
        })
        apiTab.addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) {
                if (apiTab.isChecked) {
                    stage.keyboardFocus = null
                    stage.scrollFocus = null
                    showSection(apiSection)
                }
            }
        })

        val tabBar = VisTable()
        tabBar.left()
        tabBar.background(panelDrawable("1B2430", "354354"))
        tabBar.pad(5f)
        tabBar.add(codeTab).padRight(4f)
        tabBar.add(sheetTab).padRight(4f)
        tabBar.add(apiTab)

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

        headerTable = VisTable()
        headerTable.background(panelDrawable("10151C", "263341"))
        toolbarCell = headerTable.add(toolbar).growX()
        toolbarCell.row()
        val projectLocation = VisTable()
        projectLocation.background(panelDrawable("151B23", "354354"))
        projectLocation.pad(8f)
        projectLocation.add(VisLabel("PROJECT")).left().padRight(12f)
        projectLocation.add(VisLabel(sourcePath.toString()).apply { setEllipsis(true) })
            .left().growX().minWidth(0f)
        headerTable.add(projectLocation).growX().padTop(6f).row()
        headerTable.add(tabBar).left().growX().padTop(6f)
        val buildOutput = VisTable()
        buildOutput.add(VisLabel("BUILD OUTPUT")).left().growX().padBottom(4f).row()
        outputPanelCell = buildOutput.add(outputPanel).growX()
            .height(outputPanelHeight(Gdx.graphics.height))

        rootTable = VisTable()
        rootTable.setFillParent(true)
        rootTable.pad(12f)
        rootTable.padTop(headerHeight(Gdx.graphics.width) + 18f)
        rootTable.padBottom(buildOutputHeight(Gdx.graphics.height) + 18f)
        rootTable.background(panelDrawable("10151C", "263341"))
        rootTable.add(sectionContainer).grow().minWidth(0f).minHeight(0f)

        headerLayer = VisTable()
        headerLayer.setFillParent(true)
        headerLayer.top()
        headerLayer.add(headerTable).growX().row()

        buildOutputLayer = VisTable()
        buildOutputLayer.setFillParent(true)
        buildOutputLayer.bottom()
        buildOutputLayer.add(buildOutput).growX().row()

        layoutToolbar(Gdx.graphics.width)
        codeTab.isChecked = true
        stage.addActor(rootTable)
        showSection(codeSection)
        stage.addActor(buildOutputLayer)
        stage.addActor(headerLayer)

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

    private fun layoutToolbar(screenWidth: Int) {
        toolbar.clearChildren()
        if (screenWidth >= 760) {
            toolbar.add(saveButton).padRight(8f)
            toolbar.add(runButton).padRight(8f)
            toolbar.add(stopButton).padRight(16f)
            toolbar.add(status).growX().left().minWidth(0f)
            toolbar.add(releaseButton).right()
            toolbarCell.height(42f)
        } else {
            toolbar.add(saveButton).padRight(8f)
            toolbar.add(runButton).left()
            toolbar.row()
            toolbar.add(stopButton).padRight(8f)
            toolbar.add(releaseButton).left()
            toolbar.row()
            toolbar.add(status).colspan(2).growX().left().minWidth(0f).padTop(4f)
            toolbarCell.height(96f)
        }
        toolbar.invalidateHierarchy()
        headerTable.invalidateHierarchy()
    }

    private fun outputPanelHeight(screenHeight: Int): Float =
        minOf(190f, maxOf(48f, screenHeight * 0.22f))

    private fun headerHeight(screenWidth: Int): Float =
        (if (screenWidth >= 760) 42f else 96f) + 82f

    private fun buildOutputHeight(screenHeight: Int): Float =
        outputPanelHeight(screenHeight) + 28f

    private fun insertApiExample(example: String) {
        val source = editor.text
        val cursor = editor.cursorPosition.coerceIn(0, source.length)
        val leadingNewline = cursor > 0 && source[cursor - 1] != '\n'
        val trailingNewline = cursor < source.length && source[cursor] != '\n'
        val insertion = (if (leadingNewline) "\n" else "") +
            example +
            (if (trailingNewline) "\n" else "")
        val updated = source.substring(0, cursor) + insertion + source.substring(cursor)
        editor.text = updated
        editor.cursorPosition = cursor + insertion.length
        stage.keyboardFocus = editor
        status.setText("Inserted API example into code")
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
            val assetSave = spriteSheetSection.saveAssets()
            if (assetSave.sheetError != null) {
                status.setText("Could not save spritesheet")
                appendOutput("Spritesheet save failed: ${assetSave.sheetError.message}\n")
                saved = false
            } else {
                sheetSaved = assetSave.sheetSaved
            }
            if (assetSave.paletteError != null) {
                status.setText("Could not save palette")
                appendOutput("Palette save failed: ${assetSave.paletteError.message}\n")
                saved = false
            }
        }

        if (saved) {
            status.setText(
                when {
                    sheetSaved -> "Saved ${sourcePath.fileName}, ${sheetPath.fileName}, and palette"
                    saveProjectAssets -> "Saved ${sourcePath.fileName} and palette"
                    spriteSheetSection.hasUnsavedChanges ->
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
            task = ":konsole-runner:compileKotlin",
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
        val sheetError = spriteSheetSection.exportTo(Gdx.files.absolute(stagedSheet.toString()))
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
            task = ":konsole-runner:run",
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
        val sheetError = spriteSheetSection.exportTo(Gdx.files.absolute(stagedSheet.toString()))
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
            task = ":konsole-runner:jar",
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
        val jarFile = projectRoot.resolve("konsole-runner/build/libs/Konsole-$version.jar")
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
        stage.draw()
    }

    override fun resize(width: Int, height: Int) {
        if (width <= 0 || height <= 0 || !::stage.isInitialized) return
        stage.viewport.update(width, height, true)
        stage.root.setSize(stage.viewport.worldWidth, stage.viewport.worldHeight)
        stage.root.children.forEach { actor ->
            (actor as? Layout)?.invalidateHierarchy()
        }
        if (::toolbarCell.isInitialized && ::outputPanelCell.isInitialized) {
            layoutToolbar(width)
            outputPanelCell.height(outputPanelHeight(height))
            rootTable.padTop(headerHeight(width) + 18f)
            rootTable.padBottom(buildOutputHeight(height) + 18f)
            if (::spriteSheetSection.isInitialized) spriteSheetSection.resizeForWidth(width)
            if (::apiSection.isInitialized) apiSection.resizeForWidth(width)
            headerTable.invalidateHierarchy()
            headerLayer.invalidateHierarchy()
            buildOutputLayer.invalidateHierarchy()
            rootTable.invalidateHierarchy()
        }
    }

    override fun dispose() {
        listOfNotNull(warmupProcess, gameProcess).forEach { process ->
            process.toHandle().descendants().forEach { child -> child.destroy() }
            process.destroy()
        }
        deleteStagedSpritesheet()
        if (::spriteSheetSection.isInitialized) spriteSheetSection.dispose()
        stage.dispose()
        uiTextures.forEach(Texture::dispose)
        VisUI.dispose()
    }

    private companion object {
        const val MAX_OUTPUT_LENGTH = 50_000
    }
}
