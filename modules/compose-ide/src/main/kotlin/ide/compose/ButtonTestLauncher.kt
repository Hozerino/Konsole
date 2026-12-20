package ide.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import ide.compose.ui.components.StudioButton
import ide.compose.ui.components.StudioButtonVariant
import ide.compose.ui.components.StudioCheckbox
import ide.compose.ui.components.StudioContextMenu
import ide.compose.ui.components.StudioGlyph
import ide.compose.ui.components.StudioGlyphKind
import ide.compose.ui.components.StudioIconButton
import ide.compose.ui.components.StudioMenuItem
import ide.compose.ui.components.StudioMetric
import ide.compose.ui.components.StudioSegmentedControl
import ide.compose.ui.components.StudioTheme
import ide.compose.ui.components.pressColor
import ide.compose.ui.components.rememberStudioPressLevel
import ide.compose.ui.components.studioPressLeftBar
import ide.compose.ui.components.studioPressedInset

/**
 * Throwaway visual gallery for checking press-and-hold feedback on every
 * clickable style used by the IDE. Frontend-only: no controller, files, or
 * project state are touched. Delete this file to remove the launcher.
 */
fun main() = application {
    val windowState = rememberWindowState(size = DpSize(1240.dp, 960.dp))
    Window(
        onCloseRequest = ::exitApplication,
        state = windowState,
        title = "Button Test Launcher — Konsole",
    ) {
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(
                density.density,
                density.fontScale * 1.15f,
            ),
        ) {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = StudioTheme.Window,
                    surface = StudioTheme.Panel,
                    primary = StudioTheme.Accent,
                    onBackground = StudioTheme.Text,
                    onSurface = StudioTheme.Text,
                ),
            ) {
                Surface(Modifier.fillMaxSize(), color = StudioTheme.Window) {
                    ButtonTestScreen()
                }
            }
        }
    }
}

