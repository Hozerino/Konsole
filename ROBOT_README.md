# FantasyKonsole

FantasyKonsole is an early-stage fantasy console: a small, approachable Kotlin
game framework and creation environment inspired by tools such as PICO-8. Its
goal is to let developers focus on a small game's code, pixel art, and game
feel, rather than assembling a full game-engine project by hand.

The project separates the game API, desktop runtime, and authoring tools:

- **`core-api`** is the game base: a platform-independent Kotlin API and software
  framebuffer. Games implement `konsole.Game`; the runner injects `Graphics`
  and `Input` through the game constructor, and drawing goes through
  `Graphics`. Sprite-sheet support, tile maps, named tile flags, the project
  palette registry, and string color aliases also live here. `konsole.Palette`
  loads `ALIAS=RRGGBBAA` entries before a game starts and resolves aliases such
  as `"BACKGROUND"` for drawing methods. `konsole.PaletteFormat` parses, writes,
  validates, and seeds palette files. `konsole.TileMapFormat` and
  `konsole.TileFlagsFormat` read and write the project map and flag registry.
  This module does not depend on LibGDX.
- **`konsole-runner`** (`modules/konsole-runner`) is the LibGDX desktop backend. It loads a game, its
  sprite sheet, tile map, tile flags, and project palette, maps desktop keyboard
  input to the console controls, advances the game loop, and displays the
  framebuffer in a resizable window. The palette is loaded before the game class
  is created, so `graphics.cls("BACKGROUND")` is valid from the first frame. It
  opens `.kcart` files and compiled project folders, loading game classes and
  dependencies in a child classloader while sharing the runner's core API.
- **`compose-ide`** (`modules/compose-ide`) is the Compose for Desktop editor. It edits the starter
  project's game source, spritesheet, tile flags, and tile map, provides a visual
  palette editor, and creates Gradle projects that build with the bundled Gradle
  runtime.

The starter game lives in
`releases/template/src/main/kotlin/game/KGame.kt`, with its sprite sheet and
palette in `releases/template/assets/game/`. The starter draws its player with
`graphics.dot`, so it renders before any spritesheet art exists. The IDE edits
those files and launches the runner with the compiled project folder.
The runner depends on `core-api`; game-facing code does not need to use LibGDX
directly. The portable release separates the user game from the engine: the
starter project contains editable game source and assets, while the game API
and desktop runner are provided as a fat JAR dependency under `libs/`.

The architecture and responsibilities of `core-api`, `compose-ide`, the
starter Gradle project, and the root release build are described in
[`ARCHITECTURE.md`](ARCHITECTURE.md). This README keeps the runner's
package-level architecture and the game workflows below.

### Runner architecture

The runner remains one Gradle module, organized into Hexagonal Architecture
layers:

```text
konsole.runner/
├── KonsoleRunnerLauncher.kt        # Runnable-JAR entry point / composition root
├── adapters/
│   ├── in/                         # RunnerCommand parsing and CLI dispatch
│   └── out/
│       ├── content/                # KCart and compiled-folder loading
│       ├── desktop/                # Swing cartridge file picker
│       └── libgdx/                 # Desktop host, game loop integration, rendering and input
├── application/
│   ├── ports/                      # Contracts used by use cases and implemented by adapters
│   ├── GameConfigurationFactory.kt # Resolves runtime settings from game properties and JVM overrides
│   ├── GameFactory.kt              # Constructs the user's Game implementation
│   └── GameSession.kt              # Owns the active game and loaded content lifecycle
├── domain/                         # GameConfiguration and FixedStepGameLoop
└── usecases/
    ├── LaunchKCartUseCase.kt
    ├── LaunchGameFolderUseCase.kt
    └── RunGameUseCase.kt           # Shared startup path for either game source
```

`application/ports/` defines `KCartLoaderPort`, `GameFolderLoaderPort`,
`GameSourcePickerPort`, `GameHostPort`, and `GameContentPort`. The content port
provides a source-independent view of the loaded entry point, classloader,
assets, and game properties. Outbound content adapters implement the loader
ports and return this content contract; the Swing picker and LibGDX host
implement their respective ports. The use cases' default constructor
arguments provide the file, Swing, and LibGDX adapter implementations; tests
can replace them with port implementations.

The launch flow is:

1. `Lwjgl3Launcher` creates the source-specific use cases and calls the inbound
   `RunnerCli`. `RunnerCommand` parses the arguments; the CLI dispatches browse
   and `--cartridge` requests to `LaunchKCartUseCase`, and `--game-dir` to
   `LaunchGameFolderUseCase`.
2. The KCart use case asks the Swing picker for a path when no path was given,
   then loads it through `KCartLoaderPort`. The folder use case loads the
   compiled project through `GameFolderLoaderPort`.
3. Both source-specific use cases pass the resulting `GameContentPort` to
   `RunGameUseCase`. It resolves `GameConfiguration` and invokes `GameHostPort`
   with restart arguments for the selected source.
4. `DesktopGameHost` starts the LibGDX application. `KonsoleApplication`
   creates a `GameSession`, which uses `GameFactory` to instantiate the user's
   game; LibGDX adapters handle keyboard input and present the game's
   framebuffer. The session owns the loaded content during play, and the host
   closes it when the application exits.

The domain types do not depend on LibGDX or filesystem loading. Separating the
Swing picker from `adapters/out/libgdx/` keeps normal desktop UI integration
distinct from engine-specific runtime/rendering integration.

Every new project is a Gradle project. It contains `src/`, `assets/`, and
`libs/`, plus `build.gradle`, `settings.gradle`, and the Gradle wrapper. The
default engine dependency stays the fat `libs/konsole_runner.jar`, and extra
dependencies can be declared in Gradle. Downloads are cached in the IDE's
`runtime/gradle` folder so the portable installation does not duplicate
dependencies.

The palette file is the source of truth. There is no generated Kotlin palette
object and no `Colors.BLUE`-style constant for project colors: game code refers
to colors by alias string, for example `graphics.cls("BACKGROUND")`. Unknown
aliases fail at runtime with an error that lists the available names.

The intended creation loop is to edit game code and pixel assets in the IDE,
press **Compile & Run**, see the game, read build output, and iterate. The
Compose editor is still an early-stage tool rather than a general project
manager or a full-featured Kotlin IDE, and expects the standard project folders
(`src/main/kotlin`, `assets/game`, and `libs`). The game entry source itself can
use any filename or package under `src/main/kotlin`; once compiled, the IDE
finds the single concrete `konsole.Game` implementation by reflection.

```mermaid
flowchart TD
    open["Open project"] --> compiled{"Compiled classes<br/>present?"}
    compiled -->|"yes"| reflect["Scan build/classes and<br/>build/tmp/kotlin-classes"]
    reflect --> count{"Concrete konsole.Game<br/>implementations"}
    count -->|"exactly one"| metadata["Read the class's SourceFile<br/>metadata + package"]
    metadata --> entry["Resolve and protect the<br/>actual .kt entry file"]
    count -->|"none or several"| reject["Reject the project"]
    compiled -->|"no"| source{"Game source exists<br/>under src/main/kotlin?"}
    source -->|"yes"| fallback["Accept, open, and compile<br/>(KGame.kt is the convention)"]
    source -->|"no"| reject
    entry --> edit["Edit, Compile & Run,<br/>or Export .kcart"]
    fallback --> edit
```

The same rule applies to the standalone runner in folder mode: it scans the
compiled classes and requires exactly one implementation. Cartridges are the
exception; they carry an explicit entry point instead of scanning.

## How the mini-engine works

A game implements `konsole.Game` with three entry points. The runner injects
`Graphics` and `Input` through the implementing class's constructor, in that
order, so any method can use them:

```kotlin
class MyGame(
    private val graphics: Graphics,
    private val input: Input,
) : Game {
    override fun initialize() {
        graphics.cls("BACKGROUND")
    }

    override fun update() {
        // Change game state in response to input.
    }

    override fun draw() {
        graphics.cls("BACKGROUND")
        graphics.dot(10, 10, "WHITE")
    }
}
```

The desktop runtime currently creates a **64×64** logical screen and advances
`update` at a fixed **60 updates per second**. It calls `draw` each rendered
frame. `Input` exposes console-style buttons; the desktop implementation maps
them to keyboard keys. `Graphics` supplies pixel operations such as clearing
the screen, drawing a pixel, line, circle, rectangle, and sprite. Constructor
injection means `initialize`, `update`, and `draw` take no parameters and can
all reach the same `graphics` and `input` properties.

The game API writes to a CPU-side framebuffer rather than calling LibGDX
directly. The desktop backend uploads changed pixels to a LibGDX texture with
nearest-neighbour filtering and scales that texture to the window, keeping the
low-resolution pixel-art look crisp.

