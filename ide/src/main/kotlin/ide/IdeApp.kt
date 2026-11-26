package ide

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.InputMultiplexer
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.scenes.scene2d.Actor
import com.badlogic.gdx.scenes.scene2d.Stage
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane
import com.badlogic.gdx.scenes.scene2d.ui.Table
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener
import com.badlogic.gdx.utils.viewport.ScreenViewport
import com.kotcrab.vis.ui.VisUI
import com.kotcrab.vis.ui.widget.VisLabel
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
    private lateinit var projectRoot: Path
    private lateinit var sourcePath: Path
    private var buildProcess: Process? = null

    override fun create() {
        VisUI.load()
        stage = Stage(ScreenViewport())
        val configuredRoot = System.getProperty("konsole.projectDir")
        projectRoot = Paths.get(configuredRoot ?: System.getProperty("user.dir"))
            .toAbsolutePath()
            .normalize()
        sourcePath = projectRoot.resolve("core/src/main/kotlin/game/FakeGame.kt")
        require(Files.isRegularFile(sourcePath)) {
            "No Konsole project found at $projectRoot (expected ${sourcePath.fileName})"
        }

        editor = VisTextArea(Files.readString(sourcePath))
        output = VisTextArea("Ready. Save your code, then click Compile & Run.\n").apply {
            isDisabled = true
        }
        status = VisLabel("Editing ${sourcePath.fileName}")

        val saveButton = VisTextButton("Save")
        val runButton = VisTextButton("Compile & Run")
        val stopButton = VisTextButton("Stop").apply { isDisabled = true }
        val toolbar = Table()
        toolbar.add(saveButton).padRight(8f)
        toolbar.add(runButton).padRight(8f)
        toolbar.add(stopButton).padRight(16f)
        toolbar.add(status).growX().left()

        val content = Table()
        content.setFillParent(true)
        content.pad(12f)
        content.add(toolbar).growX().height(42f).row()
        content.add(VisLabel(sourcePath.toString())).left().growX().padTop(8f).row()
        content.add(ScrollPane(editor)).grow().padTop(6f).row()
        content.add(VisLabel("Build output")).left().growX().padTop(8f).row()
        content.add(ScrollPane(output)).growX().height(190f).padTop(6f)
        stage.addActor(content)

        saveButton.addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) {
                saveSource()
            }
        })
        runButton.addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) {
                compileAndRun(runButton, stopButton)
            }
        })
        stopButton.addListener(object : ChangeListener() {
            override fun changed(event: ChangeEvent?, actor: Actor?) {
                stopGame(stopButton, runButton)
            }
        })

        Gdx.input.inputProcessor = InputMultiplexer(stage)
    }

    private fun saveSource(): Boolean {
        return try {
            Files.writeString(sourcePath, editor.text)
            status.setText("Saved ${sourcePath.fileName}")
            true
        } catch (error: Exception) {
            status.setText("Could not save source")
            appendOutput("Save failed: ${error.message}\n")
            false
        }
    }

    private fun compileAndRun(runButton: VisTextButton, stopButton: VisTextButton) {
        if (buildProcess != null) return
        if (!saveSource()) return

        output.text = "Starting Gradle: compile and run game...\n"
        status.setText("Building...")
        runButton.isDisabled = true
        stopButton.isDisabled = false

        val command = if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
            listOf("cmd.exe", "/c", "gradlew.bat", ":lwjgl3:run", "--console=plain", "--no-daemon")
        } else {
            listOf("./gradlew", ":lwjgl3:run", "--console=plain", "--no-daemon")
        }

        try {
            val gradleCommand = command.toMutableList()
            if (java.lang.Boolean.getBoolean("konsole.offline")) {
                gradleCommand.add("--offline")
            }
            val processBuilder = ProcessBuilder(gradleCommand)
                .directory(projectRoot.toFile())
                .redirectErrorStream(true)
            System.getProperty("konsole.gradleUserHome")?.let {
                processBuilder.environment()["GRADLE_USER_HOME"] = it
            }
            val process = processBuilder.start()
            buildProcess = process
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

                Gdx.app.postRunnable {
                    if (buildProcess === process) {
                        buildProcess = null
                        runButton.isDisabled = false
                        stopButton.isDisabled = true
                        status.setText(if (exitCode == 0) "Game closed" else "Build/run failed (exit $exitCode)")
                    }
                }
            }, "konsole-gradle-output").apply {
                isDaemon = true
                start()
            }
        } catch (error: Exception) {
            buildProcess = null
            runButton.isDisabled = false
            stopButton.isDisabled = true
            status.setText("Could not start Gradle")
            appendOutput("Could not start Gradle: ${error.message}\n")
        }
    }

    private fun stopGame(stopButton: VisTextButton, runButton: VisTextButton) {
        val process = buildProcess ?: return
        status.setText("Stopping game...")
        process.toHandle().descendants().forEach { child -> child.destroy() }
        process.destroy()
        stopButton.isDisabled = true
        runButton.isDisabled = false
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
        buildProcess?.let { process ->
            process.toHandle().descendants().forEach { child -> child.destroy() }
            process.destroy()
        }
        stage.dispose()
        VisUI.dispose()
    }

    private companion object {
        const val MAX_OUTPUT_LENGTH = 50_000
    }
}
