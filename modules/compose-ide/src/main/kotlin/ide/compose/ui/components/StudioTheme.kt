package ide.compose.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

internal val K98Typography = studioTypography(StudioFonts.Pixelify.family, StudioFonts.Vt323.family)

internal fun studioTypography(ui: FontFamily, mono: FontFamily): StudioTypography = StudioTypography(
    ui = ui,
    mono = mono,
    body = TextStyle(fontFamily = ui, fontSize = 12.sp, lineHeight = 16.sp),
    small = TextStyle(fontFamily = ui, fontSize = 11.sp, lineHeight = 14.sp),
    label = TextStyle(
        fontFamily = ui,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.sp,
    ),
    heading = TextStyle(
        fontFamily = ui,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Bold,
    ),
    title = TextStyle(
        fontFamily = ui,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Bold,
    ),
    display = TextStyle(
        fontFamily = ui,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
    ),
    code = TextStyle(fontFamily = mono, fontSize = 16.sp, lineHeight = 20.sp),
    codeSmall = TextStyle(fontFamily = mono, fontSize = 14.sp, lineHeight = 17.sp),
)

internal val K98Theme = StudioThemeSpec(
    id = "k98",
    name = "K98",
    isDark = false,
    colors = StudioColors(
        Desktop = Color(0xFF008080),
        Window = Color(0xFFC0C0C0),
        Panel = Color(0xFFC0C0C0),
        PanelRaised = Color(0xFFC0C0C0),
        EditorBackground = Color(0xFFFFFFFF),
        InputBackground = Color(0xFFFFFFFF),
        WorkspaceBackground = Color(0xFF606060),
        WorkspaceCheckerLight = Color(0xFFA8A8A8),
        WorkspaceCheckerDark = Color(0xFF808080),
        WorkspaceGrid = Color(0x66FFFFFF),
        WorkspaceGridStrong = Color(0xCCFFFFFF),
        WorkspaceGuide = Color(0xFFFFFF00),
        Scrim = Color(0x99000000),

        Border = Color(0xFF808080),
        BorderStrong = Color(0xFF000000),
        BevelLight = Color(0xFFFFFFFF),
        BevelSoftLight = Color(0xFFDFDFDF),
        BevelShadow = Color(0xFF808080),
        BevelDark = Color(0xFF000000),
        Hover = Color(0x14000000),
        Pressed = Color(0xFFA0A0A0),
        PressedStrong = Color(0xFF000060),
        PressedBorder = Color(0xFF000000),

        TitleBar = Color(0xFF000080),
        TitleBarInactive = Color(0xFF808080),
        TitleBarText = Color(0xFFFFFFFF),
        TitleBarTextInactive = Color(0xFFD8D8D8),
        Text = Color(0xFF000000),
        TextMuted = Color(0xFF404040),
        TextFaint = Color(0xFF808080),
        TextBright = Color(0xFF000000),
        OnSelection = Color(0xFFFFFFFF),

        Accent = Color(0xFF000080),
        AccentText = Color(0xFFFFFFFF),
        AccentSoft = Color(0x33000080),
        Selection = Color(0xFF000080),
        SelectionBorder = Color(0xFF000000),

        Success = Color(0xFF008000),
        Warning = Color(0xFF808000),
        Error = Color(0xFFC00000),
        Info = Color(0xFF000080),
        StatusBuilding = Color(0xFF000080),
        StatusRunning = Color(0xFF008000),
        StatusCrashed = Color(0xFFC00000),
        CodeKeyword = Color(0xFF000080),
        CodeString = Color(0xFF800000),
        CodeNumber = Color(0xFF006060),
        CodeType = Color(0xFF604000),
        CodeComment = Color(0xFF008000),
        SearchHighlight = Color(0xFFFFFF00),
        SearchHighlightActive = Color(0xFFFF9900),

        FlagColors = listOf(
            Color(0xFF800000),
            Color(0xFF000080),
            Color(0xFF008000),
            Color(0xFFC00000),
            Color(0xFF800080),
            Color(0xFF808000),
            Color(0xFF006080),
            Color(0xFF604000),
        ),
    ),
    type = K98Typography,
)

/**
 * Sharp is a dark recolor of the K98 chrome and metrics. Palette values come
 * from the IDE's original flat dark theme, while bevels, hover, pressed,
 * selection, and pixel typography follow the K98 control language.
 */
internal val SharpTheme = StudioThemeSpec(
    id = "sharp",
    name = "Sharp",
    isDark = true,
    colors = StudioColors(
        Desktop = Color(0xFF0B0C0F),
        Window = Color(0xFF101216),
        Panel = Color(0xFF17191E),
        PanelRaised = Color(0xFF1F2329),
        EditorBackground = Color(0xFF14161A),
        InputBackground = Color(0xFF0E1013),
        WorkspaceBackground = Color(0xFF23262B),
        WorkspaceCheckerLight = Color(0xFF30343B),
        WorkspaceCheckerDark = Color(0xFF272A30),
        WorkspaceGrid = Color(0x44FFFFFF),
        WorkspaceGridStrong = Color(0x99FFFFFF),
        WorkspaceGuide = Color(0xFFFFD75E),
        Scrim = Color(0xAA000000),

        Border = Color(0xFF292D34),
        BorderStrong = Color(0xFF3A4049),
        BevelLight = Color(0xFF4A525E),
        BevelSoftLight = Color(0xFF2C323B),
        BevelShadow = Color(0xFF0B0C0F),
        BevelDark = Color(0xFF050608),
        Hover = Color(0x0DFFFFFF),
        Pressed = Color(0xFF303845),
        PressedStrong = Color(0xFF394455),
        PressedBorder = Color(0xFF5C687B),

        TitleBar = Color(0xFF1F2A3A),
        TitleBarInactive = Color(0xFF1A1D22),
        TitleBarText = Color(0xFFF0F2F5),
        TitleBarTextInactive = Color(0xFF7B828C),
        Text = Color(0xFFC4CAD2),
        TextMuted = Color(0xFF7B828C),
        TextFaint = Color(0xFF545A63),
        TextBright = Color(0xFFF0F2F5),
        OnSelection = Color(0xFFF0F2F5),

        Accent = Color(0xFFF2C14E),
        AccentText = Color(0xFF17130A),
        AccentSoft = Color(0x26F2C14E),
        Selection = Color(0xFF242B34),
        SelectionBorder = Color(0xFF3D4653),

        Success = Color(0xFF6FBF73),
        Warning = Color(0xFFE0B44C),
        Error = Color(0xFFE06C6C),
        Info = Color(0xFF6FAFD4),
        StatusBuilding = Color(0xFF205FAF),
        StatusRunning = Color(0xFF2ECC40),
        StatusCrashed = Color(0xFFFF3B30),
        CodeKeyword = Color(0xFFE0A458),
        CodeString = Color(0xFF8FBF7A),
        CodeNumber = Color(0xFF6FB3D9),
        CodeType = Color(0xFFD6C68A),
        CodeComment = Color(0xFF5D646E),
        SearchHighlight = Color(0x553D3720),
        SearchHighlightActive = Color(0xAA6B5A1C),

        FlagColors = listOf(
            Color(0xFFE06C6C),
            Color(0xFF6FAFD4),
            Color(0xFF8FBF7A),
            Color(0xFFF2C14E),
            Color(0xFFC99AE0),
            Color(0xFFD6C68A),
            Color(0xFF6FD4C8),
            Color(0xFFB58C6A),
        ),
    ),
    type = K98Typography,
)