## Framebuffer

`konsole.Framebuffer` is a width-by-height matrix backed by an `IntArray` of
RGBA8888 pixels. Its origin is the top-left: `(0, 0)` is the upper-left pixel,
`x` increases to the right, and `y` increases downwards. Out-of-bounds pixel
reads return transparent and writes are clipped.

Drawing primitives update the framebuffer. A monotonically increasing
`revision` changes when its contents change; the LibGDX renderer compares this
revision to the last uploaded one and skips texture uploads when the frame has
not changed. Before upload, the framebuffer can write pixels to an
`IntBuffer`, optionally reversing row order to match LibGDX's image pipeline.

The framebuffer stores full RGBA8888 values. `konsole.Colors` is deliberately
small: it provides `TRANSPARENT` for the eraser and the `rgb`/`rgba` helpers
for low-level framebuffer work. Project colors are not constants; they are
palette aliases resolved through `konsole.Palette`.

## Colors and the project palette

Games refer to palette colors by **alias string**:

```kotlin
graphics.cls("BACKGROUND")
graphics.dot(10, 10, "WHITE")
graphics.rect(2, 2, 12, 8, "PLAYER")
graphics.circle(x, y, 5, "WHITE")
```

Palette files contain one `ALIAS=RRGGBBAA` entry per line:

```text
BACKGROUND=5C94FCFF
PLAYER=D82800FF
SKIN=FCA044FF
BROWN=883C00FF
GREEN=00A800FF
WHITE=FCFCFCFF
```

Rules and behavior:

- Aliases are identifier-like: letters, numbers, and underscores, starting with
  a letter or underscore, and not a Kotlin keyword. They are unique within a
  project and are the names IntelliSense offers inside color arguments.
- Colors are RGBA8888. Partially transparent colors are allowed; fully
  transparent entries (`alpha = 0`) are treated as the eraser and are rejected
  when creating a project palette.
- Duplicate hex values are allowed, so `BACKGROUND` and `BLACK` can both be
  `000000FF`. The startup palette editor shows every entry, including duplicate
  values, and points out when two entries use the same color. The spritesheet
  editor shows each distinct color once and lets you name that swatch.
- `konsole.PaletteFormat` reads and writes canonical `ALIAS=RRGGBBAA`
  entries; the alias may be empty for a color discovered on a spritesheet.
  Blank lines and lines starting with `//` or `;` are ignored. Color text must
  be exactly eight hexadecimal digits.
- `konsole.Palette.load(...)` and `Palette.loadFromClasspath(...)` populate the
  runtime registry. `Palette.resolve(alias)` returns the RGBA value,
  `"NAME" in Palette` checks membership, and `Palette.aliases` lists loaded
  names. An unknown alias fails with an error listing the available aliases.
- The runner loads `/game/palette.txt` from the game classpath **before**
  creating the game. In a bundled project that file is
  `assets/game/palette.txt`.
- The IDE writes the palette file as soon as a project and its spritesheet are
  read, and saves spritesheet and palette edits with **Save**, before
  **Compile & Run**, and before release generation.

Palette locations:

```text
releases/template/assets/game/palette.txt  # starter template source
assets/game/palette.txt                    # bundled JAR project layout
```

The default palette is `konsole.PaletteFormat.DEFAULT`, a six-color Super Mario
Bros-inspired starter set: sky `BACKGROUND`, Mario-red `PLAYER`, `SKIN`,
`BROWN`, pipe `GREEN`, and cloud `WHITE`. New projects start from it, and the
startup screen lets you add, recolor, rename, and remove entries before the
project is created.

## Sprite sheet

Game art is a PNG resource next to the game code:

```text
releases/template/assets/game/sprites.png
```

The desktop-side `SpriteSheetLoader` decodes that PNG with LibGDX's `Pixmap`,
converts it into platform-independent RGBA pixel data, and disposes the
temporary Pixmap. The `core-api` `SpriteSheet` owns a copy of those pixels and
draws tiles into the framebuffer; core game code never needs to know about
LibGDX image classes.