@Composable
private fun ButtonTestScreen() {
    var lastAction by remember { mutableStateOf("Nothing clicked yet") }
    var clickCount by remember { mutableStateOf(0) }
    var selectedSegment by remember { mutableStateOf(0) }
    var checkedOn by remember { mutableStateOf(true) }
    var checkedOff by remember { mutableStateOf(false) }
    var selectedScreenTab by remember { mutableStateOf("Code") }
    var selectedFileTab by remember { mutableStateOf("Game.kt") }
    var selectedTree by remember { mutableStateOf("Game.kt") }
    var selectedAsset by remember { mutableStateOf("spritesheet.kss") }
    var selectedApi by remember { mutableStateOf("drawRect") }
    var selectedPalette by remember { mutableStateOf(0) }
    var selectedEmpty by remember { mutableStateOf(true) }
    var solidFlag by remember { mutableStateOf(true) }
    var hazardFlag by remember { mutableStateOf(false) }

    fun note(action: String) {
        lastAction = action
        clickCount += 1
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth()
                .height(40.dp)
                .background(StudioTheme.Panel)
                .drawBehind {
                    val stroke = 1.dp.toPx()
                    drawLine(
                        StudioTheme.Border,
                        Offset(0f, size.height - stroke / 2f),
                        Offset(size.width, size.height - stroke / 2f),
                        stroke,
                    )
                }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(Modifier.size(7.dp).background(StudioTheme.Accent))
            Text(
                "BUTTON TEST LAUNCHER",
                color = StudioTheme.TextBright,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
            )
            Text(
                "Press and hold any control to inspect its feedback.",
                color = StudioTheme.TextMuted,
                fontSize = 10.sp,
            )
            Spacer(Modifier.weight(1f))
            Text(
                "Last click: $lastAction  ($clickCount)",
                color = StudioTheme.Accent,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Column(
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            DemoSection(
                title = "StudioButton",
                subtitle = "Primary, Secondary, Ghost, Danger — default, compact, with icons, and disabled.",
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StudioButton("Run", onClick = { note("Run") }, variant = StudioButtonVariant.Primary)
                    StudioButton("Save", onClick = { note("Save") }, variant = StudioButtonVariant.Secondary)
                    StudioButton("Cancel", onClick = { note("Cancel") }, variant = StudioButtonVariant.Ghost)
                    StudioButton("Delete", onClick = { note("Delete") }, variant = StudioButtonVariant.Danger)
                    StudioButton("Disabled", onClick = {}, enabled = false)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StudioButton(
                        "Run",
                        onClick = { note("Compact Run") },
                        variant = StudioButtonVariant.Primary,
                        compact = true,
                        leading = { color -> StudioGlyph(StudioGlyphKind.Play, color, Modifier.size(10.dp)) },
                    )
                    StudioButton(
                        "Save",
                        onClick = { note("Compact Save") },
                        compact = true,
                        leading = { color -> StudioGlyph(StudioGlyphKind.Save, color, Modifier.size(11.dp)) },
                    )
                    StudioButton(
                        "Stop",
                        onClick = { note("Compact Stop") },
                        variant = StudioButtonVariant.Danger,
                        compact = true,
                        leading = { color -> StudioGlyph(StudioGlyphKind.Stop, color, Modifier.size(9.dp)) },
                    )
                    StudioButton(
                        "Copy path",
                        onClick = { note("Copy path") },
                        compact = true,
                        leading = { color -> StudioGlyph(StudioGlyphKind.Copy, color, Modifier.size(10.dp)) },
                    )
                    StudioButton("Compact disabled", onClick = {}, enabled = false, compact = true)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    StudioButton(
                        "Create a project",
                        onClick = { note("Create a project") },
                        variant = StudioButtonVariant.Primary,
                        modifier = Modifier.width(190.dp).height(44.dp),
                    )
                    StudioButton(
                        "Open an existing project",
                        onClick = { note("Open an existing project") },
                        variant = StudioButtonVariant.Secondary,
                        modifier = Modifier.width(220.dp).height(44.dp),
                    )
                }
            }

            DemoSection(
                title = "StudioIconButton",
                subtitle = "Default, selected, disabled, and size variants, including the Help popover trigger.",
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LauncherIcon(StudioGlyphKind.Pencil, onClick = { note("Icon: Pencil") })
                    LauncherIcon(StudioGlyphKind.Plus, onClick = { note("Icon: Plus") })
                    LauncherIcon(StudioGlyphKind.Save, onClick = { note("Icon: Save") }, selected = true)
                    LauncherIcon(StudioGlyphKind.Search, onClick = { note("Icon: Search") }, selected = true)
                    LauncherIcon(StudioGlyphKind.Trash, onClick = {}, enabled = false)
                    LauncherIcon(StudioGlyphKind.FlipHorizontal, onClick = { note("Flip X") })
                    LauncherIcon(StudioGlyphKind.FlipVertical, onClick = { note("Flip Y") })
                    LauncherIcon(StudioGlyphKind.Gear, onClick = { note("Gear") })
                    LauncherIcon(StudioGlyphKind.Play, onClick = { note("Play") })
                    LauncherIcon(StudioGlyphKind.Stop, onClick = { note("Stop") })
                    Spacer(Modifier.width(6.dp))
                    StudioIconButton(
                        onClick = { note("Large folder button") },
                        size = 32.dp,
                    ) { color ->
                        StudioGlyph(StudioGlyphKind.Folder, color, Modifier.size(14.dp))
                    }
                    StudioIconButton(
                        onClick = { note("Large trunk button") },
                        size = 32.dp,
                        selected = true,
                    ) { color ->
                        StudioGlyph(StudioGlyphKind.Trash, color, Modifier.size(14.dp))
                    }
                }
            }

            DemoSection(
                title = "Checkboxes and segmented control",
                subtitle = "Toggle rows and inspector tabs.",
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    StudioCheckbox(
                        checked = checkedOn,
                        onCheckedChange = {
                            checkedOn = it
                            note("Checkbox on -> $it")
                        },
                        label = "Show grid",
                    )
                    StudioCheckbox(
                        checked = checkedOff,
                        onCheckedChange = {
                            checkedOff = it
                            note("Checkbox off -> $it")
                        },
                        label = "Onion skin",
                    )
                    StudioCheckbox(
                        checked = true,
                        onCheckedChange = {},
                        label = "Disabled checked",
                        enabled = false,
                    )
                }
                StudioSegmentedControl(
                    labels = listOf("Tiles", "Flags", "Layers"),
                    selectedIndex = selectedSegment,
                    onSelect = {
                        selectedSegment = it
                        note("Segment -> ${listOf("Tiles", "Flags", "Layers")[it]}")
                    },
                    modifier = Modifier.width(420.dp),
                )
            }

            DemoSection(
                title = "Context menu and title bar",
                subtitle = "Menu triggers, menu items, and the About link.",
            ) {
                LauncherTitleBar { action -> note(action) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LauncherMenuButton("Open context menu") { action -> note(action) }
                    Text(
                        "Menu items also respond while held; releasing chooses the item and closes the menu.",
                        color = StudioTheme.TextMuted,
                        fontSize = 10.sp,
                    )
                }
            }

            DemoSection(
                title = "Recent project cards",
                subtitle = "Emphasized pressed treatment: warm fill, accent border, left bar, and inset shadow.",
            ) {
                LauncherRecentProjectCard(
                    name = "Pong",
                    version = "0.4.2",
                    path = "G:\\Projects\\Pong",
                    onClick = { note("Open recent: Pong") },
                )
                LauncherRecentProjectCard(
                    name = "Dungeon Crawler",
                    version = "1.0.0",
                    path = "G:\\Projects\\DungeonCrawler",
                    onClick = { note("Open recent: Dungeon Crawler") },
                )
            }

            DemoSection(
                title = "Screen tabs and open file tabs",
                subtitle = "Top-level IDE screens and editor document tabs.",
            ) {
                Row(
                    Modifier.fillMaxWidth()
                        .height(StudioMetric.TabStrip)
                        .background(StudioTheme.Window)
                        .drawBehind {
                            val stroke = 1.dp.toPx()
                            drawLine(
                                StudioTheme.Border,
                                Offset(0f, size.height - stroke / 2f),
                                Offset(size.width, size.height - stroke / 2f),
                                stroke,
                            )
                        }
                        .padding(start = 6.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    listOf("Code", "Spritesheet", "Palette", "Map", "API").forEach { label ->
                        LauncherScreenTab(
                            label = label,
                            selected = selectedScreenTab == label,
                            onClick = {
                                selectedScreenTab = label
                                note("Screen tab -> $label")
                            },
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth()
                        .height(StudioMetric.SectionHeader)
                        .background(StudioTheme.Window)
                        .drawBehind {
                            val stroke = 1.dp.toPx()
                            drawLine(
                                StudioTheme.Border,
                                Offset(0f, size.height - stroke / 2f),
                                Offset(size.width, size.height - stroke / 2f),
                                stroke,
                            )
                        }
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    listOf("Game.kt" to true, "Player.kt" to false, "README.txt" to false).forEach { (label, dirty) ->
                        LauncherFileTab(
                            label = label,
                            selected = selectedFileTab == label,
                            dirty = dirty,
                            onClick = {
                                selectedFileTab = label
                                note("File tab -> $label")
                            },
                            onClose = { note("Close $label") },
                        )
                        Box(Modifier.width(1.dp).fillMaxHeight(0.55f).background(StudioTheme.Border))
                    }
                }
            }

            DemoSection(
                title = "Tree, asset, and API rows",
                subtitle = "Project explorer, asset list, API group headers, and API entries.",
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    DemoPanel("Project tree", Modifier.weight(1f)) {
                        LauncherTreeRow("game", depth = 0, directory = true, selected = false, onClick = { note("Tree: game") })
                        LauncherTreeRow("Game.kt", depth = 1, directory = false, selected = selectedTree == "Game.kt", onClick = {
                            selectedTree = "Game.kt"
                            note("Tree: Game.kt")
                        })
                        LauncherTreeRow("Player.kt", depth = 1, directory = false, selected = selectedTree == "Player.kt", onClick = {
                            selectedTree = "Player.kt"
                            note("Tree: Player.kt")
                        })
                        LauncherTreeRow("README.txt", depth = 1, directory = false, selected = selectedTree == "README.txt", onClick = {
                            selectedTree = "README.txt"
                            note("Tree: README.txt")
                        })
                    }
                    DemoPanel("Assets", Modifier.weight(1f)) {
                        LauncherAssetRow(
                            name = "spritesheet.kss",
                            color = StudioTheme.Accent,
                            selected = selectedAsset == "spritesheet.kss",
                            onClick = {
                                selectedAsset = "spritesheet.kss"
                                note("Asset: spritesheet")
                            },
                        )
                        LauncherAssetRow(
                            name = "tilemap.ktm",
                            color = StudioTheme.Info,
                            selected = selectedAsset == "tilemap.ktm",
                            onClick = {
                                selectedAsset = "tilemap.ktm"
                                note("Asset: tilemap")
                            },
                        )
                        LauncherAssetRow(
                            name = "tileflags",
                            color = StudioTheme.Success,
                            selected = selectedAsset == "tileflags",
                            onClick = {
                                selectedAsset = "tileflags"
                                note("Asset: tileflags")
                            },
                        )
                    }
                    DemoPanel("API browser", Modifier.weight(1.2f)) {
                        LauncherApiHeader("Graphics", 2, expanded = true, onClick = { note("API header: Graphics") })
                        LauncherApiRow(
                            name = "drawRect",
                            signature = "drawRect(x, y, w, h, color)",
                            selected = selectedApi == "drawRect",
                            onClick = {
                                selectedApi = "drawRect"
                                note("API: drawRect")
                            },
                        )
                        LauncherApiRow(
                            name = "cls",
                            signature = "cls(color)",
                            selected = selectedApi == "cls",
                            onClick = {
                                selectedApi = "cls"
                                note("API: cls")
                            },
                        )
                    }
                }
            }

            DemoSection(
                title = "Find bar actions",
                subtitle = "Icon buttons and text actions from the editor find bar.",
            ) {
                Row(
                    Modifier.fillMaxWidth()
                        .background(StudioTheme.Panel)
                        .border(1.dp, StudioTheme.Border)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    LauncherFindIcon("R", active = false, onClick = { note("Find: replace toggle") })
                    Box(
                        Modifier.weight(1f)
                            .height(26.dp)
                            .background(StudioTheme.InputBackground)
                            .border(1.dp, StudioTheme.Border)
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            "draw",
                            color = StudioTheme.Text,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                        )
                    }
                    Text("2/7", color = StudioTheme.TextMuted, fontSize = 10.sp)
                    LauncherFindIcon("^", onClick = { note("Find: previous") })
                    LauncherFindIcon("v", onClick = { note("Find: next") })
                    LauncherFindIcon("Cc", active = true, onClick = { note("Find: match case") }, labelLong = true)
                    LauncherFindIcon("X", onClick = { note("Find: close") })
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    LauncherFindTextAction("Replace", accent = false, onClick = { note("Find: Replace") })
                    LauncherFindTextAction("Replace All", accent = true, onClick = { note("Find: Replace All") })
                    LauncherFindTextAction("Disabled action", accent = false, enabled = false, onClick = {})
                }
            }

            DemoSection(
                title = "Palette tiles, flag rows, and empty tile card",
                subtitle = "Remaining clickable cards and list rows.",
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val tiles = listOf(
                            "ACCENT" to StudioTheme.Accent,
                            "SKY" to StudioTheme.Info,
                            "DANGER" to StudioTheme.Error,
                            "MOSS" to StudioTheme.Success,
                        )
                        tiles.forEachIndexed { index, (alias, color) ->
                            LauncherPaletteTile(
                                alias = alias,
                                color = color,
                                selected = selectedPalette == index,
                                compact = false,
                                onClick = {
                                    selectedPalette = index
                                    note("Palette tile -> $alias")
                                },
                            )
                        }
                    }
                    Column(
                        Modifier.width(280.dp)
                            .background(StudioTheme.Panel)
                            .border(1.dp, StudioTheme.Border),
                    ) {
                        LauncherFlagRow(
                            name = "solid",
                            checked = solidFlag,
                            color = StudioTheme.Success,
                            usage = 12,
                            editing = false,
                            onToggle = {
                                solidFlag = it
                                note("Flag solid -> $it")
                            },
                            onEdit = { note("Edit flag solid") },
                        )
                        Box(Modifier.fillMaxWidth().height(1.dp).background(StudioTheme.Border))
                        LauncherFlagRow(
                            name = "hazard",
                            checked = hazardFlag,
                            color = StudioTheme.Warning,
                            usage = 3,
                            editing = true,
                            onToggle = {
                                hazardFlag = it
                                note("Flag hazard -> $it")
                            },
                            onEdit = { note("Edit flag hazard") },
                        )
                        Box(Modifier.fillMaxWidth().height(1.dp).background(StudioTheme.Border))
                        LauncherFlagRow(
                            name = "locked",
                            checked = true,
                            color = StudioTheme.Error,
                            usage = 0,
                            editing = false,
                            enabled = false,
                            onToggle = {},
                            onEdit = {},
                        )
                    }
                    LauncherEmptyTileCard(
                        selected = selectedEmpty,
                        onClick = {
                            selectedEmpty = !selectedEmpty
                            note("Empty tile card -> $selectedEmpty")
                        },
                    )
                }
            }

            Text(
                "Frontend-only dummy screen. Delete ButtonTestLauncher.kt when finished.",
                Modifier.padding(top = 2.dp, bottom = 10.dp),
                color = StudioTheme.TextFaint,
                fontSize = 9.sp,
            )
        }
    }
}

