package konsole.runner.adapters.out.desktop

import konsole.runner.application.ports.GameSourcePickerPort
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

internal object SwingCartridgePicker : GameSourcePickerPort {
    override fun chooseCartridge(): Path? {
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
        val location = Paths.get(javaClass.protectionDomain.codeSource.location.toURI())
        val directory = if (Files.isDirectory(location)) location else location.parent
            ?: throw IllegalStateException("Could not determine the Konsole runner directory.")
        require(Files.isDirectory(directory)) {
            "Konsole runner directory does not exist: $directory"
        }
        return directory.toFile()
    }
}