The sample sheet is **512×512 pixels**, arranged as 4,096 **8×8** tiles
(64 columns by 64 rows). Tile coordinates count left-to-right, then
top-to-bottom, matching the familiar fantasy-console sheet layout. `spr`
draws tiles addressed by tile coordinates and uses tile counts for its optional
width and height. Source and destination coordinates use a top-left origin,
with y increasing downwards. Transparent source pixels leave the destination
unchanged; `spr` supports horizontal and vertical flips.

```kotlin
graphics.spr(x = x, y = y, tileX = 0, tileY = 0) // one 8×8 tile from origin
graphics.spr(x, y, 1, 0)                         // tile 1, row 0
graphics.spr(x, y, 0, 0, widthTiles = 2)         // two adjacent tiles
```

`KGame` draws its player with `graphics.dot`, so it needs no spritesheet
art to be visible. The sheet stores ordinary RGBA PNG pixels; the runtime does
not enforce an indexed palette or a color limit. When the IDE opens a project,
every distinct sheet color is added to the project palette as an unnamed entry
if it is not already present, and the palette file is written immediately. Name
those entries in the spritesheet palette panel to use them from code; see
**Colors and the project palette** for the alias rules, file format, runtime
registry, and save behavior.

## Tile maps and tile flags

Maps and flags are project assets next to the spritesheet:

```text
releases/template/assets/game/tilemap.txt    # map cells, row-major
releases/template/assets/game/tileflags.txt  # flag registry + per-tile flags
```

`tilemap.txt` is a small header followed by cells. Empty cells are `-1`; `0` is
a real tile. The default map covers one full screen in each direction, measured
in 8×8 tiles. For a 64×64 screen that is 8×8 cells. A cell may carry an `x`
and/or `y` suffix to mirror that spritesheet tile horizontally and/or
vertically, so one cell can read `3x`, `3y`, or `3xy`.

```text
version=2
width=8
height=8
tile.width=8
tile.height=8
tiles:
-1,-1,0,1x,2y,3xy,...
```

Version 1 files parse unchanged. When no cell is flipped, the IDE writes
`version=1` and plain values, so maps stay readable by older tools; it writes
`version=2` only when a flip suffix is needed. Empty cells cannot be flipped.

In memory, `TileMap` keeps its dimensions, a copied `IntArray` of tile indices
in row-major order, and a matching byte per cell holding flip bits: cell
`(x, y)` is at `y * width + x`. Each tile value is a spritesheet tile index;
`-1` means empty, while `0` is tile zero. The map stores no pixel data:
`Graphics.map()` resolves each non-empty index against the separately loaded
spritesheet and applies the cell's flip bits, and `mget`/`mset` read and write
the same cells. `mset` accepts optional `flipX`/`flipY` arguments, `mflipX` and
`mflipY` report a cell's orientation, and flips are cleared when a cell becomes
empty. The `tile.width` and `tile.height` headers in `tilemap.txt` mirror the
`tilemap.tile.width` and `tilemap.tile.height` settings.

Map dimensions live in `assets/game/konsole.properties` as `tilemap.width` and
`tilemap.height`, measured in cells. `tilemap.tile.width` and
`tilemap.tile.height` set each cell's pixel spacing; both default to 8 and must
be between 1 and 256. Map dimensions must be between 1 and 4096 cells.
Changing cell spacing changes `graphics.map()` placement and the pixel-to-cell
lookup used by `getFlagPixel`; it does not change the spritesheet's 8×8 source
tiles, so values other than 8 can make drawn tiles overlap or leave gaps. The IDE
keeps the cell data when dimensions change, fills added cells with `-1`, and
drops cells outside the new map bounds when shrinking it. Existing projects
using `map.width` or `map.height` remain readable; saving through the IDE's
settings writes the canonical `tilemap.*` keys.

Flags are user-defined names attached to whole spritesheet tiles. They are not
limited to eight PICO-8 bits and can be created, renamed, and deleted in the Map
screen's **Flags** tab, beside the tile picker. The Spritesheet screen is only
responsible for pixels; the Map screen owns the logical tile setup.
`tileflags.txt` declares the registry in display order and stores sparse tile
assignments:

```text
version=1
flags=SOLID,HAZARD,WATER
0=SOLID
13=SOLID,HAZARD
```

Create a flag with **New flag**; it is enabled on the tile currently selected in
the Map screen's tile picker and can then be reused on other tiles. The pencil
button on a flag row opens its rename field and usage count. Deleting a flag
asks for confirmation because game code is not rewritten. Saving in the Map
screen writes the grid to `tilemap.txt` and flag definitions/assignments
separately to `tileflags.txt`.
**Compile & Run** writes the palette and flag files, stages the live map through
a temporary file, and passes that file to Gradle.