@Composable
private fun DemoSection(
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        Modifier.fillMaxWidth()
            .background(StudioTheme.Panel)
            .border(1.dp, StudioTheme.Border)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                title.uppercase(),
                color = StudioTheme.TextBright,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
            )
            Text(
                subtitle,
                color = StudioTheme.TextMuted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(StudioTheme.Border))
        content()
    }
}

@Composable
private fun DemoPanel(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier.background(StudioTheme.EditorBackground)
            .border(1.dp, StudioTheme.Border),
    ) {
        Text(
            title.uppercase(),
            Modifier.fillMaxWidth()
                .background(StudioTheme.Panel)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            color = StudioTheme.TextMuted,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.7.sp,
        )
        content()
    }
}

@Composable
private fun LauncherIcon(
    kind: StudioGlyphKind,
    onClick: () -> Unit,
    enabled: Boolean = true,
    selected: Boolean = false,
) {
    StudioIconButton(
        onClick = onClick,
        enabled = enabled,
        selected = selected,
    ) { color ->
        StudioGlyph(kind, color, Modifier.size(12.dp))
    }
}

@Composable
private fun LauncherTitleBar(note: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .height(StudioMetric.TitleBar)
            .background(StudioTheme.Window)
            .border(1.dp, StudioTheme.Border)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).background(StudioTheme.Accent))
        Spacer(Modifier.width(8.dp))
        Text(
            "KONSOLE",
            color = StudioTheme.TextBright,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.6.sp,
        )
        Box(
            Modifier.padding(horizontal = 10.dp)
                .width(1.dp)
                .height(13.dp)
                .background(StudioTheme.Border),
        )
        Text(
            "DemoProject",
            color = StudioTheme.Text,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(10.dp))
        LauncherTopMenu(
            label = "File",
            enabled = true,
            items = listOf(
                StudioMenuItem("Start another project", { note("Menu: Start another project") }),
                StudioMenuItem("Open another project", { note("Menu: Open another project") }),
            ),
        )
        LauncherTopMenu(
            label = "Export",
            enabled = true,
            items = listOf(
                StudioMenuItem(
                    "Export .kcart",
                    { note("Menu: Export .kcart") },
                    description = "Exports a .kcart cartridge containing the compiled game, your Kotlin " +
                        "source files, spritesheet, palette, tile map, tile flags, settings, and extra " +
                        "runtime libraries. Players open or drag the .kcart onto the Konsole Runner to " +
                        "play; the Runner itself is not included.",
                ),
                StudioMenuItem("Standalone", { note("Menu: Standalone") }),
            ),
        )
        LauncherTopMenu(
            label = "Disabled",
            enabled = false,
            items = listOf(StudioMenuItem("Unavailable", {})),
        )
        LauncherAboutLink { note("About link") }
        Spacer(Modifier.weight(1f))
        Text(
            "READY",
            color = StudioTheme.TextMuted,
            fontSize = 10.sp,
            letterSpacing = 0.6.sp,
        )
    }
}

