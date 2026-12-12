package ide.compose.ui.workspace

import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

internal object NativeFolderPicker {
    fun choose(initialDirectory: Path?): Path? = when {
        isWindows() -> chooseWindows(initialDirectory)
        isMac() -> chooseMac(initialDirectory)
        isLinux() -> chooseLinux(initialDirectory)
        else -> throw IOException("Native folder selection is not supported on this operating system.")
    }

    private fun chooseWindows(initialDirectory: Path?): Path? {
        val script = """
            ${'$'}ErrorActionPreference = 'Stop'
            [Console]::OutputEncoding = New-Object System.Text.UTF8Encoding(${'$'}false)
            Add-Type -AssemblyName System.Windows.Forms
            ${'$'}dialog = New-Object System.Windows.Forms.FolderBrowserDialog
            ${'$'}dialog.Description = 'Select a Konsole project folder'
            ${'$'}dialog.ShowNewFolderButton = ${'$'}false
            ${'$'}initial = ${'$'}env:KONSOLE_INITIAL_DIRECTORY
            if (${'$'}initial -and [System.IO.Directory]::Exists(${'$'}initial)) {
                ${'$'}dialog.SelectedPath = ${'$'}initial
            }
            try {
                if (${'$'}dialog.ShowDialog() -eq [System.Windows.Forms.DialogResult]::OK) {
                    [Console]::Out.Write(${'$'}dialog.SelectedPath)
                }
            } finally {
                ${'$'}dialog.Dispose()
            }
        """.trimIndent()
        val builder = ProcessBuilder(
            "powershell.exe",
            "-NoProfile",
            "-STA",
            "-Command",
            script,
        ).redirectErrorStream(true)
        initialDirectory?.let { builder.environment()["KONSOLE_INITIAL_DIRECTORY"] = it.toString() }
        return runDialog(builder)
    }

    private fun chooseMac(initialDirectory: Path?): Path? {
        val initial = initialDirectory
            ?.takeIf(Files::isDirectory)
            ?.toString()
            ?.let(::appleScriptString)
        val initialOption = initial?.let { " default location (POSIX file \"$it\" as alias)" }.orEmpty()
        val script =
            "POSIX path of (choose folder with prompt \"Select a Konsole project folder\"$initialOption)"
        return runDialog(
            ProcessBuilder("osascript", "-e", script).redirectErrorStream(true),
            isCancellation = { exitCode, output ->
                exitCode == 1 && output.contains("User canceled.", ignoreCase = true)
            },
        )
    }

    private fun chooseLinux(initialDirectory: Path?): Path? {
        val builder = ProcessBuilder(
            "zenity",
            "--file-selection",
            "--directory",
            "--title=Select a Konsole project folder",
        ).redirectErrorStream(true)
        initialDirectory?.takeIf(Files::isDirectory)?.let {
            builder.command().add("--filename=${it}${java.io.File.separator}")
        }
        val process = try {
            builder.start()
        } catch (error: IOException) {
            val fallback = ProcessBuilder(
                "kdialog",
                "--getexistingdirectory",
                initialDirectory?.takeIf(Files::isDirectory)?.toString().orEmpty(),
                "--title",
                "Select a Konsole project folder",
            ).redirectErrorStream(true)
            val fallbackProcess = try {
                fallback.start()
            } catch (fallbackError: IOException) {
                throw IOException(
                    "Could not open a native folder picker (install zenity or kdialog).",
                    fallbackError,
                )
            }
            return readDialog(
                fallbackProcess,
                isCancellation = { exitCode, output -> exitCode == 1 && output.isBlank() },
            )
        }
        return readDialog(process, isCancellation = { exitCode, output ->
            exitCode == 1 && output.isBlank()
        })
    }

    private fun runDialog(
        builder: ProcessBuilder,
        isCancellation: (Int, String) -> Boolean = { _, _ -> false },
    ): Path? = readDialog(builder.start(), isCancellation)

    private fun readDialog(
        process: Process,
        isCancellation: (Int, String) -> Boolean = { _, _ -> false },
    ): Path? {
        val output = process.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }.trim()
        val exitCode = process.waitFor()
        if (exitCode != 0) {
            if (isCancellation(exitCode, output)) return null
            throw IOException("Native folder picker failed: ${output.ifBlank { "exit code $exitCode" }}")
        }
        return output.takeIf(String::isNotBlank)?.let(Paths::get)
    }

    private fun appleScriptString(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"")

    private fun isWindows() = System.getProperty("os.name").startsWith("Windows", ignoreCase = true)
    private fun isMac() = System.getProperty("os.name").startsWith("Mac", ignoreCase = true)
    private fun isLinux() = System.getProperty("os.name").startsWith("Linux", ignoreCase = true)
}
