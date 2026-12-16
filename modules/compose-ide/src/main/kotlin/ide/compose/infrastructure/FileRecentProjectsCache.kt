package ide.compose.infrastructure

import ide.compose.application.ports.RecentProjectStore
import ide.compose.domain.RecentProject
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.util.Properties

/**
 * Tiny properties-file cache stored beside the IDE. It intentionally keeps only
 * the recent projects' name, version, and path.
 */
class FileRecentProjectsCache(
    private val file: Path,
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
) : RecentProjectStore {
    @Synchronized
    override fun load(): List<RecentProject> = runCatching {
        if (!Files.isRegularFile(file)) return@runCatching emptyList()
        val properties = Properties()
        Files.newInputStream(file).use(properties::load)
        val count = properties.getProperty(COUNT_KEY)?.toIntOrNull()?.coerceIn(0, maxEntries) ?: 0
        buildList {
            for (index in 0 until count) {
                val path = properties.getProperty("recent.$index.path")?.takeIf { it.isNotBlank() }
                    ?: continue
                val fallbackName = runCatching { Paths.get(path).fileName?.toString() }.getOrNull()
                val name = properties.getProperty("recent.$index.name")
                    ?.takeIf { it.isNotBlank() }
                    ?: fallbackName?.takeIf { it.isNotBlank() }
                    ?: continue
                val version = properties.getProperty("recent.$index.version")
                    ?.takeIf { it.isNotBlank() }
                    ?: UNKNOWN_VERSION
                add(RecentProject(name, version, path))
            }
        }.distinctBy { normalizedPath(it.path) }
    }.getOrDefault(emptyList())

    @Synchronized
    override fun record(project: RecentProject): List<RecentProject> {
        val normalized = project.copy(
            path = normalizedPath(project.path),
            version = project.version.ifBlank { UNKNOWN_VERSION },
        )
        val updated = (listOf(normalized) + load().filterNot {
            normalizedPath(it.path) == normalized.path
        }).take(maxEntries)
        runCatching { save(updated) }
        return updated
    }

    private fun save(projects: List<RecentProject>) {
        val parent = file.toAbsolutePath().normalize().parent
        if (parent != null) Files.createDirectories(parent)
        val properties = Properties().apply {
            setProperty(COUNT_KEY, projects.size.toString())
            projects.forEachIndexed { index, project ->
                setProperty("recent.$index.name", project.name)
                setProperty("recent.$index.version", project.version)
                setProperty("recent.$index.path", project.path)
            }
        }
        val temp = file.resolveSibling("${file.fileName}.tmp")
        Files.newOutputStream(temp).use { properties.store(it, null) }
        try {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: Exception) {
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun normalizedPath(value: String): String =
        runCatching { Paths.get(value).toAbsolutePath().normalize().toString() }.getOrDefault(value)

    private companion object {
        const val COUNT_KEY = "recent.count"
        const val DEFAULT_MAX_ENTRIES = 8
        const val UNKNOWN_VERSION = "UNKNOWN VERSION"
    }
}
