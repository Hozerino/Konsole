package ide.compose.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import java.util.Locale

internal fun List<Color>.replacingFlag(index: Int, value: Color): List<Color> {
    val updated = toMutableList()
    while (updated.size <= index) updated.add(value)
    updated[index] = value
    return updated
}

/**
 * Auto-derives related tones from an edited source token. Only tokens whose
 * source chain contains an explicit override are derived, so untouched presets
 * keep their authored values exactly.
 */
internal fun deriveStudioColor(token: StudioColorToken, source: Color, isDark: Boolean): Color {
    val sourceLuminance = source.luminance()
    val lightSource = sourceLuminance > 0.42f
    val contrast = if (lightSource) Color.Black else Color.White
    return when (token) {
        StudioColorToken.Panel -> source
        StudioColorToken.PanelRaised ->
            lerp(source, Color.White, if (isDark) 0.06f else 0.12f)
        StudioColorToken.TitleBarInactive -> {
            val gray = Color(sourceLuminance, sourceLuminance, sourceLuminance)
            lerp(source, gray, 0.72f)
        }
        StudioColorToken.TitleBarText -> contrast
        StudioColorToken.TitleBarTextInactive -> lerp(contrast, source, 0.35f)
        StudioColorToken.TextMuted -> source.copy(alpha = 0.72f)
        StudioColorToken.TextFaint -> source.copy(alpha = 0.50f)
        StudioColorToken.TextBright -> source
        StudioColorToken.AccentText ->
            if (sourceLuminance > 0.5f) Color(0xFF17130A) else Color.White
        StudioColorToken.AccentSoft -> source.copy(alpha = 0.20f)
        StudioColorToken.SelectionBorder -> lerp(source, contrast, 0.30f)
        StudioColorToken.OnSelection -> contrast
        StudioColorToken.Border -> lerp(source, contrast, 0.35f)
        StudioColorToken.BorderStrong -> lerp(source, contrast, 0.75f)
        StudioColorToken.BevelLight ->
            lerp(source, Color.White, if (isDark) 0.24f else 0.55f)
        StudioColorToken.BevelSoftLight ->
            lerp(source, Color.White, if (isDark) 0.10f else 0.16f)
        StudioColorToken.BevelShadow ->
            lerp(source, Color.Black, if (isDark) 0.50f else 0.32f)
        StudioColorToken.BevelDark ->
            lerp(source, Color.Black, if (isDark) 0.72f else 0.92f)
        StudioColorToken.Hover ->
            if (lightSource) Color.Black.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.08f)
        StudioColorToken.Pressed ->
            lerp(source, contrast, if (isDark) 0.12f else 0.18f)
        StudioColorToken.PressedStrong ->
            lerp(source, contrast, if (isDark) 0.28f else 0.50f)
        StudioColorToken.PressedBorder -> lerp(source, contrast, 0.55f)
        StudioColorToken.WorkspaceCheckerLight -> lerp(source, contrast, 0.28f)
        StudioColorToken.WorkspaceCheckerDark -> lerp(source, contrast, 0.12f)
        StudioColorToken.WorkspaceGrid -> contrast.copy(alpha = 0.35f)
        StudioColorToken.WorkspaceGridStrong -> contrast.copy(alpha = 0.75f)
        StudioColorToken.InputBackground -> source
        StudioColorToken.SearchHighlightActive -> lerp(source, Color(0xFFFF8800), 0.35f)
        StudioColorToken.StatusBuilding,
        StudioColorToken.StatusRunning,
        StudioColorToken.StatusCrashed -> source
        else -> source
    }
}

/** User-editable theme state: a base preset, token overrides, and font picks. */
internal data class StudioThemeSettings(
    val baseId: String = StudioThemes.default.id,
    val overrides: Map<StudioColorToken, Color> = emptyMap(),
    val uiFontId: String = StudioFonts.DefaultUiId,
    val monoFontId: String = StudioFonts.DefaultCodeId,
) {
    fun withOverride(base: StudioThemeSpec, token: StudioColorToken, color: Color): StudioThemeSettings {
        val updated = overrides.toMutableMap()
        if (color == token.get(base.colors)) {
            updated.remove(token)
        } else {
            updated[token] = color
        }
        return copy(overrides = updated)
    }

    fun resetToken(token: StudioColorToken): StudioThemeSettings =
        copy(overrides = overrides - token)

    fun resetColors(): StudioThemeSettings = copy(overrides = emptyMap())

    fun resetToPresetDefaults(): StudioThemeSettings =
        StudioThemeSettings(baseId = StudioThemes.resolve(baseId).id)

    fun sanitized(): StudioThemeSettings = copy(
        baseId = StudioThemes.resolve(baseId).id,
        uiFontId = StudioFonts.uiOption(uiFontId).id,
        monoFontId = StudioFonts.codeOption(monoFontId).id,
        overrides = overrides.filterKeys { it in StudioColorToken.entries },
    )
}

internal object StudioThemeResolver {
    fun resolveColors(base: StudioThemeSpec, overrides: Map<StudioColorToken, Color>): StudioColors {
        val effectiveOverrides = overrides.filter { (token, color) -> color != token.get(base.colors) }
        val cache = mutableMapOf<StudioColorToken, Color>()

        fun hasChainOverride(token: StudioColorToken): Boolean =
            token in effectiveOverrides || token.derivedFrom?.let(::hasChainOverride) == true

        fun resolveToken(token: StudioColorToken): Color {
            cache[token]?.let { return it }
            val explicit = effectiveOverrides[token]
            val derived = token.derivedFrom?.takeIf { hasChainOverride(it) }?.let { source ->
                deriveStudioColor(token, resolveToken(source), base.isDark)
            }
            val value = explicit ?: derived ?: token.get(base.colors)
            cache[token] = value
            return value
        }

        var colors = base.colors
        StudioColorToken.entries.forEach { token ->
            colors = token.set(colors, resolveToken(token))
        }
        return colors
    }

    fun resolve(settings: StudioThemeSettings): StudioThemeSpec {
        val clean = settings.sanitized()
        val base = StudioThemes.resolve(clean.baseId)
        val colors = resolveColors(base, clean.overrides)
        val ui = StudioFonts.uiOption(clean.uiFontId)
        val mono = StudioFonts.codeOption(clean.monoFontId)
        return StudioThemeSpec(
            id = base.id,
            name = base.name,
            isDark = base.isDark,
            colors = colors,
            type = studioTypography(ui.family, mono.family),
        )
    }
}

internal fun Color.toStudioHex(): String {
    val argb = toArgb()
    val alpha = (argb ushr 24) and 0xFF
    return if (alpha == 0xFF) {
        String.format(Locale.ROOT, "#%06X", argb and 0xFFFFFF)
    } else {
        String.format(Locale.ROOT, "#%08X", argb)
    }
}

internal fun parseStudioHex(input: String): Color? {
    val hex = input.trim().removePrefix("#")
    if (hex.length != 6 && hex.length != 8) return null
    if (hex.any { !(it.isDigit() || it.lowercaseChar() in 'a'..'f') }) return null
    val value = hex.toLongOrNull(16) ?: return null
    val argb = if (hex.length == 6) 0xFF000000L or value else value
    return Color(argb.toInt())
}
