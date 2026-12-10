package konsole.runner.usecases

import konsole.runner.adapters.out.content.FileKCartLoader
import konsole.runner.adapters.out.desktop.SwingCartridgePicker
import konsole.runner.application.ports.GameSourcePickerPort
import konsole.runner.application.ports.KCartLoaderPort
import java.nio.file.Path

internal class LaunchKCartUseCase(
    private val loader: KCartLoaderPort = FileKCartLoader(),
    private val picker: GameSourcePickerPort = SwingCartridgePicker,
    private val runGame: RunGameUseCase = RunGameUseCase(),
) {
    fun execute(path: Path? = null) {
        val selectedPath = path ?: picker.chooseCartridge() ?: return
        val content = loader.load(selectedPath)
        runGame.execute(content, arrayOf("--cartridge", selectedPath.toString()))
    }
}