Runtime API:

```kotlin
graphics.map(0, 0) // draw the whole map at screen top-left
graphics.map(0, 0, 4, 1) // start at map cell (4, 1), draw to the map edges
graphics.map(0, 0, 4, 1, 8, 8) // start at (4, 1) and draw an 8x8-cell region
val tile = graphics.mget(4, 6)
graphics.mset(4, 6, 12)
if (graphics.fget(12, "SOLID")) {
    // 12 is the spritesheet tile index for one or more map cells
}
if (graphics.getFlagTile(12, "SOLID")) {
    // same check, named explicitly for tile-based code
}
if (graphics.getFlagPixel(playerX, playerY, "SOLID")) {
    // map pixel -> map cell -> sprite tile -> flag
}
graphics.fset(12, "SOLID", true)
```

`map(x, y)` treats `(x, y)` as the top-left of map row 0, exactly like the
destination of `spr`; later rows extend downward. Use
`graphics.map(0, 0)` to place it at the screen's top-left. The optional source
arguments are `map(x, y, tileX, tileY)`, where `tileX` and `tileY` choose the
first map cell; by default the region continues to the map's right and bottom
edges. Add `widthTiles` and `heightTiles` to draw a smaller region, such as one
screen-sized window that follows a camera. Screen coordinates use `(0, 0)` at
the top-left, with x increasing right and y increasing down.
`graphics.screenWidth` and `graphics.screenHeight` are read-only pixel
dimensions; use them to find the screen bounds.

`mget` and `mset` use map coordinates with `(0, 0)` at the top-left, matching
the editor and `SpriteSheet` tile numbering. `mget` returns `-1` for empty or
outside cells. `fget`, `getFlagTile`, and `fset` take a spritesheet tile index,
not a map cell, because flags belong to the tile that every cell reuses.
`getFlagPixel(x, y, flag)` takes map pixel coordinates instead: `(0, 0)` is the
top-left pixel of map cell `(0, 0)`, and it resolves the cell with the map's
tile size. Empty cells and out-of-map pixels return `false`. An unknown flag
name fails with an error listing the flags defined by the project.

## Compose Desktop IDE

The Compose Desktop IDE has responsive Code, Spritesheet, Map, and API screens,
editable source, project saving, and a Gradle Compile & Run loop. Run it from
the repository root with:

```powershell
.\gradlew.bat :compose-ide:run
```

New projects are copied from the staged starter template.
`:compose-ide:stageBundledProject` stages it under
`modules/compose-ide/build/bundled-project`. `releases/template` holds the
Gradle files, game source, and starter assets; staging adds the wrapper and
`libs/konsole_runner.jar`. The `run` task passes that folder as
`konsole.templateDir`. If you launch `IdeLauncher` directly from IntelliJ or
another IDE, the launcher looks for the same staged template automatically;
run `.\gradlew.bat :compose-ide:stageBundledProject` once first, or set the VM
option to the staged directory. Pointing it at `releases/template` alone
produces an "incomplete template" error because staging adds the wrapper and
`libs/`.

The IDE itself is built as a runnable JAR:

```powershell
.\gradlew.bat :compose-ide:packageUberJarForCurrentOS
java -jar modules/compose-ide/build/ide/fantasy_konsole_ide.jar
```

The JAR resolves its install folder from its own location. A `--check` argument
validates the project template and Java runtime without opening a window. In
the repository, a direct JAR launch finds the staged folder under
`modules/compose-ide/build`; in the portable release it finds `templates/` and
`runtime/` beside the JAR.

