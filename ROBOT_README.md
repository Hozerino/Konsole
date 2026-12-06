# FantasyKonsole

FantasyKonsole is an early-stage fantasy console: a small, approachable Kotlin
game framework and creation environment inspired by tools such as PICO-8. Its
goal is to let developers focus on a small game's code, pixel art, and game
feel, rather than assembling a full game-engine project by hand.

The project separates the game API, desktop runtime, and authoring tools:

- **`core`** is the game base: a platform-independent Kotlin API and software
  framebuffer. Games implement `konsole.Game`; the runner injects `Graphics`
  and `Input` through the game constructor, and drawing goes through
  `Graphics`. Sprite-sheet support, the project palette registry, and string
  color aliases also live here. `konsole.Palette` loads `ALIAS=RRGGBBAA` entries
  before a game starts and resolves aliases such as `"BLUE"` for drawing
  methods. `konsole.PaletteFormat` parses, writes, validates, and seeds palette
  files. This module does not depend on LibGDX.
- **`konsole-runner`** is the LibGDX desktop backend. It loads a game, its
  sprite sheet, and its project palette, maps desktop keyboard input to the
  console controls, advances the game loop, and displays the framebuffer in a
  resizable window. The palette is loaded before the game class is created, so
  `graphics.cls("BACKGROUND")` is valid from the first frame. The packaged
  runner instantiates the game class from the project classpath, keeping game
  code separate from the runtime.
- **`compose-ide`** is the current Compose for Desktop editor. It edits the
  starter project's game source and pixel-art assets, provides a visual palette
  editor, and runs that project through Gradle.
- **`ide`** is the earlier LibGDX/VisUI editor, retained as a prototype and
  alternative workflow. It shares the same palette file format. The portable
  Windows release now packages `compose-ide`.

In the development repository, the starter game lives in
`core/src/main/kotlin/game/FakeGame.kt`, with its sprite sheet and palette in
`core/src/main/resources/game/`. The IDE edits those files and asks
`:konsole-runner:run` to compile and launch the game. The runner depends on
`core`; game-facing code does not need to use LibGDX directly. The portable
release separates the user game from the engine: the starter project contains
editable game source and assets, while the game API and desktop runner are
provided as JAR dependencies under `projects/Starter/libs/`.

The palette file is the source of truth. There is no generated Kotlin palette
object and no `Colors.BLUE`-style constant for project colors: game code refers
to colors by alias string, for example `graphics.cls("BACKGROUND")`. Unknown
aliases fail at runtime with an error that lists the available names.

The intended creation loop is to edit game code and pixel assets in the IDE,
press **Compile & Run**, see the game, read build output, and iterate. The
Compose editor is still an early-stage tool rather than a general project
manager or a full-featured Kotlin IDE, and currently expects the starter
project's file layout.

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
RGBA8888 pixels. Its origin is the bottom-left: `(0, 0)` is the lower-left
pixel, and `y` increases upwards. Out-of-bounds pixel reads return transparent
and writes are clipped.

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
graphics.circle(x, y, 5, "RED")
```

Palette files contain one `ALIAS=RRGGBBAA` entry per line:

```text
BACKGROUND=000000FF
BLACK=000000FF
PLAYER=FF8040FF
SHADOW=00000080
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
- `konsole.PaletteFormat` reads legacy bare-hex, `#RRGGBBAA`, and
  `ALIAS=RRGGBBAA` files; blank lines and lines starting with `//` or `;` are
  ignored. It always writes canonical `ALIAS=RRGGBBAA`. Legacy palettes that
  contain no names are migrated on load: known colors receive their default
  alias (for example `000000FF` becomes `BACKGROUND`) and the rest become
  `COLOR_1`, `COLOR_2`, and so on.
- `konsole.Palette.load(...)` and `Palette.loadFromClasspath(...)` populate the
  runtime registry. `Palette.resolve(alias)` returns the RGBA value,
  `"NAME" in Palette` checks membership, and `Palette.aliases` lists loaded
  names. An unknown alias fails with an error listing the available aliases.
- The runner loads the palette **before** creating the game, from
  `/game/palette.txt` on the classpath or from a bundled project's
  `assets/game/palette.txt`.
- The IDE writes the palette file as soon as a project and its spritesheet are
  read, and saves palette edits with **Save**, before **Compile & Run**, and
  before release generation.

Palette locations:

```text
core/src/main/resources/game/palette.txt   # repository/source layout
assets/game/palette.txt                    # bundled JAR project layout
```

The default palette is `konsole.PaletteFormat.DEFAULT`, a named
PICO-8-inspired set. New projects start from it, and the startup screen lets you
add, recolor, rename, and remove entries before the project is created.

## Sprite sheet

Game art is a PNG resource next to the game code:

```text
core/src/main/resources/game/sprites.png
```

