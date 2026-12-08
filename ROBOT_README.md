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
  before a game starts and resolves aliases such as `"BACKGROUND"` for drawing
  methods. `konsole.PaletteFormat` parses, writes, validates, and seeds palette
  files. This module does not depend on LibGDX.
- **`konsole-runner`** is the LibGDX desktop backend. It loads a game, its
  sprite sheet, and its project palette, maps desktop keyboard input to the
  console controls, advances the game loop, and displays the framebuffer in a
  resizable window. The palette is loaded before the game class is created, so
  `graphics.cls("BACKGROUND")` is valid from the first frame. The packaged
  runner instantiates the game class from the project classpath, keeping game
  code separate from the runtime.
- **`compose-ide`** is the Compose for Desktop editor. It edits the starter
  project's game source and pixel-art assets, provides a visual palette editor,
  and creates LITE projects that compile directly with a bundled Kotlin
  compiler or FAT projects that build through Gradle.

In the development repository, the starter game lives in
`core/src/main/kotlin/game/FakeGame.kt`, with its sprite sheet and palette in
`core/src/main/resources/game/`. The starter draws its player with
`graphics.dot`, so it renders before any spritesheet art exists. The IDE edits
those files and asks
`:konsole-runner:run` to compile and launch the game. The runner depends on
`core`; game-facing code does not need to use LibGDX directly. The portable
release separates the user game from the engine: the starter project contains
editable game source and assets, while the game API and desktop runner are
provided as a fat JAR dependency under `libs/`.

New projects choose a **build type**:

- **LITE** projects contain only `src/`, `assets/`, and `libs/`. The IDE
  compiles them with the bundled Kotlin compiler and launches them with the
  current runtime Java.
- **FAT** projects add `build.gradle`, `settings.gradle`, and the Gradle
  wrapper. Their default engine dependency stays the fat
  `libs/Konsole-1.0.0.jar`, and extra dependencies can be declared in Gradle.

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
core/src/main/resources/game/palette.txt   # repository/source layout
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

`FakeGame` draws its player with `graphics.dot`, so it needs no spritesheet
art to be visible. The sheet stores ordinary RGBA PNG pixels; the runtime does
not enforce an indexed palette or a color limit. When the IDE opens a project,
every distinct sheet color is added to the project palette as an unnamed entry
if it is not already present, and the palette file is written immediately. Name
those entries in the spritesheet palette panel to use them from code; see
**Colors and the project palette** for the alias rules, file format, runtime
registry, and save behavior.

## Compose Desktop IDE

The Compose Desktop IDE has responsive Code, Spritesheet, and API screens,
editable source, project saving, and LITE/FAT Compile & Run loops. Run it from
the repository root with:

```powershell
.\gradlew.bat :compose-ide:run
```

New projects are copied from one of two staged starter templates.
`:compose-ide:stageBundledProject` stages both under
`compose-ide/build/bundled-project/fat` and
`compose-ide/build/bundled-project/lite`. `release/template` holds the FAT
Gradle files, `release/template-lite` holds the LITE README, and staging adds
the game source, assets, and `libs/Konsole-1.0.0.jar`. The `run` task passes
both folders as `konsole.templateDir` and `konsole.liteTemplateDir`. If you
launch `IdeLauncher` directly from IntelliJ or another IDE, the launcher looks
for the same staged templates automatically; run
`.\gradlew.bat :compose-ide:stageBundledProject` once first, or set those VM
options to the staged directories. Pointing them at `release/template` alone
produces an "incomplete template" error because that folder has no wrapper,
game source, or `libs/`.

The IDE itself is built as a runnable JAR:

```powershell
.\gradlew.bat :compose-ide:packageUberJarForCurrentOS
java -jar compose-ide/build/ide/FantasyKonsoleIDE.jar
```

The JAR resolves its install folder from its own location. A `--check` argument
validates the templates, Kotlin compiler, and Java runtime without opening a
window. In the repository, a direct JAR launch finds the staged folders under
`compose-ide/build`; in the portable release it finds `templates/`, `tools/`,
and `runtime/` beside the JAR.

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
Use **Open Project** to switch projects. The IDE accepts the LITE layout, the
FAT Gradle layout, or the repository's source layout, and reports missing game
source, spritesheet, engine library, or (for FAT projects) Gradle files as an
invalid project. Save source and spritesheet changes before switching. Closing
the editor with unsaved spritesheet or palette changes asks whether to save them
first.