The UI uses a shared Darcula-inspired dark palette. The code editor highlights
common Kotlin keywords, strings, comments, numbers, and types. Its compact
completion popup appears while typing an identifier or immediately after a dot,
such as `graphics.`. On a plain line it only suggests names declared earlier in
the file, such as parameters and local variables; it does not suggest API type
names. After a dot it suggests members of the receiver's type using the engine's
runtime `@ApiDoc` annotations and reflection, along with members already used
after a dot in the current file. The receiver type is inferred from explicit
declarations, constructor calls, casts, the enclosing class, API type names, or
the members used after it; the popup shows which hint won. A document icon marks
names from the file and a circular icon marks engine API members, and the
selected item's description and example appear below the list. The selected row
stays visible while moving through the list with the keyboard. The API index is
built on a background thread when the IDE starts, so opening the popup does not
scan the classpath on the UI thread. Use the **Up**/**Down** arrows to choose a
suggestion and **Tab** or **Enter** to accept it; when no suggestions are shown,
**Tab** inserts four spaces.

Inside color string arguments, such as `graphics.cls("` or
`graphics.dot(x, y, "`, the popup offers the project palette aliases instead.
The names come from the loaded palette, so renaming a color in the spritesheet
palette editor immediately updates completion.

With the code editor focused, **Ctrl+F** opens the search header at the top of
the editor. Typing finds matches as you go, with the active match selected and
every match highlighted in the text. **Enter** and **Shift+Enter** move to the
next and previous match; the up/down buttons do the same. The **Cc** toggle
enables case-sensitive matching. Click the left arrow to reveal the replace row:
**Replace** changes the current match, **Replace All** changes every match, and
Enter in the replace field applies the current replacement. The **X** on the
right closes the header, as does Escape.

Both palette screens use the same visual editor. The startup screen starts from
the default palette and lets you add, recolor, rename, and remove entries before
creating a project; a name is required and validated as you type, and the create
action stays disabled while the palette is invalid. The spritesheet palette
panel shows each distinct sheet color once, plus the transparent eraser.
Selecting a swatch opens a detail card for renaming, recoloring, or removing it,
and each swatch reports how many pixels currently use that color. Colors read
from a sheet are added to the palette immediately and can be named in place;
**Save** or **Compile & Run** persists the names for the runtime.

The Map screen edits the single project map. Pencil, fill, selection, line,
circle, and rectangle tools work on logical cells; the toolbar's **Flip X** and **Flip Y**
buttons toggle a mirrored brush and show the flipped result in the selected-tile
card, so the next stamp paints the mirrored tile (or mirrors a multi-tile brush
as a block) instead of changing the map. The mouse wheel zooms, and space or the
middle button pans. While the pencil or fill tool is active, a translucent
preview of the tiles that will be placed follows the pointer. Copy, cut, and
paste use Ctrl+C/X/V; a paste follows the pointer as a translucent preview,
places on click, and can be cancelled with Escape. The side panel chooses one or
more paint tiles from the spritesheet; an **Empty** tile card with a checkerboard
swatch clears cells instead. Map dimensions are configured
on the startup screen. Resizing an existing map keeps the overlapping top-left
cells, fills added cells with `-1`, preserves cell flips, and removes cells
outside smaller bounds. Empty cells are stored as `-1`, while tile `0` is a
normal tile.

The toolbar's **screen frame** button overlays the project's game-screen size on
the map, using the width and height from the project settings. The frame dims
everything outside it so you can judge what players will see. Drag the frame's
edge (or hold Alt and drag inside it) to move it around the map; once the canvas
has focus, the arrow keys nudge it by one cell and Shift+arrow moves it four
cells. Hiding the frame leaves the map unchanged.

The same side panel owns tile flags through **Tiles** and **Flags** tabs. The
**Tiles** tab picks the paint brush and links to the selected tile's flags; the
**Flags** tab shows the tile context, its enabled flags, and the flag registry.
Flagged map cells display colored corner dots. **New flag** names a flag inline
and enables it on the selected tile, the pencil opens rename and usage controls,
and every map cell using that tile shares the flag. Deleting asks for
confirmation, and renaming or deleting never rewrites game code. The side
panel's **?** button lists the canvas shortcuts.

The Code screen has tabs for open source and text files and a restricted project tree
showing game sources, game assets, bundled libraries, and project configuration.
Close a tab with its **X** button or middle-click it; unsaved tabs ask whether to
save, discard, or cancel before closing.
Use the tree's **+** action to create Kotlin files directly in the `game`
package. Folder creation is not supported, keeping new source files in one
package without requiring manual package management. Right-click other Kotlin
files and source subfolders to rename or delete them; the game entry point and
game source root are protected. The entry point is found from the compiled
class that implements `konsole.Game` via reflection (with `KGame.kt` as the
unbuilt-project fallback), so it can live in any source file. `.txt` files
inside the game source tree open in read-only editor tabs; opening one leaves
other documents' tabs intact.
Click `palette.txt`, `tilemap.txt`, or `tileflags.txt` to inspect its contents
in a read-only editor tab without leaving the Code screen. Change palette colors
in the Spritesheet palette panel, flags in the Map screen's **Flags** tab, and
map cells on the Map screen. Click `konsole.properties` to edit the configuration
as text; save it with **Save** or before **Compile & Run**.
Drag the divider above **Build Output** to resize it and give the code or
spritesheet workspace more room. The API reference groups entries under their
parent types, such as **Game**, **Graphics**, **Input**, **Colors**, and
**Palette**. Its entries are discovered from the engine's runtime `@ApiDoc`
annotations, so signatures, descriptions, and examples are maintained alongside
the API. The **Palette** category documents alias resolution and runtime
lookup; the **Colors** category documents `TRANSPARENT`, `rgb`, and `rgba`.
Use **Open in Explorer** to open the current project folder in the operating
system's file manager. Choose a different project from the startup screen. The
IDE accepts the Gradle project layout or the repository's source layout, and
reports missing game source, a compiled project without exactly one concrete
`konsole.Game` implementation, a missing spritesheet, engine library, or Gradle
files as an invalid project. Projects without compiled classes are checked for
game source and compiled by the IDE after opening. Closing the editor with
unsaved spritesheet, flag, or map
changes asks whether to save them first.

The `:compose-ide:run` task stages the Gradle starter project under
`modules/compose-ide/build/bundled-project` and launches the IDE with that directory as
its project template. The IDE therefore creates and runs projects in the same
layout used by the portable release.

The Compose spritesheet tab supports pencil, fill, line, circle, and rectangular
selection tools; palette editing; wheel zoom; space or middle-button
panning; and Ctrl+Z/Y, Ctrl+X/C/V, Delete, and Escape shortcuts. **Save**
persists its PNG, palette, and flags, while **Compile & Run** stages the current
in-memory sheet and map without requiring an asset save. Tile flipping is a map
editor brush feature; the spritesheet itself is edited in place.
Use **Ctrl+mouse wheel** anywhere in the IDE to scale the full interface from
75% to 150%; plain wheel scrolling over the spritesheet continues to zoom its
canvas.

**Compile & Run** runs `gradlew run` in the project folder. Gradle compiles the
game and launches the runner with `--game-dir <project>`, loading compiled
classes and resources from `build/` and assets from `assets/`; this does not
create a temporary `.kcart`. Folder mode scans the compiled classes and uses
the single concrete `konsole.Game` implementation. IDE validation requires
exactly one implementation. When launching folder mode directly, the template's
`konsole.gameClass` property is an optional override for selecting one class
when several implementations exist. The live spritesheet and map are staged through
temporary files passed with `KONSOLE_SPRITESHEET` and `KONSOLE_TILEMAP`, which
the template maps to the runner's `konsole.spritesheet` and `konsole.tilemap`
system properties. Palette and flag files are written into the project first,
because the game also loads them from `assets/game/`. The Gradle home
ships beside the IDE in the portable release, so the default engine jars build
without internet access; newly declared dependencies can download when a network
is available and are cached in the IDE's `runtime/gradle` folder.

**Export .kcart** saves the open source and live assets, then runs
`packageGameCartridge`. It writes a cartridge containing compiled game code,
assets, and resolved user runtime dependencies, but no runner/core API copy:

```text
<project>/build/distributions/<project>.kcart
```

The map is packaged as the `game/tilemap.txt` resource (alongside
`game/sprites.png` and `game/tileflags.txt`). The runner loads and parses this
text when opening the cartridge; runtime edits to the in-memory `TileMap` are
not written back into the `.kcart`.

### Cartridge format, persistence, and loading

The main implementation is in:

- **Cartridge format and reading:** `modules/konsole-runner/src/main/kotlin/konsole/runner/adapters/out/content/GameCartridge.kt`. `open()` validates the manifest and extracts the ZIP; `GameFactory` creates the game class; the content adapter loads the palette, settings, and assets.
- **Cartridge creation:** `releases/template/build.gradle`. The `packageGameCartridge` task builds the `.kcart`.
- **Tests:** `modules/konsole-runner/src/test/kotlin/konsole/runner/GameCartridgeTest.kt`. These cover loading and cleanup, plus unsafe archive paths.

A `.kcart` is a ZIP containing compiled game classes, assets, runtime
dependency JARs under `lib/`, and
`META-INF/konsole-cartridge.properties` with the format version, API version,
and game entry point. The current manifest values are `formatVersion=1`,
`apiVersion=1`, and `entryPoint=game.KGame`. Unlike folder mode, a cartridge
does not scan for implementations: its manifest is authoritative. If you
rename the game class, update the entry point written by the template's
`generateCartridgeManifest` task.

The runner extracts the archive to a temporary directory, uses that directory
and the JARs in `lib/` as the game classpath, and removes the extracted files
when the cartridge is closed.

The standalone runner also supports compiled project folders with
`java -jar konsole_runner.jar --game-dir <project-folder>`. It loads classes
and resources from the project's `build/` outputs, game assets from `assets/`,
and user dependency JARs from `build/runner-libs/`, `libs/`, or `lib/`. Build
the project and stage dependencies with `gradlew classes
stageRunnerGameDependencies` first; this mode runs compiled output and does not
compile source code. The runner scans those classes and requires exactly one
concrete class implementing `konsole.Game`; `-Dkonsole.gameClass=<name>` can
select one when multiple implementations exist. The runner's no-argument file
picker remains cartridge-only.

The cartridge can be opened by a compatible Konsole runner. **Standalone**
saves the same project files and runs the template's `packageGameRelease` task.
It writes:

```text
<project>/release/<project>-<platform>-<arch>.zip
```

The ZIP contains the native game executable, its `app/` and `runtime/` folders,
and a short README. Players do not need Java, Gradle, or internet access. The ZIP
is separate from the portable IDE release below.

## Portable Windows release

`releases/build-release.ps1` builds a portable Windows x64 folder containing the
runnable Compose Desktop IDE JAR, a launcher, a Java 21 JDK for building games,
a warmed Gradle home, and the Gradle starter template. Build it on Windows from
PowerShell with `JAVA_HOME` set to an extracted 64-bit JDK 21:

```powershell
.\releases\build-release.ps1
```

You can override `JAVA_HOME` by passing `-JdkPath "C:\path\to\jdk-21"`.

The script builds and tests the IDE and runner, verifies that the template
compiles offline, and runs the staged IDE JAR with `--check`. It writes:

```text
releases\dist\FantasyKonsole\
  FantasyKonsoleIDE.cmd
  fantasy_konsole_ide.jar
  runtime\jdk\           # full JDK 21, including jpackage and jmods
  runtime\gradle\        # warmed Gradle home and wrapper distribution
  templates\project\     # Gradle starter project
  Projects\
  licenses\
  README.txt
releases\dist\FantasyKonsole-1.0.0-windows-x64.zip
releases\dist\FantasyKonsoleRunner\
  KonsoleRunner.cmd
  Runner\konsole_runner.jar
  runtime\jdk\
  licenses\
  README.txt
releases\dist\FantasyKonsoleRunner-1.0.0-windows-x64.zip
```

The separate runner ZIP can play cartridges without the IDE or Gradle. Run
`KonsoleRunner.cmd` to browse for a cartridge, pass
`path\to\MyGame.kcart`, or drag a `.kcart` onto the launcher.

`FantasyKonsoleIDE.cmd` sets `JAVA_HOME` and `GRADLE_USER_HOME` to the bundled
folders and starts `runtime\jdk\bin\javaw.exe` with `-jar
fantasy_konsole_ide.jar` plus the `konsole.*` path properties. Nothing is
extracted and no runtime state is stored under `%LOCALAPPDATA%` or `%APPDATA%`.
Moving or copying the whole folder moves the runtime, Gradle caches, templates,
and Projects together.

Keep the bundled runtime a full JDK (with `bin/jpackage` and `jmods`);
**Standalone** uses it to add a private Java runtime to exported games.
On startup, choose an existing project or create one. New projects default to
the `Projects` folder beside the launcher, and the location can be changed in
the IDE. Creation sets the game resolution, spritesheet dimensions, starting
RGBA palette, and default map size. A new project starts with
`src/main/kotlin/game/KGame.kt` (the starter filename, not a required one) and
its spritesheet, palette, tile map, tile flags, and resolution configuration
under `assets/game/`;
the engine and runner implementation is a binary fat JAR in `libs/`, and the
Gradle build files and wrapper build the game. Existing project files are
preserved when opened. Users do not need to install Java or Gradle. This
release script currently targets Windows x64 only.

Review `releases/THIRD-PARTY-NOTICES.txt` and all bundled dependency licenses
before redistributing a release.
