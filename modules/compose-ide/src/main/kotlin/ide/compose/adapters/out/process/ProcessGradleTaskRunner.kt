package ide.compose.adapters.out.process

import ide.compose.application.ports.GradleTaskRunner
import ide.compose.infrastructure.IdePaths
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

class ProcessGradleTaskRunner(private val paths: IdePaths) : GradleTaskRunner {
    private val process = AtomicReference<Process?>()
    private val stopRequested = AtomicBoolean(false)

    override fun run(
        projectDirectory: Path,
        task: String,
        environment: Map<String, String>,
        onStarted: () -> Unit,
        onOutput: (String) -> Unit,
    ): Int {
        stopRequested.set(false)
        // Projects set org.gradle.logging.level=quiet in gradle.properties,
        // which hides the "> Task :..." lifecycle lines. The IDE relies on those
        // lines to notice when compilation has finished and the run task starts.
        val lifecycleLogging = "-Dorg.gradle.logging.level=lifecycle"
        val command = if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
            listOf("cmd.exe", "/c", "gradlew.bat", task, "--console=plain", lifecycleLogging)
        } else {
            listOf("./gradlew", task, "--console=plain", lifecycleLogging)
        }
        val builder = ProcessBuilder(command)
            .directory(projectDirectory.toFile())
            .redirectErrorStream(true)
        builder.environment().putAll(environment)
        if (builder.environment()["JAVA_HOME"].isNullOrBlank()) {
            builder.environment()["JAVA_HOME"] = paths.javaHome.toString()
        }
        paths.gradleUserHome?.let { builder.environment()["GRADLE_USER_HOME"] = it.toString() }

        val running = builder.start()
        process.set(running)
        onStarted()
        if (stopRequested.get()) terminate(running)

        return try {
            running.inputStream.bufferedReader().useLines { lines ->
                lines.forEach { onOutput("$it\n") }
            }
            running.waitFor()
        } finally {
            process.compareAndSet(running, null)
        }
    }

    override fun stop() {
        stopRequested.set(true)
        process.get()?.let(::terminate)
    }

    private fun terminate(running: Process) {
        running.toHandle().descendants().forEach { it.destroy() }
        running.destroy()
    }
}
