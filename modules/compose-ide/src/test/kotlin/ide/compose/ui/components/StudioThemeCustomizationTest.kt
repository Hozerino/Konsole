package ide.compose.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StudioThemeCustomizationTest {
    @Test
    fun sharpIsADarkK98RecolorUsingTheOriginalDarkPalette() {
        assertTrue(SharpTheme.isDark)
        assertEquals("sharp", SharpTheme.id)
        assertEquals("Sharp", SharpTheme.name)
        assertEquals(listOf("k98", "sharp"), StudioThemes.presets.map { it.id })

        val colors = SharpTheme.colors
        assertEquals(Color(0xFF101216), colors.Window)
        assertEquals(Color(0xFF17191E), colors.Panel)
        assertEquals(Color(0xFF14161A), colors.EditorBackground)
        assertEquals(Color(0xFF0E1013), colors.InputBackground)
        assertEquals(Color(0xFFC4CAD2), colors.Text)
        assertEquals(Color(0xFFF0F2F5), colors.TextBright)
        assertEquals(Color(0xFFF2C14E), colors.Accent)
        assertEquals(Color(0xFF17130A), colors.AccentText)
        assertEquals(Color(0xFF242B34), colors.Selection)
        assertEquals(Color(0xFF3D4653), colors.SelectionBorder)
        assertEquals(Color(0xFFE0A458), colors.CodeKeyword)
        assertEquals(Color(0xFF303845), colors.Pressed)
        assertEquals(K98Theme.type, SharpTheme.type)
    }

    @Test
    fun defaultSettingsResolveToTheK98ThemeExactly() {
        assertEquals("K98", K98Theme.name)
        val resolved = StudioThemeResolver.resolve(StudioThemeSettings())
        assertEquals(K98Theme, resolved)
    }

    @Test
    fun fontCatalogOffersBundledAndSystemChoicesWithBundledDefaults() {
        assertEquals(
            listOf("pixelify", "vt323", "system-sans", "system-serif", "system-mono"),
            StudioFonts.uiOptions.map { it.id },
        )
        assertEquals(
            listOf("vt323", "system-mono", "system-sans", "system-serif"),
            StudioFonts.codeOptions.map { it.id },
        )

        val defaults = StudioThemeResolver.resolve(StudioThemeSettings())
        assertEquals(StudioFonts.Pixelify.family, defaults.type.ui)
        assertEquals(StudioFonts.Vt323.family, defaults.type.mono)

        val chosen = StudioThemeResolver.resolve(
            StudioThemeSettings(uiFontId = "system-serif", monoFontId = "system-mono"),
        )
        assertEquals(FontFamily.Serif, chosen.type.ui)
        assertEquals(FontFamily.Monospace, chosen.type.mono)

        val uiOnly = StudioThemeResolver.resolve(StudioThemeSettings(uiFontId = "vt323"))
        assertEquals(StudioFonts.Vt323.family, uiOnly.type.ui)
        assertEquals(StudioFonts.Vt323.family, uiOnly.type.mono)

        val codeOnly = StudioThemeResolver.resolve(StudioThemeSettings(monoFontId = "system-mono"))
        assertEquals(StudioFonts.Pixelify.family, codeOnly.type.ui)
        assertEquals(FontFamily.Monospace, codeOnly.type.mono)
        assertEquals(FontFamily.Monospace, codeOnly.type.code.fontFamily)

        val fallback = StudioThemeResolver.resolve(
            StudioThemeSettings(uiFontId = "missing-ui", monoFontId = "missing-code"),
        )
        assertEquals(defaults.type, fallback.type)
        // Pixelify is offered for interface text but not for the code selector.
        assertEquals("vt323", StudioFonts.codeOption("pixelify").id)
    }

    @Test
    fun simpleOverridesDeriveRelatedTonesUntilAdvancedOverrideTakesPrecedence() {
        val newWindow = Color(0xFF204060)
        val settings = StudioThemeSettings().withOverride(
            K98Theme,
            StudioColorToken.Window,
            newWindow,
        )
        val derived = StudioThemeResolver.resolve(settings).colors
        assertEquals(newWindow, derived.Window)
        assertEquals(newWindow, derived.Panel)
        assertNotEquals(K98Theme.colors.Border, derived.Border)
        assertEquals(
            deriveStudioColor(StudioColorToken.Border, newWindow, isDark = false),
            derived.Border,
        )
        assertEquals(K98Theme.colors.TitleBar, derived.TitleBar)

        val manualPanel = Color(0xFF112233)
        val manualSettings = settings.withOverride(
            K98Theme,
            StudioColorToken.Panel,
            manualPanel,
        )
        val manual = StudioThemeResolver.resolve(manualSettings).colors
        assertEquals(newWindow, manual.Window)
        assertEquals(manualPanel, manual.Panel)

        val reset = StudioThemeResolver.resolve(manualSettings.resetToken(StudioColorToken.Panel)).colors
        assertEquals(newWindow, reset.Panel)
    }

    @Test
    fun accentAndSelectionOverridesDeriveReadableContrastColors() {
        val yellow = Color(0xFFFFFF00)
        val settings = StudioThemeSettings()
            .withOverride(K98Theme, StudioColorToken.Accent, yellow)
            .withOverride(K98Theme, StudioColorToken.Selection, yellow)
        val colors = StudioThemeResolver.resolve(settings).colors
        assertEquals(yellow, colors.Accent)
        assertNotEquals(K98Theme.colors.AccentText, colors.AccentText)
        assertEquals(yellow, colors.Selection)
        assertNotEquals(K98Theme.colors.OnSelection, colors.OnSelection)
    }

    @Test
    fun flagTokenOverridesUpdateIndividualFlagPaletteSlots() {
        val custom = Color(0xFF123456)
        val settings = StudioThemeSettings().withOverride(
            K98Theme,
            StudioColorToken.Flag2,
            custom,
        )
        val colors = StudioThemeResolver.resolve(settings).colors
        assertEquals(K98Theme.colors.FlagColors[0], colors.FlagColors[0])
        assertEquals(custom, colors.FlagColors[1])
        assertEquals(K98Theme.colors.FlagColors[2], colors.FlagColors[2])
    }

    @Test
    fun hexColorsFormatAndParseIncludingAlpha() {
        assertEquals("#C0C0C0", Color(0xFFC0C0C0).toStudioHex())
        assertEquals("#14000000", Color(0x14000000).toStudioHex())
        assertEquals(Color(0xFFC0C0C0), parseStudioHex("#c0c0c0"))
        assertEquals(Color(0x14000000), parseStudioHex("#14000000"))
        assertEquals(Color(0xFF112233), parseStudioHex("112233"))
        assertNull(parseStudioHex("#12345"))
        assertNull(parseStudioHex("#GGGGGG"))
        assertNull(parseStudioHex("not-a-color"))
    }

    @Test
    fun hsvConversionRoundTripsColorsAndPreservesAlpha() {
        val red = Color(0xFFFF0000)
        val redHsv = red.toStudioHsv()
        assertEquals(0f, redHsv.hue)
        assertEquals(1f, redHsv.saturation)
        assertEquals(1f, redHsv.value)
        assertEquals(red, studioHsvColor(redHsv.hue, redHsv.saturation, redHsv.value, 1f))

        val greenHsv = Color(0xFF00FF00).toStudioHsv()
        assertEquals(120f, greenHsv.hue)
        val blueHsv = Color(0xFF0000FF).toStudioHsv()
        assertEquals(240f, blueHsv.hue)
        assertEquals(red, studioHsvColor(360f, 1f, 1f, 1f))

        val samples = listOf(
            Color(0xFF336699),
            Color(0x80FF8800),
            Color(0xFF000000),
            Color(0xFFFFFFFF),
            Color(0xFF808080),
            Color(0x00000000),
        )
        samples.forEach { sample ->
            val hsv = sample.toStudioHsv()
            assertEquals(
                sample,
                studioHsvColor(hsv.hue, hsv.saturation, hsv.value, sample.alpha),
            )
        }
        assertEquals(0f, Color(0xFF808080).toStudioHsv().saturation)
        assertEquals(0f, Color(0xFF000000).toStudioHsv().value)
    }
}
