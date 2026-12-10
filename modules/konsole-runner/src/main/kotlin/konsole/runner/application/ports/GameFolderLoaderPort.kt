package konsole.runner.application.ports

import java.nio.file.Path

internal fun interface GameFolderLoaderPort {
    fun load(path: Path): GameContentPort
}
