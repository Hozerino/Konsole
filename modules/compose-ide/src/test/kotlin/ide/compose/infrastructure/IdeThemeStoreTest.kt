package ide.compose.infrastructure

import androidx.compose.ui.graphics.Color
import ide.compose.ui.components.StudioColorToken
import ide.compose.ui.components.StudioThemeResolver
import ide.compose.ui.components.StudioThemeSettings
import ide.compose.ui.components.StudioThemes
import ide.compose.ui.components.K98Theme
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class IdeThemeStoreTest {
    @Test
    fun missingFileLoadsDefaultsWithoutCreatingAFile() {
        val root = Files.createTempDirectory("konsole-theme-missing")
        try {
            val file = root.resolve("ide-theme.json")
            val store = IdeThemeStore(file)
            assertEquals(StudioThemeSettings(), store.load())
            assertFalse(Files.exists(file))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun settingsRoundTripThroughInstallFolderJson() {
        val root = Files.createTempDirectory("konsole-theme-roundtrip")
        try {
            val file = root.resolve("ide-theme.json")
            val store = IdeThemeStore(file)
            val settings = StudioThemeSettings(
                baseId = "sharp",
                overrides = mapOf(
                    StudioColorToken.Window to Color(0xFF223344),
                    StudioColorToken.CodeKeyword to Color(0x80FFAA00),
                    StudioColorToken.Flag3 to Color(0xFF102030),
                ),
                uiFontId = "system-serif",
                monoFontId = "system-mono",
            )

            assertTrue(store.save(settings))
            val raw = Files.readString(file)
            assertTrue(raw.contains("\"schemaVersion\": 1"))
            assertTrue(raw.contains("\"selected\": \"sharp\""))
            assertTrue(raw.contains("\"base\": \"sharp\""))
            assertTrue(raw.contains("\"window\": \"#223344\""))
            assertTrue(raw.contains("\"codeKeyword\": \"#80FFAA00\""))
            assertTrue(raw.contains("\"resolvedColors\""))
            assertTrue(raw.contains("\"fonts\""))

            val loaded = store.load()
            assertEquals(settings, loaded)
            assertEquals(
                StudioThemeResolver.resolve(settings),
                StudioThemeResolver.resolve(loaded),
            )
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun malformedFileFallsBackSilentlyAndIsLeftUntouched() {
        val root = Files.createTempDirectory("konsole-theme-malformed")
        try {
            val file = root.resolve("ide-theme.json")
            val garbage = "{ this is not valid json"
            Files.writeString(file, garbage)
            val store = IdeThemeStore(file)

            assertEquals(StudioThemeSettings(), store.load())
            assertEquals(garbage, Files.readString(file))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun parserPreservesValidEntriesAndIgnoresUnknownOrInvalidOnes() {
        val root = Files.createTempDirectory("konsole-theme-partial")
        try {
            val file = root.resolve("ide-theme.json")
            val json = """
                {
                  "schemaVersion": 1,
                  "selected": "k98",
                  "base": "k98",
                  "overrides": {
                    "text": "#112233",
                    "unknownToken": "#445566",
                    "window": "not-a-color"
                  },
                  "resolvedColors": {
                    "panel": "#999999"
                  },
                  "fonts": { "ui": "vt323", "mono": "missing-mono", "extra": 4 },
                  "futureField": [1, 2, true, null]
                }
            """.trimIndent()
            Files.writeString(file, json)
            val store = IdeThemeStore(file)

            val loaded = store.load()
            assertEquals("k98", loaded.baseId)
            assertEquals(setOf(StudioColorToken.Text), loaded.overrides.keys)
            assertEquals(Color(0xFF112233), loaded.overrides[StudioColorToken.Text])
            assertEquals("vt323", loaded.uiFontId)
            assertEquals("vt323", loaded.monoFontId)
            val colors = StudioThemeResolver.resolve(loaded).colors
            assertEquals(Color(0xFF112233), colors.Text)
            assertEquals(K98Theme.colors.Window, colors.Window)
            // A known preset ignores resolvedColors drift; only valid overrides apply.
            assertEquals(K98Theme.colors.Panel, colors.Panel)
            assertEquals(json, Files.readString(file))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun futurePresetWithNoKnownBaseRecoversFromResolvedColorsAndValidOverrides() {
        val root = Files.createTempDirectory("konsole-theme-future")
        try {
            val file = root.resolve("ide-theme.json")
            val json = """
                {
                  "schemaVersion": 9,
                  "selected": "midnight-future",
                  "base": "midnight-future",
                  "mysteryFlag": true,
                  "overrides": {
                    "text": "#FF0000",
                    "notARealToken": "#00FF00"
                  },
                  "resolvedColors": {
                    "window": "#123456",
                    "panel": "#234567",
                    "flag1": "#ABCDEF",
                    "editorBackground": "oops",
                    "notARealToken": "#000000"
                  },
                  "fonts": { "ui": "system-serif", "mono": "system-mono" }
                }
            """.trimIndent()
            Files.writeString(file, json)
            val store = IdeThemeStore(file)

            val loaded = store.load()
            assertEquals("k98", loaded.baseId)
            assertEquals("system-serif", loaded.uiFontId)
            assertEquals("system-mono", loaded.monoFontId)
            assertFalse(StudioColorToken.EditorBackground in loaded.overrides)
            assertFalse(StudioColorToken.CodeKeyword in loaded.overrides)
            // Snapshot entries and explicit overrides both survive, with overrides winning.
            assertEquals(Color(0xFF123456), loaded.overrides[StudioColorToken.Window])
            assertEquals(Color(0xFF234567), loaded.overrides[StudioColorToken.Panel])
            assertEquals(Color(0xFFABCDEF), loaded.overrides[StudioColorToken.Flag1])
            assertEquals(Color(0xFFFF0000), loaded.overrides[StudioColorToken.Text])

            val colors = StudioThemeResolver.resolve(loaded).colors
            assertEquals(Color(0xFF123456), colors.Window)
            assertEquals(Color(0xFF234567), colors.Panel)
            assertEquals(Color(0xFFABCDEF), colors.FlagColors[0])
            assertEquals(Color(0xFFFF0000), colors.Text)
            assertEquals(K98Theme.colors.EditorBackground, colors.EditorBackground)
            assertEquals(json, Files.readString(file))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun unknownBaseWithoutSnapshotKeepsValidOverridesOverK98Defaults() {
        val root = Files.createTempDirectory("konsole-theme-overrides-only")
        try {
            val file = root.resolve("ide-theme.json")
            Files.writeString(
                file,
                """
                    {
                      "schemaVersion": 1,
                      "base": "unknown-preset",
                      "overrides": { "accent": "#00AA88" }
                    }
                """.trimIndent(),
            )
            val loaded = IdeThemeStore(file).load()
            assertEquals("k98", loaded.baseId)
            assertEquals(Color(0xFF00AA88), loaded.overrides[StudioColorToken.Accent])
            val colors = StudioThemeResolver.resolve(loaded).colors
            assertEquals(Color(0xFF00AA88), colors.Accent)
            assertNotEquals(K98Theme.colors.Accent, colors.Accent)
            assertEquals(K98Theme.colors.Window, colors.Window)
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun fileWithNothingUsableFallsBackToK98DefaultsAndStaysUntouched() {
        val root = Files.createTempDirectory("konsole-theme-unusable")
        try {
            val file = root.resolve("ide-theme.json")
            val json = """
                {
                  "schemaVersion": 1,
                  "selected": "missing",
                  "base": "missing",
                  "overrides": { "window": "nope", "ghost": "#123456" },
                  "resolvedColors": { "panel": "nope" },
                  "fonts": { "ui": "nope", "mono": "nope" }
                }
            """.trimIndent()
            Files.writeString(file, json)
            val store = IdeThemeStore(file)

            val loaded = store.load()
            assertEquals(StudioThemeSettings(), loaded)
            assertEquals(K98Theme, StudioThemeResolver.resolve(loaded))
            assertEquals(json, Files.readString(file))
            assertTrue(StudioThemes.byId("k98") === K98Theme)
        } finally {
            root.toFile().deleteRecursively()
        }
    }
}
