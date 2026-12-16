package ide.compose.infrastructure

import ide.compose.domain.RecentProject
import java.nio.file.Files
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FileRecentProjectsCacheTest {
    @Test
    fun storesOnlyRecentProjectFieldsAndKeepsMostRecentFirst() {
        val root = Files.createTempDirectory("konsole-cache-test")
        try {
            val file = root.resolve("ide-cache.properties")
            val cache = FileRecentProjectsCache(file, maxEntries = 2)
            val first = RecentProject("First", "0.0.1", root.resolve("first").toString())
            val second = RecentProject("Second", "0.0.2", root.resolve("second").toString())

            cache.record(first)
            cache.record(second)
            cache.record(first.copy(version = "0.0.3"))

            val loaded = cache.load()
            assertEquals(listOf("First", "Second"), loaded.map { it.name })
            assertEquals("0.0.3", loaded.first().version)
            assertEquals(root.resolve("first").toAbsolutePath().normalize().toString(), loaded.first().path)

            val properties = Properties()
            Files.newInputStream(file).use(properties::load)
            assertEquals("2", properties.getProperty("recent.count"))
            assertEquals("First", properties.getProperty("recent.0.name"))
            assertEquals("0.0.3", properties.getProperty("recent.0.version"))
            assertTrue(properties.keys.all { it.toString().startsWith("recent.") })
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun missingOrMalformedCacheLoadsAsEmpty() {
        val root = Files.createTempDirectory("konsole-cache-malformed")
        try {
            val file = root.resolve("ide-cache.properties")
            val cache = FileRecentProjectsCache(file)
            assertTrue(cache.load().isEmpty())

            Files.writeString(file, "recent.count=1\nrecent.0.name=MissingPath\n")
            assertTrue(cache.load().isEmpty())
        } finally {
            root.toFile().deleteRecursively()
        }
    }
}
