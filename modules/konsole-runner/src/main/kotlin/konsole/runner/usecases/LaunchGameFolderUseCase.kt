package konsole.runner.usecases

import konsole.runner.adapters.out.content.FileGameFolderLoader
import konsole.runner.application.ports.GameFolderLoaderPort
import java.nio.file.Path

internal class LaunchGameFolderUseCase(
    private val loader: GameFolderLoaderPort = FileGameFolderLoader(),
    private val runGame: RunGameUseCase = RunGameUseCase(),
) {
    fun execute(path: Path) {
        val content = loader.load(path)
        runGame.execute(content, arrayOf("--game-dir", path.toString()))
    }
}
