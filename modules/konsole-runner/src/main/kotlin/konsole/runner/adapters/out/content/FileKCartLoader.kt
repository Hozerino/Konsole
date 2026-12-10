package konsole.runner.adapters.out.content

import konsole.runner.application.ports.KCartLoaderPort
import konsole.runner.application.ports.GameContentPort
import java.nio.file.Path

internal class FileKCartLoader : KCartLoaderPort {
    override fun load(path: Path): GameContentPort = GameCartridge.open(path)
}
