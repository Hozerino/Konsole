package konsole.runner.application.ports

import java.nio.file.Path

internal fun interface GameSourcePickerPort {
    fun chooseCartridge(): Path?
}
