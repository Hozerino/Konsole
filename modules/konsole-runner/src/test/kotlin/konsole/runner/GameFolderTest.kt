package konsole.runner

import konsole.runner.adapters.out.content.GameFolder
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GameFolderTest {
    @Test
    fun opensCompiledProjectResourcesAndAssets() {
        val root = Files.createTempDirectory("konsole-game-folder-test-")
        try {
            val classes = root.resolve("build/classes/kotlin/main/fixture")
            val resources = root.resolve("build/resources/main/game")
            val assets = root.resolve("assets/game")
            Files.createDirectories(classes)
            Files.createDirectories(resources)
            Files.createDirectories(assets)
            val fixtureBytes = GameFolderTest::class.java.classLoader
                .getResourceAsStream("fixture/FolderGame.class")!!
                .use { it.readBytes() }
            Files.write(classes.resolve("FolderGame.class"), fixtureBytes)
            Files.writeString(resources.resolve("palette.txt"), "FOLDER_BG=112233FF")
            Files.writeString(
                resources.resolve("konsole.properties"),
                "screen.width=320\nscreen.height=180",
            )
            Files.writeString(assets.resolve("sprites.png"), "placeholder")

            GameFolder.open(root).use { folder ->
                assertEquals("fixture.FolderGame", folder.entryPoint)
                assertEquals(root.resolve("assets"), folder.assetsDirectory())
                assertEquals("320", folder.gameProperties().getProperty("screen.width"))
                assertTrue(folder.classLoader.getResource("game/palette.txt") != null)
                folder.loadPalette()
                assertEquals(0x112233FF, konsole.Palette.resolve("FOLDER_BG"))
            }
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun rejectsProjectFolderWithoutCompiledGameClasses() {
        val root = Files.createTempDirectory("konsole-empty-game-folder-")
        try {
            kotlin.test.assertFailsWith<IllegalArgumentException> { GameFolder.open(root) }
        } finally {
            root.toFile().deleteRecursively()
        }
    }
}
