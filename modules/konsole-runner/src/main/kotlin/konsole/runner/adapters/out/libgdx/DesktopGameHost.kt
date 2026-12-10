package konsole.runner.adapters.out.libgdx

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import konsole.runner.application.ports.GameHostPort
import konsole.runner.application.ports.GameContentPort
import konsole.runner.domain.GameConfiguration

internal object DesktopGameHost : GameHostPort {
    override fun launch(content: GameContentPort, configuration: GameConfiguration, restartArgs: Array<String>) {
        try {
            if (StartupHelper.startNewJvmIfRequired(args = restartArgs)) return
            Lwjgl3Application(
                KonsoleApplication(content, configuration),
                Lwjgl3ApplicationConfiguration().apply {
                    setTitle("Konsole")
                    // The console has no audio API yet. Disabling LibGDX audio also avoids
                    // opening an idle OpenAL output device, which can emit a faint hiss.
                    disableAudio(true)
                    useVsync(true)
                    setForegroundFPS(Lwjgl3ApplicationConfiguration.getDisplayMode().refreshRate + 1)
                    setWindowedMode(1024, 1024)
                    setWindowIcon(*(arrayOf(128, 64, 32, 16).map { "libgdx$it.png" }.toTypedArray()))
                },
            )
        } finally {
            content.close()
        }
    }
}