The desktop-side `SpriteSheetLoader` decodes that PNG with LibGDX's `Pixmap`,
converts it into platform-independent RGBA pixel data, and disposes the
temporary Pixmap. The `core` `SpriteSheet` owns a copy of those pixels and
draws tiles into the framebuffer; core game code never needs to know about
LibGDX image classes.

The sample sheet is **512×512 pixels**, arranged as 4,096 **8×8** tiles
(64 columns by 64 rows). Tile coordinates count left-to-right, then
top-to-bottom, matching the familiar fantasy-console sheet layout. `spr`
addresses the source sheet in pixels from its top-left, and its width and
height are pixel dimensions. `sprTile` addresses tiles by tile coordinates
and uses tile counts for its optional width and height. Destination
coordinates still use the framebuffer's bottom-left origin. Transparent
source pixels leave the destination unchanged; both calls support horizontal
and vertical flips.

```kotlin
graphics.spr(sourceX = 0, sourceY = 0, x = x, y = y) // 8×8 pixels from origin
graphics.spr(8, 0, x, y, width = 16, height = 8)     // pixel-sized source region
graphics.sprTile(tileX = 1, tileY = 0, x = x, y = y) // one 8×8 tile
graphics.sprTile(0, 0, x, y, width = 2)              // two adjacent tiles
```

`FakeGame` uses sprite 0 as its player. The sheet stores ordinary RGBA PNG
pixels; the runtime does not enforce an indexed palette or a color limit. When
the IDE opens a project, every distinct sheet color is added to the project
palette as an unnamed entry if it is not already present, and the palette file
is written immediately. Name those entries in the spritesheet palette panel to
use them from code; see **Colors and the project palette** for the alias rules,
file format, runtime registry, and save behavior.

## LibGDX IDE prototype

This is the original LibGDX/VisUI editor. It remains available for development
and includes a separate spritesheet workflow; it is not the IDE shipped by the
portable Windows release.

The IDE uses LibGDX and VisUI for its desktop window and controls. It opens the
starter project's `core/src/main/kotlin/game/FakeGame.kt` in a text area and
provides a shared header, tab bar, and build-output panel around three
independent sections. Their UI implementations live under
`ide/src/main/kotlin/ide/sections/`: `code/CodeSection.kt`,
`api/ApiSection.kt`, and `spritesheet/SpriteSheetSection.kt`. `IdeApp` owns
the shared window, section switching, and project/build lifecycle; each section
owns its own UI and section-specific behavior.

- A **Code** tab with a persistent editor scrollbar.
- The Code tab's **External editor** checkbox hides the embedded editor and
  displays the project folder path to import into an external editor.
- An **API** tab with searchable, categorized references for the game lifecycle,
  graphics, input, colors, the palette registry, and sprites. Select an entry to
  read its signature, explanation, and example; insert an example into the code
  editor with one click.
- A **Spritesheet** tab showing the project's PNG as one enlarged sheet, with
  8×8 tile boundaries overlaid. It has an editable project colour palette on
  the right, stored in the same `ALIAS=RRGGBBAA` format as the Compose editor,
  plus pencil, bucket-fill, line, and circle tools. The pixel under
  the pointer is outlined in white, and its pixel and 8×8 tile coordinates
  are shown. The mouse wheel zooms, and holding **Space** while dragging pans
  the sheet. The **Select** tool supports rectangular selection,
  **Ctrl+X/C/V** cut, copy, and paste, and **Delete** to clear a selection;
  **Ctrl+Z/Y** undo and redo up to 10 editing steps.
- A shared **Build output** panel below the editor tabs.
- **Save** to write the editor contents, spritesheet changes, and any palette
  changes back to their project files. Until saved, spritesheet pixels and
  palette edits remain in the IDE's in-memory editor state.
- **Compile & Run** to save source changes and launch the project's
  `:konsole-runner:run` Gradle task using the spritesheet currently shown in the editor.
  Before launching, the IDE exports the current in-memory spritesheet to a
  temporary PNG and passes it to the runtime. This lets the game use unsaved
  artwork without overwriting `sprites.png`. Palette aliases/colors are saved
  first so the compiled game sees the current names. Source code is saved to its
  project file before compiling. The
  temporary image is removed when the run ends, and **Save** persists the
  spritesheet and palette. The game opens in its own window, while
  Gradle/compiler output appears in the IDE.
- **Generate Release** to confirm and build a runnable game JAR from the current
  source and editor spritesheet. As with **Compile & Run**, source and palette
  aliases are saved and the current spritesheet is staged as a temporary build
  input; the spritesheet pixels themselves are not saved to the project. The
  resulting JAR is copied into the project's `releases/` directory.
- **Stop** to stop the running game process.

At startup, the IDE also begins `:konsole-runner:compileKotlin` in the background so
Gradle can configure the project and compile while the developer is editing.
If **Compile & Run** is pressed before this warm-up completes, the request is
queued and the game starts after warm-up finishes. The Gradle daemon remains
enabled so later builds can reuse it.