@Composable
private fun LauncherTopMenu(
    label: String,
    enabled: Boolean,
    items: List<StudioMenuItem>,
) {
    var expanded by remember(label) { mutableStateOf(false) }
    var anchorHeight by remember(label) { mutableStateOf(0) }
    val interaction = remember(label) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction, enabled)
    val baseBackground = if (hovered && enabled) StudioTheme.Hover else Color.Transparent
    val background = if (enabled) pressColor(baseBackground, StudioTheme.Pressed, press) else baseBackground
    Box {
        Text(
            label,
            Modifier.background(background)
                .border(1.dp, pressColor(Color.Transparent, StudioTheme.PressedBorder, press))
                .studioPressedInset(press)
                .hoverable(interaction)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = enabled,
                    onClick = { expanded = true },
                )
                .padding(horizontal = 8.dp, vertical = 5.dp)
                .onSizeChanged { anchorHeight = it.height },
            color = when {
                !enabled -> StudioTheme.TextFaint
                press > 0f || hovered -> StudioTheme.TextBright
                else -> StudioTheme.TextMuted
            },
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
        )
        StudioContextMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            items = items,
            popupAlignment = Alignment.TopStart,
            popupOffset = IntOffset(0, anchorHeight),
        )
    }
}

@Composable
private fun LauncherAboutLink(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction)
    Text(
        "About",
        Modifier.background(
            pressColor(
                if (hovered) StudioTheme.Hover else Color.Transparent,
                StudioTheme.Pressed,
                press,
            ),
        )
            .border(1.dp, pressColor(Color.Transparent, StudioTheme.PressedBorder, press))
            .studioPressedInset(press)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 8.dp, vertical = 5.dp),
        color = pressColor(
            if (hovered) StudioTheme.Text else StudioTheme.TextMuted,
            StudioTheme.TextBright,
            press,
        ),
        fontSize = 10.sp,
        fontWeight = FontWeight.Medium,
    )
}