The `:compose-ide:run` task stages the LITE and FAT starter projects under
`compose-ide/build/bundled-project` and launches the IDE with those directories
as its project templates. The IDE therefore creates and runs projects in the
same layout used by the portable release.

The Compose spritesheet tab supports pencil, fill, line, circle, and rectangular
selection tools; palette editing; wheel zoom; space or middle-button panning;
and Ctrl+Z/Y, Ctrl+X/C/V, Delete, and Escape shortcuts. **Save** persists its
PNG and palette, while **Compile & Run** stages the current in-memory sheet
without requiring an asset save.

**Compile & Run** branches on the project type. LITE projects run:

```text
<runtime java> -cp tools/kotlinc/lib/*
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
  -classpath libs/*
  -d build/classes -jvm-target 11 src/main/kotlin/game/*.kt
```

and then launch `konsole.runner.Lwjgl3Launcher` with `build/classes`, `assets`,
and `libs/*` on the classpath. FAT projects run `gradlew run`. The Gradle home
ships beside the IDE in the portable release, so the default engine jars build
offline; newly declared FAT dependencies can download when a network is
available.

**Generate Release** saves the open source plus the live spritesheet and
palette. FAT projects run the template's `packageGameRelease` task. LITE
projects compile with the bundled Kotlin compiler, merge `build/classes`,
`assets`, and `libs/*.jar` into `game.jar`, and call `jpackage` directly. Both
paths write:

```text
<project>/release/<project>-<platform>-<arch>.zip
```

The ZIP contains the native game executable, its `app/` and `runtime/` folders,
and a short README. Players do not need Java, Gradle, or internet access. The ZIP
is separate from the portable IDE release below.

## Portable Windows release

`release/build-release.ps1` builds a portable Windows x64 folder containing the
runnable Compose Desktop IDE JAR, a launcher, a Java 21 JDK for building games,
a warmed Gradle home, the Kotlin compiler, and both starter templates. Build it
on Windows from PowerShell with `JAVA_HOME` set to an extracted 64-bit JDK 21:

```powershell
.\release\build-release.ps1
```

You can override `JAVA_HOME` by passing `-JdkPath "C:\path\to\jdk-21"`.

The script builds and tests the IDE and runner, verifies that the FAT template
compiles offline, compiles the LITE template with the bundled Kotlin compiler,
and runs the staged IDE JAR with `--check`. It writes:

```text
release\dist\FantasyKonsole\
  FantasyKonsoleIDE.cmd
  FantasyKonsoleIDE.jar
  runtime\jdk\           # full JDK 21, including jpackage and jmods
  runtime\gradle\        # warmed Gradle home and wrapper distribution
  tools\kotlinc\         # Kotlin compiler used by LITE projects
  templates\fat\         # Gradle starter project
  templates\lite\        # no-build-tool starter project
  Projects\
  licenses\
  README.txt
release\dist\FantasyKonsole-1.0.0-windows-x64.zip
```

`FantasyKonsoleIDE.cmd` sets `JAVA_HOME` and `GRADLE_USER_HOME` to the bundled
folders and starts `runtime\jdk\bin\javaw.exe` with `-jar
FantasyKonsoleIDE.jar` plus the `konsole.*` path properties. Nothing is
extracted and no runtime state is stored under `%LOCALAPPDATA%` or `%APPDATA%`.
Moving or copying the whole folder moves the runtime, Gradle caches, templates,
and Projects together.

Keep the bundled runtime a full JDK (with `bin/jpackage` and `jmods`);
**Generate Release** uses it to add a private Java runtime to exported games.
On startup, choose an existing project or create one. New projects default to
the `Projects` folder beside the launcher, and the location can be changed in
the IDE. Creation lets you choose LITE or FAT and set the game resolution,
spritesheet dimensions, and starting RGBA palette. A project contains
`src/main/kotlin/game/FakeGame.kt` and its spritesheet, palette, and resolution
configuration under `assets/game/`; the engine and runner implementation is a
binary fat JAR in `libs/`. FAT projects also contain Gradle files and the
wrapper. Existing project files are preserved when opened. Users do not need to
install Java or Gradle. This release script currently targets Windows x64 only.

Review `release/THIRD-PARTY-NOTICES.txt` and all bundled dependency licenses
before redistributing a release.