For development, run from the repository root:

```powershell
.\gradlew.bat :ide:run
```

On macOS or Linux:

```sh
./gradlew :ide:run
```

The prototype accepts an optional `konsole.projectDir` JVM property for
selecting a project root. For example, the packaged launcher uses this to open
its bundled `projects/Starter` project. The editor currently expects the
starter project's `FakeGame.kt` path and Gradle task structure.

## Compose Desktop IDE

The Compose Desktop IDE is the current editor and is developed alongside the
original LibGDX prototype. It has responsive Code, Spritesheet, and API screens,
editable source, project saving, and the Gradle Compile & Run loop. Run it from
the repository root with:

```powershell
.\gradlew.bat :compose-ide:run
```

New projects are copied from a staged starter template. `release/template`
contains only the Gradle build files; `:compose-ide:stageBundledProject` adds
the Gradle wrapper, starter source, and engine JARs to
`compose-ide/build/bundled-project`. The `run` task stages that directory and
passes it as `konsole.templateDir`, so project creation works from Gradle. If
you launch `IdeLauncher` directly from IntelliJ or another IDE, the launcher
looks for the same staged template automatically; run
`.\gradlew.bat :compose-ide:stageBundledProject` once first, or set the
`konsole.templateDir` VM option to the staged directory. Pointing
`konsole.templateDir` at `release/template` alone produces an
"incomplete template" error because that folder has no wrapper, game source,
or `libs/`.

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

The Code screen has tabs for open Kotlin files and a restricted project tree
showing game sources, game assets, bundled libraries, and project configuration.
Use the tree's **+** action to create Kotlin files directly in the `game`
package. Folder creation is not supported, keeping new source files in one
package without requiring manual package management. Right-click other Kotlin
files and source subfolders to rename or delete them; the required `FakeGame.kt`
entry point and game source root are protected.
Drag the divider above **Build Output** to resize it and give the code or
spritesheet workspace more room. The API reference groups entries under their
parent types, such as **Game**, **Graphics**, **Input**, **Colors**, and
**Palette**. Its entries are discovered from the engine's runtime `@ApiDoc`
annotations, so signatures, descriptions, and examples are maintained alongside
the API. The **Palette** category documents alias resolution and runtime
lookup; the **Colors** category documents `TRANSPARENT`, `rgb`, and `rgba`.
Use **Open Project** to switch projects. The IDE accepts either the bundled
JAR-based layout or the repository's source layout, and reports missing
required Gradle, game-source, spritesheet, runner, or engine files as an
invalid project. Save source and spritesheet changes before switching. Closing
the editor with unsaved spritesheet or palette changes asks whether to save them
first.

To run the IDE against the same JAR-based project layout used in the portable
release, run `.\gradlew.bat :compose-ide:runWithBundledJars` from the repository
root. This stages the starter project under `compose-ide/build/bundled-project`
and launches the IDE using that directory; the ordinary `:compose-ide:run` task
continues to use the editable source checkout.

The Compose spritesheet tab supports pencil, fill, line, circle, and rectangular
selection tools; palette editing; wheel zoom; space or middle-button panning;
and Ctrl+Z/Y, Ctrl+X/C/V, Delete, and Escape shortcuts. **Save** persists its
PNG and palette, while **Compile & Run** stages the current in-memory sheet
without requiring an asset save. Release generation and the existing richer
LibGDX spritesheet workflow remain available in the original IDE.

## Portable Windows release

`release/build-release.ps1` builds one self-contained Windows x64 executable
containing the Compose Desktop IDE, a Java 21 JDK for building games, Gradle and
its warmed dependency cache, and a starter game project. Build it on Windows
from PowerShell with `JAVA_HOME` set to an extracted 64-bit JDK 21 and the
.NET Framework 4.x compiler available (included with Windows):

```powershell
.\release\build-release.ps1
```

You can override `JAVA_HOME` by passing `-JdkPath "C:\path\to\jdk-21"`.

The script builds and tests the IDE and runner, then verifies that its
project template compiles offline. By default, its only output is
`release\dist\FantasyKonsoleIDE.exe`. The IDE, Java runtime, Gradle cache, and
project template are embedded in that executable; runtime support files are
unpacked under `%LOCALAPPDATA%\FKS`. On startup, choose an existing project or
create one. New projects default to the `Projects` folder beside the EXE, and
the location can be changed in the IDE. Creation lets you set the game
resolution, spritesheet dimensions, and starting RGBA palette. A project
contains `src/main/kotlin/game/FakeGame.kt` and its spritesheet, palette, and
resolution configuration under `assets/game/`; engine and runner
implementations are binary JARs in `libs/`. Existing project files are
preserved when opened. Users do not need to install Java or Gradle or download
dependencies. This release script currently targets Windows x64 only.

Review `release/THIRD-PARTY-NOTICES.txt` and all bundled dependency licenses
before redistributing a release.
