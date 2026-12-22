package ide.compose.application.controller

import ide.compose.application.model.*
import ide.compose.application.model.ProjectBuildStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.file.Files
import java.util.Comparator

fun IdeController.generateRelease() {
    val current = _state.value
    if (current.isBuilding || !current.sourceLoaded) return
    stopRequested = false
    _state.value = current.copy(
        isBuilding = true,
        buildStatus = ProjectBuildStatus.COMPILING,
        status = "Generating release...",
        output = "",
    )
    scope.launch {
        try {
            if (!saveSourceFiles(current.openSourceFiles)) {
                _state.value = _state.value.copy(
                    isBuilding = false,
                    buildStatus = ProjectBuildStatus.PENDING_CHANGES,
                    status = "Could not save game source",
                )
                return@launch
            }
            refreshSourceDirtyState()

            if (!saveAssetsForRelease()) {
                _state.value = _state.value.copy(buildStatus = ProjectBuildStatus.PENDING_CHANGES)
                return@launch
            }

            generateReleaseGradle()
        } catch (error: Exception) {
            _state.value = _state.value.copy(buildStatus = ProjectBuildStatus.FAILED)
            reportFailure("Could not generate release", error)
        }
    }
}

fun IdeController.exportCartridge() {
    val current = _state.value
    if (current.isBuilding || !current.sourceLoaded) return
    stopRequested = false
    _state.value = current.copy(
        isBuilding = true,
        buildStatus = ProjectBuildStatus.COMPILING,
        status = "Exporting game cartridge…",
        output = "",
    )
    scope.launch {
        try {
            if (!saveSourceFiles(current.openSourceFiles)) {
                _state.value = _state.value.copy(
                    isBuilding = false,
                    buildStatus = ProjectBuildStatus.PENDING_CHANGES,
                    status = "Could not save game source",
                )
                return@launch
            }
            refreshSourceDirtyState()
            if (!saveAssetsForRelease()) {
                _state.value = _state.value.copy(buildStatus = ProjectBuildStatus.PENDING_CHANGES)
                return@launch
            }
            runDistributionTask("packageGameCartridge", "Cartridge exported", ".kcart")
        } catch (error: Exception) {
            _state.value = _state.value.copy(buildStatus = ProjectBuildStatus.FAILED)
            reportFailure("Could not export game cartridge", error)
        }
    }
}

internal suspend fun IdeController.runDistributionTask(task: String, successLabel: String, extension: String) {
    val exitCode = gradleRunner.run(
        project.root,
        task,
        onStarted = { if (stopRequested) gradleRunner.stop() },
        onOutput = ::appendOutput,
    )
    if (exitCode != 0) {
        _state.value = _state.value.copy(
            isBuilding = false,
            buildStatus = ProjectBuildStatus.FAILED,
            status = "$successLabel failed (exit $exitCode)",
        )
        return
    }
    val outputDirectory = project.root.resolve("build/distributions")
    val archive = Files.list(outputDirectory).use { stream ->
        stream.filter { it.fileName.toString().endsWith(extension, ignoreCase = true) }
            .max(Comparator.comparingLong { path -> Files.getLastModifiedTime(path).toMillis() })
            .orElseThrow { IOException("Could not find generated $extension archive") }
    }
    _state.value = _state.value.copy(
        isBuilding = false,
        buildStatus = ProjectBuildStatus.COMPILED,
        status = "$successLabel: ${archive.fileName}",
        output = _state.value.output + "$successLabel saved to $archive\n",
    )
}

internal suspend fun IdeController.generateReleaseGradle() {
    val releaseTask = "packageGameRelease"
    val exitCode = gradleRunner.run(
        project.root,
        releaseTask,
        onStarted = { if (stopRequested) gradleRunner.stop() },
        onOutput = ::appendOutput,
    )

    if (exitCode == 0) {
        val releaseDir = project.root.resolve("release")
        Files.createDirectories(releaseDir)

        val archive = Files.list(releaseDir).use { stream ->
            stream.filter { it.fileName.toString().endsWith(".zip") }
                .max(Comparator.comparingLong { path ->
                    Files.getLastModifiedTime(path).toMillis()
                })
                .orElseThrow { IOException("Could not find generated release ZIP") }
        }
        _state.value = _state.value.copy(
            isBuilding = false,
            buildStatus = ProjectBuildStatus.COMPILED,
            status = "Release generated: ${archive.fileName}",
            output = (_state.value.output +
                "Release saved to $releaseDir\n" +
                "The ZIP contains the game and its own Java runtime.\n"),
        )
    } else {
        _state.value = _state.value.copy(
            isBuilding = false,
            buildStatus = ProjectBuildStatus.FAILED,
            status = "Release failed (exit $exitCode)",
        )
    }
}

fun IdeController.hasUnsavedChanges(): Boolean =
    _state.value.sourceDirty ||
        spriteSheetEditor?.state?.value?.hasUnsavedChanges == true ||
        tileMapEditor?.state?.value?.hasUnsavedChanges == true

/**
 * Saves all modified project files before the user leaves the project.
 */
suspend fun IdeController.saveProjectBeforeLeaving(): Boolean {
    val editor = spriteSheetEditor
    val mapEditor = tileMapEditor
    return withContext(Dispatchers.IO) {
        try {
            if (!saveSourceFiles(_state.value.openSourceFiles)) return@withContext false
            if (editor?.state?.value?.hasUnsavedChanges == true) editor.saveAssets()
            if (mapEditor?.state?.value?.hasUnsavedChanges == true) mapEditor.save()
            refreshSourceDirtyState()
            true
        } catch (error: IOException) {
            reportFailure("Could not save project changes", error)
            false
        } catch (error: SecurityException) {
            reportFailure("Could not save project changes", error)
            false
        } catch (error: IllegalStateException) {
            reportFailure("Could not save project changes", error)
            false
        }
    }
}
