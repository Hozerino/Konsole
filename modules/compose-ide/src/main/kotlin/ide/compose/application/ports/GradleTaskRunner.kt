package ide.compose.application.ports

import java.nio.file.Path

interface GradleTaskRunner {
    fun run(
        projectDirectory: Path,
        task: String,
        environment: Map<String, String> = emptyMap(),
        onStarted: () -> Unit = {},
        onOutput: (String) -> Unit,
    ): Int

    fun stop()
}
