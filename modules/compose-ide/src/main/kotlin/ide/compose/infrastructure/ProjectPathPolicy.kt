package ide.compose.infrastructure

import java.nio.file.Files
import java.nio.file.Path

/** Normalizes repository paths and rejects symlinks below the project root. */
internal class ProjectPathPolicy(private val root: Path) {
    fun hasSymlinkFromRoot(path: Path): Boolean {
        val normalized = path.toAbsolutePath().normalize()
        if (!normalized.startsWith(root)) return true
        var current = root
        for (segment in root.relativize(normalized)) {
            current = current.resolve(segment)
            if (Files.isSymbolicLink(current)) return true
        }
        return false
    }

    fun toProjectRelativePath(path: Path): String =
        root.relativize(path).toString().replace('\\', '/')
}
