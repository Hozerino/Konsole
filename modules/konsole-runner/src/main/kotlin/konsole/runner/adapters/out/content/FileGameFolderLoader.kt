package konsole.runner.adapters.out.content

import konsole.runner.application.ports.GameFolderLoaderPort
import konsole.runner.application.ports.GameContentPort
import java.nio.file.Path

internal class FileGameFolderLoader : GameFolderLoaderPort {
    override fun load(path: Path): GameContentPort = GameFolder.open(path)
}