@Composable
private fun LauncherMenuButton(label: String, note: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        StudioButton(label, onClick = { expanded = true }, compact = true)
        StudioContextMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            items = listOf(
                StudioMenuItem("Rename", { note("Context: Rename") }),
                StudioMenuItem("Duplicate", { note("Context: Duplicate") }),
                StudioMenuItem("Delete", { note("Context: Delete") }, danger = true),
                StudioMenuItem("Disabled item", {}, enabled = false),
            ),
            popupAlignment = Alignment.TopStart,
            popupOffset = with(LocalDensity.current) { IntOffset(0, 30.dp.roundToPx()) },
        )
    }
}

@Composable
private fun LauncherRecentProjectCard(
    name: String,
    version: String,
    path: String,
    onClick: () -> Unit,
) {
    val interaction = remember(path) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction)
    val baseBackground = if (hovered) StudioTheme.PanelRaised else StudioTheme.Panel
    val pressedBackground = pressColor(StudioTheme.PressedStrong, StudioTheme.Accent, 0.20f)
    val baseBorder = if (hovered) StudioTheme.BorderStrong else StudioTheme.Border
    Column(
        Modifier.fillMaxWidth()
            .background(pressColor(baseBackground, pressedBackground, press))
            .border(1.dp, pressColor(baseBorder, StudioTheme.Accent, press))
            .studioPressLeftBar(press, StudioTheme.Accent, 3.dp)
            .studioPressedInset(press, highlightColor = StudioTheme.Accent)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                name,
                Modifier.weight(1f),
                color = StudioTheme.TextBright,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                version,
                color = pressColor(StudioTheme.TextMuted, StudioTheme.TextBright, press),
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                maxLines = 1,
            )
        }
        Text(
            path,
            color = pressColor(StudioTheme.TextFaint, StudioTheme.Text, press),
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LauncherScreenTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember(label) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction)
    val baseBackground = when {
        selected -> StudioTheme.Panel
        hovered -> StudioTheme.Hover
        else -> Color.Transparent
    }
    val pressedBackground = if (selected) StudioTheme.PressedStrong else StudioTheme.Pressed
    Box(
        Modifier.fillMaxHeight()
            .background(pressColor(baseBackground, pressedBackground, press))
            .border(1.dp, pressColor(Color.Transparent, StudioTheme.PressedBorder, press))
            .studioPressedInset(press)
            .drawBehind {
                val underline = when {
                    selected -> StudioTheme.Accent
                    press > 0.001f -> StudioTheme.Accent.copy(alpha = press * 0.85f)
                    else -> Color.Transparent
                }
                if (underline.alpha > 0f) {
                    val stroke = 2.dp.toPx()
                    drawRect(
                        underline,
                        topLeft = Offset(0f, size.height - stroke),
                        size = Size(size.width, stroke),
                    )
                }
            }
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label.uppercase(),
            color = if (selected || press > 0f) StudioTheme.TextBright else StudioTheme.TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.1.sp,
        )
    }
}

