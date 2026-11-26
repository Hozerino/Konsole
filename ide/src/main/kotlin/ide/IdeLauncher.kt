package ide

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration

fun main() {
    Lwjgl3Application(IdeApp(), Lwjgl3ApplicationConfiguration().apply {
        setTitle("Konsole IDE")
        setWindowedMode(1200, 850)
        useVsync(true)
        setForegroundFPS(60)
    })
}
