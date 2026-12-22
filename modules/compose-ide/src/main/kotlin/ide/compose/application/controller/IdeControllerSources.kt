package ide.compose.application.controller

import ide.compose.application.model.*
import ide.compose.domain.SourceDocument
import kotlinx.coroutines.launch
import java.io.IOException

fun IdeController.selectSourceFile(path: String) {
    val current = _state.value
    if (path !in current.sourceFiles && current.openSourceFiles.none { it.path == path }) return
    val alreadyOpen = current.openSourceFiles.any { it.path == path }
    if (alreadyOpen) {
        _state.value = current.copy(
            activeSourceFile = path,
            sourcePath = project.root.resolve(path).toString(),
        )
        return
    }
    try {
        val source = project.readSource(path)
        savedSources[path] = source
        val editable = path.endsWith(".kt")
        val fileName = project.root.resolve(path).fileName
        _state.value = current.copy(
            openSourceFiles = current.openSourceFiles + SourceDocument(
                path = path,
                content = source,
                isEditable = editable,
            ),
            activeSourceFile = path,
            sourcePath = project.root.resolve(path).toString(),
            status = if (editable) "Editing $fileName" else "Viewing $fileName",
        )
    } catch (error: IOException) {
        reportFailure("Could not open source file", error)
    } catch (error: SecurityException) {
        reportFailure("Could not open source file", error)
    } catch (error: IllegalArgumentException) {
        reportFailure("Could not open source file", error)
    }
}

fun IdeController.openProjectAsset(kind: ide.compose.domain.ProjectAssetKind) {
    if (kind == ide.compose.domain.ProjectAssetKind.SPRITESHEET) return
    val current = _state.value
    try {
        val path = project.textAssetPath(kind)
        val alreadyOpen = current.openSourceFiles.any { it.path == path }
        if (alreadyOpen) {
            selectSourceFile(path)
            return
        }
        val content = project.readTextAsset(kind)
        val editable = kind == ide.compose.domain.ProjectAssetKind.PROPERTIES
        savedSources[path] = content
        _state.value = current.copy(
            openSourceFiles = current.openSourceFiles + SourceDocument(path, content, isEditable = editable),
            activeSourceFile = path,
            sourcePath = project.root.resolve(path).toString(),
            status = if (editable) "Editing ${project.root.resolve(path).fileName}" else "Viewing ${project.root.resolve(path).fileName}",
        )
    } catch (error: IOException) {
        reportFailure("Could not open project asset", error)
    } catch (error: SecurityException) {
        reportFailure("Could not open project asset", error)
    } catch (error: IllegalArgumentException) {
        reportFailure("Could not open project asset", error)
    }
}

fun IdeController.closeSourceFile(path: String, saveChanges: Boolean) {
    val document = _state.value.openSourceFiles.firstOrNull { it.path == path } ?: return
    if (!saveChanges || !document.isDirty) {
        removeOpenSourceFile(path)
        return
    }

    scope.launch {
        try {
            saveEditorDocument(path, document.content)
            savedSources[path] = document.content
            val latest = _state.value.openSourceFiles.firstOrNull { it.path == path }
            if (latest?.content != document.content) {
                _state.value = _state.value.copy(
                    status = "The file changed while it was being saved; the tab remains open.",
                )
                return@launch
            }
            removeOpenSourceFile(path)
        } catch (error: IOException) {
            reportFailure("Could not save $path", error)
        } catch (error: SecurityException) {
            reportFailure("Could not save $path", error)
        } catch (error: IllegalArgumentException) {
            reportFailure("Could not save $path", error)
        } catch (error: IllegalStateException) {
            reportFailure("Could not save $path", error)
        }
    }
}

internal fun IdeController.removeOpenSourceFile(path: String) {
    val current = _state.value
    val index = current.openSourceFiles.indexOfFirst { it.path == path }
    if (index < 0) return
    val documents = current.openSourceFiles.filterNot { it.path == path }
    val nextPath = if (current.activeSourceFile == path) {
        documents.getOrNull(index.coerceAtMost(documents.lastIndex))?.path.orEmpty()
    } else {
        current.activeSourceFile
    }
    savedSources.remove(path)
    _state.value = current.copy(
        openSourceFiles = documents,
        activeSourceFile = nextPath,
        sourcePath = nextPath.takeIf(String::isNotEmpty)
            ?.let { project.root.resolve(it).toString() }
            ?: project.sourcePath.toString(),
        status = "Closed ${path.substringAfterLast('/')}",
    )
}

