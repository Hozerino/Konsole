package konsole.runner.application.ports

import java.nio.file.Path
import java.util.Properties


internal interface GameContentPort : AutoCloseable {
    val entryPoint: String
    val classLoader: ClassLoader

    fun loadPalette()
    fun assetsDirectory(): Path
    fun gameProperties(): Properties
}