@Composable
private fun LauncherFileTab(
    label: String,
    selected: Boolean,
    dirty: Boolean,
    onClick: () -> Unit,
    onClose: () -> Unit,
) {
    val interaction = remember(label) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction)
    val baseBackground = when {
        selected -> StudioTheme.EditorBackground
        hovered -> StudioTheme.Hover
        else -> Color.Transparent
    }
    val pressedBackground = if (selected) StudioTheme.PressedStrong else StudioTheme.Pressed
    Box(
        Modifier.fillMaxHeight()
            .background(pressColor(baseBackground, pressedBackground, press))
            .border(1.dp, pressColor(Color.Transparent, StudioTheme.PressedBorder, press))
            .studioPressedInset(press)
            .drawBehind {
                val underline = when {
                    selected -> StudioTheme.Accent
                    press > 0.001f -> StudioTheme.Accent.copy(alpha = press * 0.85f)
                    else -> Color.Transparent
                }
                if (underline.alpha > 0f) {
                    val stroke = 2.dp.toPx()
                    drawRect(
                        underline,
                        topLeft = Offset(0f, 0f),
                        size = Size(size.width, stroke),
                    )
                }
            }
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(start = 11.dp, end = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label,
                color = if (selected) {
                    StudioTheme.TextBright
                } else {
                    pressColor(StudioTheme.TextMuted, StudioTheme.TextBright, press)
                },
                fontSize = 10.sp,
                maxLines = 1,
            )
            if (dirty) {
                Spacer(Modifier.width(6.dp))
                Box(Modifier.size(4.dp).background(StudioTheme.Warning))
            }
            Spacer(Modifier.width(5.dp))
            StudioIconButton(
                onClick = onClose,
                size = 17.dp,
            ) { color ->
                StudioGlyph(StudioGlyphKind.Close, color, Modifier.size(9.dp))
            }
        }
    }
}

