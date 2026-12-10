package konsole.runner.application.ports

import java.nio.file.Path

internal fun interface KCartLoaderPort {
    fun load(path: Path): GameContentPort
}
