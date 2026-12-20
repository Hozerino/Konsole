package konsole.runner

import konsole.runner.adapters.out.content.GameCartridge
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull

class GameCartridgeTest {
    @Test
    fun opensVersionedCartridgeResourcesAndCleansUp() {
        val archive = createCartridge(
            "game/palette.txt" to "CART_BG=112233FF",
            "game/konsole.properties" to "screen.width=320\nscreen.height=180",
        )
        try {
            val cartridge = GameCartridge.open(archive)
            val extractedDirectory = cartridge.assetsDirectory()
            cartridge.use {
                assertEquals("game.FakeGame", cartridge.entryPoint)
                assertEquals("320", cartridge.gameProperties().getProperty("screen.width"))
                assertNotNull(cartridge.resource("game/palette.txt"))
                cartridge.loadPalette()
                assertEquals(0x112233FF, konsole.Palette.resolve("CART_BG"))
            }
            assertFalse(Files.exists(extractedDirectory))
        } finally {
            Files.deleteIfExists(archive)
        }
    }

    @Test
    fun keepsEmbeddedKotlinSourcesInExtractedCartridge() {
        val source = "package game\n\nclass FakeGame\n"
        val archive = createCartridge("src/main/kotlin/game/FakeGame.kt" to source)
        try {
            val cartridge = GameCartridge.open(archive)
            val extractedDirectory = cartridge.assetsDirectory()
            cartridge.use {
                assertEquals(
                    source,
                    Files.readString(extractedDirectory.resolve("src/main/kotlin/game/FakeGame.kt")),
                )
            }
            assertFalse(Files.exists(extractedDirectory))
        } finally {
            Files.deleteIfExists(archive)
        }
    }

    @Test
    fun rejectsUnsafeArchivePaths() {
        val archive = createCartridge("../outside.txt" to "not allowed")
        try {
            assertFailsWith<IllegalArgumentException> { GameCartridge.open(archive) }
        } finally {
            Files.deleteIfExists(archive)
        }
    }

    private fun createCartridge(vararg files: Pair<String, String>) =
        Files.createTempFile("konsole-cartridge-test-", ".kcart").also { path ->
            ZipOutputStream(Files.newOutputStream(path)).use { zip ->
                val entries = listOf(
                    "META-INF/konsole-cartridge.properties" to
                        "formatVersion=1\napiVersion=1\nentryPoint=game.FakeGame\n",
                ) + files
                entries.forEach { (name, contents) ->
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(contents.toByteArray())
                    zip.closeEntry()
                }
            }
        }
}