@Composable
private fun LauncherTreeRow(
    label: String,
    depth: Int,
    directory: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember(label) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction)
    val baseBackground = when {
        selected -> StudioTheme.Selection
        hovered -> StudioTheme.Hover
        else -> Color.Transparent
    }
    val pressedBackground = if (selected) StudioTheme.PressedStrong else StudioTheme.Pressed
    Row(
        Modifier.fillMaxWidth()
            .height(StudioMetric.Row)
            .background(pressColor(baseBackground, pressedBackground, press))
            .border(1.dp, pressColor(Color.Transparent, StudioTheme.PressedBorder, press))
            .studioPressedInset(press)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.width(2.dp)
                .fillMaxHeight()
                .background(
                    when {
                        selected -> StudioTheme.Accent
                        press > 0.001f -> StudioTheme.Accent.copy(alpha = press * 0.9f)
                        else -> Color.Transparent
                    },
                ),
        )
        Row(
            Modifier.weight(1f).padding(start = (depth * 12 + 10).dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (directory) {
                StudioGlyph(StudioGlyphKind.ChevronDown, StudioTheme.TextMuted, Modifier.size(8.dp))
            } else {
                Box(Modifier.size(4.dp).background(StudioTheme.Accent))
            }
            Text(
                label,
                color = when {
                    selected -> StudioTheme.TextBright
                    directory -> pressColor(StudioTheme.Text, StudioTheme.TextBright, press)
                    else -> pressColor(StudioTheme.Text, StudioTheme.TextBright, press)
                },
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LauncherAssetRow(
    name: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember(name) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction)
    val baseBackground = when {
        selected -> StudioTheme.Selection
        hovered -> StudioTheme.Hover
        else -> Color.Transparent
    }
    val pressedBackground = if (selected) StudioTheme.PressedStrong else StudioTheme.Pressed
    Row(
        Modifier.fillMaxWidth()
            .height(StudioMetric.Row)
            .background(pressColor(baseBackground, pressedBackground, press))
            .border(1.dp, pressColor(Color.Transparent, StudioTheme.PressedBorder, press))
            .studioPressLeftBar(press)
            .studioPressedInset(press)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(start = 10.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(3.dp).background(color))
        Spacer(Modifier.width(7.dp))
        Text(
            name,
            color = if (selected) StudioTheme.TextBright else pressColor(StudioTheme.Text, StudioTheme.TextBright, press),
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LauncherApiHeader(
    category: String,
    count: Int,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember(category) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction)
    val baseBackground = if (hovered) StudioTheme.Hover else StudioTheme.Window
    Row(
        Modifier.fillMaxWidth()
            .height(StudioMetric.Row)
            .background(pressColor(baseBackground, StudioTheme.Pressed, press))
            .border(1.dp, pressColor(Color.Transparent, StudioTheme.PressedBorder, press))
            .studioPressedInset(press)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StudioGlyph(
            if (expanded) StudioGlyphKind.ChevronDown else StudioGlyphKind.ChevronRight,
            StudioTheme.TextMuted,
            Modifier.size(7.dp),
        )
        Text(
            category.uppercase(),
            Modifier.weight(1f).padding(start = 7.dp),
            color = pressColor(StudioTheme.Text, StudioTheme.TextBright, press),
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.7.sp,
        )
        Text(count.toString(), color = StudioTheme.TextFaint, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
    }
}

@Composable
private fun LauncherApiRow(
    name: String,
    signature: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember(name) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction)
    val baseBackground = when {
        selected -> StudioTheme.Selection
        hovered -> StudioTheme.Hover
        else -> Color.Transparent
    }
    val pressedBackground = if (selected) StudioTheme.PressedStrong else StudioTheme.Pressed
    Row(
        Modifier.fillMaxWidth()
            .height(30.dp)
            .background(pressColor(baseBackground, pressedBackground, press))
            .border(1.dp, pressColor(Color.Transparent, StudioTheme.PressedBorder, press))
            .studioPressedInset(press)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.width(2.dp)
                .fillMaxHeight()
                .background(
                    when {
                        selected -> StudioTheme.Accent
                        press > 0.001f -> StudioTheme.Accent.copy(alpha = press * 0.9f)
                        else -> Color.Transparent
                    },
                ),
        )
        Column(Modifier.weight(1f).padding(start = 9.dp, end = 8.dp)) {
            Text(
                name,
                color = if (selected || press > 0f) StudioTheme.TextBright else StudioTheme.Text,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                signature,
                color = StudioTheme.TextFaint,
                fontSize = 8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LauncherFindIcon(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    active: Boolean = false,
    labelLong: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction, enabled)
    val baseBackground = when {
        active -> StudioTheme.Selection
        hovered && enabled -> StudioTheme.Hover
        else -> Color.Transparent
    }
    val pressedBackground = if (active) StudioTheme.PressedStrong else StudioTheme.Pressed
    val background = if (enabled) pressColor(baseBackground, pressedBackground, press) else baseBackground
    val pressedBorder = if (active) StudioTheme.Accent else StudioTheme.PressedBorder
    Box(
        Modifier.height(26.dp)
            .width(if (labelLong || label.length > 1) 30.dp else 26.dp)
            .background(background)
            .border(1.dp, pressColor(Color.Transparent, pressedBorder, press))
            .studioPressedInset(press)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = when {
                !enabled -> StudioTheme.TextMuted.copy(alpha = 0.45f)
                active || press > 0f || hovered -> StudioTheme.TextBright
                else -> StudioTheme.Text
            },
            fontFamily = FontFamily.Monospace,
            fontSize = if (label == "Cc") 10.sp else 13.sp,
        )
    }
}

@Composable
private fun LauncherFindTextAction(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    accent: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction, enabled)
    val baseBackground = if (accent) StudioTheme.Accent else StudioTheme.PanelRaised
    val hoverBackground = if (accent) {
        pressColor(StudioTheme.Accent, Color.White, 0.10f)
    } else {
        pressColor(StudioTheme.PanelRaised, Color.White, 0.06f)
    }
    val restingBackground = if (enabled && hovered) hoverBackground else baseBackground
    val pressedBackground = if (accent) {
        pressColor(StudioTheme.Accent, Color.Black, 0.20f)
    } else {
        StudioTheme.PressedStrong
    }
    val background = if (enabled) pressColor(restingBackground, pressedBackground, press) else baseBackground
    val pressedBorder = if (accent) {
        pressColor(StudioTheme.Accent, Color.White, 0.35f)
    } else {
        StudioTheme.PressedBorder
    }
    Box(
        Modifier.height(26.dp)
            .background(background)
            .border(1.dp, pressColor(Color.Transparent, pressedBorder, press))
            .studioPressedInset(press)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = when {
                !enabled -> StudioTheme.TextMuted.copy(alpha = 0.45f)
                accent -> StudioTheme.EditorBackground
                else -> pressColor(StudioTheme.Text, StudioTheme.TextBright, press)
            },
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun LauncherPaletteTile(
    alias: String,
    color: Color,
    selected: Boolean,
    compact: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember(alias) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction)
    val baseBackground = when {
        selected -> StudioTheme.Selection.copy(alpha = 0.30f)
        hovered -> StudioTheme.PanelRaised
        else -> StudioTheme.EditorBackground
    }
    val pressedBackground = if (selected) {
        pressColor(StudioTheme.Selection, StudioTheme.Accent, 0.24f)
    } else {
        pressColor(StudioTheme.PanelRaised, StudioTheme.PressedStrong, 0.85f)
    }
    val pressedBorder = if (selected) {
        pressColor(StudioTheme.Accent, Color.White, 0.35f)
    } else {
        StudioTheme.Accent
    }
    Column(
        Modifier.width(if (compact) 84.dp else 104.dp)
            .background(pressColor(baseBackground, pressedBackground, press))
            .border(
                1.dp,
                pressColor(if (selected) StudioTheme.Accent else StudioTheme.Border, pressedBorder, press),
            )
            .studioPressedInset(press, highlightColor = StudioTheme.Accent)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier.fillMaxWidth()
                .height(if (compact) 24.dp else 28.dp)
                .background(color)
                .border(1.dp, StudioTheme.Border),
        ) {
            if (selected) {
                Box(
                    Modifier.align(Alignment.TopStart)
                        .size(5.dp)
                        .background(StudioTheme.Accent),
                )
            }
        }
        Text(
            alias,
            color = pressColor(StudioTheme.Text, StudioTheme.Accent, press * 0.55f),
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!compact) {
            Text(
                "#" + color.value.toString(16).take(6).uppercase(),
                color = StudioTheme.TextMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun LauncherFlagRow(
    name: String,
    checked: Boolean,
    color: Color,
    usage: Int,
    editing: Boolean,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    enabled: Boolean = true,
) {
    val interaction = remember(name) { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction, enabled)
    val baseBackground = when {
        editing -> StudioTheme.Selection
        hovered -> StudioTheme.Hover
        else -> Color.Transparent
    }
    val pressedBackground = if (editing) StudioTheme.PressedStrong else StudioTheme.Pressed
    val background = if (enabled) pressColor(baseBackground, pressedBackground, press) else baseBackground
    Row(
        Modifier.fillMaxWidth()
            .height(StudioMetric.ControlSmall)
            .background(background)
            .border(1.dp, pressColor(Color.Transparent, StudioTheme.PressedBorder, press))
            .studioPressedInset(press)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                onClick = { onToggle(!checked) },
            )
            .padding(start = 8.dp, end = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(6.dp).background(color))
        Box(
            Modifier.size(13.dp)
                .background(
                    if (checked) {
                        pressColor(StudioTheme.Accent, StudioTheme.PressedStrong, press * 0.4f)
                    } else {
                        Color.Transparent
                    },
                )
                .border(
                    1.dp,
                    when {
                        !enabled -> StudioTheme.Border
                        checked -> pressColor(StudioTheme.Accent, StudioTheme.PressedBorder, press)
                        press > 0f -> StudioTheme.PressedBorder
                        hovered -> StudioTheme.BorderStrong
                        else -> StudioTheme.Border
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                StudioGlyph(StudioGlyphKind.Check, StudioTheme.AccentText, Modifier.size(9.dp))
            }
        }
        Text(
            name,
            Modifier.weight(1f),
            color = when {
                !enabled -> StudioTheme.TextMuted
                press > 0f -> pressColor(StudioTheme.Text, StudioTheme.TextBright, press)
                else -> StudioTheme.Text
            },
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (usage > 0) {
            Text(
                if (usage == 1) "1 tile" else "$usage tiles",
                color = StudioTheme.TextFaint,
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp,
                maxLines = 1,
            )
        }
        StudioIconButton(
            onClick = onEdit,
            selected = editing,
            size = 20.dp,
            enabled = enabled,
        ) { iconColor ->
            StudioGlyph(StudioGlyphKind.Pencil, iconColor, Modifier.size(10.dp))
        }
    }
}

@Composable
private fun LauncherEmptyTileCard(
    selected: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val press = rememberStudioPressLevel(interaction)
    val baseBackground = when {
        selected -> StudioTheme.Selection
        hovered -> StudioTheme.PanelRaised
        else -> StudioTheme.EditorBackground
    }
    val pressedBackground = if (selected) StudioTheme.PressedStrong else StudioTheme.Pressed
    val baseBorder = if (selected) StudioTheme.Accent else StudioTheme.Border
    val pressedBorder = if (selected) {
        pressColor(StudioTheme.Accent, Color.White, 0.35f)
    } else {
        StudioTheme.Accent
    }
    Column(
        Modifier.width(68.dp)
            .background(pressColor(baseBackground, pressedBackground, press))
            .border(1.dp, pressColor(baseBorder, pressedBorder, press))
            .studioPressedInset(press, highlightColor = StudioTheme.Accent)
            .hoverable(interaction)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            )
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier.fillMaxWidth()
                .height(60.dp)
                .background(StudioTheme.Window)
                .border(1.dp, StudioTheme.Border),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "/",
                color = StudioTheme.TextFaint,
                fontSize = 18.sp,
                fontWeight = FontWeight.Light,
            )
        }
        Text(
            "Empty",
            color = if (selected || press > 0f) StudioTheme.TextBright else StudioTheme.Text,
            fontSize = 9.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1,
        )
    }
}
