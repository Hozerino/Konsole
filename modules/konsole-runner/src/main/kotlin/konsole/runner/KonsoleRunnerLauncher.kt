@file:JvmName("Lwjgl3Launcher")

package konsole.runner

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter


/** Launches the desktop (LWJGL3) application. */

fun main(args: Array<String>) {
    val cartridgePath = when {
        args.isEmpty() -> chooseCartridge() ?: return
        args.size == 2 && args[0] == "--cartridge" -> Paths.get(args[1]).toAbsolutePath().normalize()
        else -> throw IllegalArgumentException("Usage: java -jar konsole_runner.jar [--cartridge <file.kcart>]")
    }
    val cartridge = cartridgePath?.let(GameCartridge::open)
    try {
        if (cartridge != null) {
            System.setProperty("konsole.assetsDir", cartridge.assetsDirectory().toString())
            val settings = cartridge.gameProperties()
            System.setProperty("konsole.width", settings.getProperty("screen.width", "64"))
            System.setProperty("konsole.height", settings.getProperty("screen.height", "64"))
        }
        startApp(cartridge, arrayOf("--cartridge", cartridgePath.toString()))
    } catch (error: Exception) {
        cartridge?.close()
        throw error
    }
}

private fun chooseCartridge(): Path? {
    val chooser = JFileChooser().apply {
        dialogTitle = "Open Konsole Cartridge"
        dialogType = JFileChooser.OPEN_DIALOG
        currentDirectory = runnerDirectory()
        isAcceptAllFileFilterUsed = false
        fileFilter = FileNameExtensionFilter("Konsole cartridges (*.kcart)", "kcart")
    }
    return if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
        chooser.selectedFile.toPath().toAbsolutePath().normalize()
    } else {
        null
    }
}

private fun runnerDirectory(): java.io.File {
    val location = Paths.get(GameCartridge::class.java.protectionDomain.codeSource.location.toURI())
    val directory = if (Files.isDirectory(location)) location else location.parent
        ?: throw IllegalStateException("Could not determine the Konsole runner directory.")
    require(Files.isDirectory(directory)) {
        "Konsole runner directory does not exist: $directory"
    }
    return directory.toFile()
}

internal fun startApp(cartridge: GameCartridge? = null, args: Array<String> = emptyArray()) {
    // This handles macOS support and helps on Windows.
    if (StartupHelper.startNewJvmIfRequired(args = args)) {
        cartridge?.close()
        return
    }
    Lwjgl3Application(Main(cartridge), Lwjgl3ApplicationConfiguration().apply {
        setTitle("Konsole")
        //// Vsync limits the frames per second to what your hardware can display, and helps eliminate
        //// screen tearing. This setting doesn't always work on Linux, so the line after is a safeguard.
        useVsync(true)
        //// Limits FPS to the refresh rate of the currently active monitor, plus 1 to try to match fractional
        //// refresh rates. The Vsync setting above should limit the actual FPS to match the monitor.
        setForegroundFPS(Lwjgl3ApplicationConfiguration.getDisplayMode().refreshRate + 1)
        //// If you remove the above line and set Vsync to false, you can get unlimited FPS, which can be
        //// useful for testing performance, but can also be very stressful to some hardware.
        //// You may also need to configure GPU drivers to fully disable Vsync; this can cause screen tearing.


        setWindowedMode(1024, 1024)
        //// You can change these files; they are in modules/konsole-runner/src/main/resources/ .
        //// They can also be loaded from the root of assets/ .
        setWindowIcon(*(arrayOf(128, 64, 32, 16).map { "libgdx$it.png" }.toTypedArray()))

        //// This could improve compatibility with Windows machines with buggy OpenGL drivers, Macs
        //// with Apple Silicon that have to emulate compatibility with OpenGL anyway, and more.
        //// This uses the dependency `com.badlogicgames.gdx:gdx-lwjgl3-angle` to function.
        //// You would need to add this line to modules/konsole-runner/build.gradle, below the dependency on `gdx-backend-lwjgl3`:
        ////     implementation "com.badlogicgames.gdx:gdx-lwjgl3-angle:$gdxVersion"
        //// You can choose to add the following line and the mentioned dependency if you want; they
        //// are not intended for games that use GL30 (which is compatibility with OpenGL ES 3.0).
        //// Know that it might not work well in some cases.
//        setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.ANGLE_GLES20, 0, 0)
    })
}