fun IdeController.createSourceFile(fileName: String): Boolean {
    return try {
        val path = project.createSourceFile(fileName)
        val source = project.readSource(path)
        savedSources[path] = source
        _state.value = _state.value.copy(
            sourceFiles = project.sourceFiles(),
            openSourceFiles = _state.value.openSourceFiles + SourceDocument(path, source),
            activeSourceFile = path,
            sourcePath = project.root.resolve(path).toString(),
            projectTree = project.projectTree(),
            status = "Created ${fileName}",
            output = _state.value.output,
        )
        true
    } catch (error: IOException) {
        reportFailure("Could not create source file", error)
        false
    } catch (error: SecurityException) {
        reportFailure("Could not create source file", error)
        false
    } catch (error: IllegalArgumentException) {
        reportFailure("Could not create source file", error)
        false
    }
}

fun IdeController.renameSourceEntry(path: String, newName: String): Boolean {
    return try {
        val newPath = project.renameSourceEntry(path, newName)
        val updatedDocuments = _state.value.openSourceFiles.map { document ->
            if (document.path == path || document.path.startsWith("$path/")) {
                document.copy(path = newPath + document.path.removePrefix(path))
            } else {
                document
            }
        }
        val savedEntries = savedSources.entries.toList()
        savedEntries.filter { it.key == path || it.key.startsWith("$path/") }.forEach { entry ->
            savedSources.remove(entry.key)
            savedSources[newPath + entry.key.removePrefix(path)] = entry.value
        }
        val activePath = if (_state.value.activeSourceFile == path ||
            _state.value.activeSourceFile.startsWith("$path/")
        ) {
            newPath + _state.value.activeSourceFile.removePrefix(path)
        } else {
            _state.value.activeSourceFile
        }
        _state.value = _state.value.copy(
            sourceFiles = project.sourceFiles(),
            openSourceFiles = updatedDocuments,
            activeSourceFile = activePath,
            sourcePath = activePath.takeIf(String::isNotEmpty)
                ?.let { project.root.resolve(it).toString() }
                ?: _state.value.sourcePath,
            projectTree = project.projectTree(),
            status = "Renamed ${path.substringAfterLast('/')}",
        )
        true
    } catch (error: IOException) {
        reportFailure("Could not rename source entry", error)
        false
    } catch (error: SecurityException) {
        reportFailure("Could not rename source entry", error)
        false
    } catch (error: IllegalArgumentException) {
        reportFailure("Could not rename source entry", error)
        false
    }
}

fun IdeController.deleteSourceEntry(path: String): Boolean {
    return try {
        project.deleteSourceEntry(path)
        val current = _state.value
        val updatedDocuments = current.openSourceFiles.filterNot {
            it.path == path || it.path.startsWith("$path/")
        }
        savedSources.keys
            .filter { it == path || it.startsWith("$path/") }
            .forEach(savedSources::remove)
        val activeWasDeleted = current.activeSourceFile == path ||
            current.activeSourceFile.startsWith("$path/")
        val nextPath = if (activeWasDeleted) {
            updatedDocuments.firstOrNull()?.path ?: project.sourceFiles().firstOrNull().orEmpty()
        } else {
            current.activeSourceFile
        }
        _state.value = current.copy(
            sourceFiles = project.sourceFiles(),
            openSourceFiles = updatedDocuments,
            activeSourceFile = nextPath,
            sourcePath = nextPath.takeIf(String::isNotEmpty)
                ?.let { project.root.resolve(it).toString() }
                ?: project.sourcePath.toString(),
            projectTree = project.projectTree(),
            status = "Deleted ${path.substringAfterLast('/')}",
        )
        if (activeWasDeleted && nextPath.isNotEmpty() &&
            updatedDocuments.none { it.path == nextPath }
        ) {
            selectSourceFile(nextPath)
        }
        true
    } catch (error: IOException) {
        reportFailure("Could not delete source entry", error)
        false
    } catch (error: SecurityException) {
        reportFailure("Could not delete source entry", error)
        false
    } catch (error: IllegalArgumentException) {
        reportFailure("Could not delete source entry", error)
        false
    }
}
