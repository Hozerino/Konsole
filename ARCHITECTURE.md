# FantasyKonsole project architecture

This document describes how the repository's Gradle projects fit together,
what each owns, and how a game moves from editing to execution and release.
The runner's internal package layout is documented in the
[runner architecture section](ROBOT_README.md#runner-architecture).

## Repository projects

The root Gradle build includes three modules from `modules/`:

```text
FantasyKonsole/
├── modules/
│   ├── core-api/       # Game-facing Kotlin API and CPU-side pixel model
│   ├── konsole-runner/ # Desktop runtime and standalone game launcher
│   └── compose-ide/    # Compose Desktop authoring environment
├── releases/
│   ├── template/       # A complete, independently buildable game project
│   └── launcher/       # Portable-release launcher scripts and notes
├── gradle/             # Root Gradle wrapper
└── build.gradle        # Shared build configuration and portable release tasks
```

The dependency direction is deliberately small:

```text
compose-ide ──────┐
                  ├──> core-api
konsole-runner ───┘

releases/template depends on the distributed runner JAR,
which contains core-api and the desktop runtime dependencies.
```

The `core-api` does not depend on LibGDX or the IDE. The runner implements its
desktop integration around the API. The IDE uses the API's palette types and
metadata but starts games through Gradle and the runner rather than embedding
the game runtime into its editor screens.

## `core-api`: game contract and pixel model

`modules/core-api` is a Kotlin/JVM library targeting Java 11 bytecode. It
defines the API used by game projects:

- `Game` is the game lifecycle contract: `initialize()`, fixed-rate
  `update()`, and per-rendered-frame `draw()`.
- `Graphics` provides drawing primitives and sprite access.
- `Input` and `Button` describe console controls independently of physical
  devices.
- `Framebuffer` stores RGBA pixels in memory; it has no windowing or graphics
  backend dependency.
- `SpriteSheet` owns immutable sprite pixel data and draws regions or tiles
  into a framebuffer.
- `TileMap` stores row-major tile indices with `-1` for empty cells.
  `TileFlags` holds the runtime registry of named flags attached to whole
  spritesheet tiles.
- `Palette` and `PaletteFormat` load, validate, and resolve project color
  aliases. `TileMapFormat` and `TileFlagsFormat` read and write the project map
  and flag registry. `@ApiDoc` annotations carry API documentation for the IDE.

`TileMap` owns a copied `IntArray`; cell `(x, y)` is stored at `y * width + x`.
Cells refer to spritesheet tiles rather than holding rendered pixels. The
`tilemap.txt` text asset serializes those indices row by row and is packaged in
a `.kcart` as `game/tilemap.txt`.

Games implement `Game` and receive `Graphics` and `Input` in their constructor.
The runner creates the framebuffer and platform adapters, then invokes the
game lifecycle. Drawing therefore targets the same small pixel API whether
the game is launched from the IDE, a compiled folder, or a cartridge.

## `konsole-runner`: desktop runtime

`modules/konsole-runner` depends on `core-api` and LibGDX. Its package
architecture, ports, use cases, and source-specific startup paths are
described in [`ROBOT_README.md`](ROBOT_README.md#runner-architecture).

At runtime, a content adapter loads either a `.kcart` or compiled project
folder into a `GameContentPort`. The shared run use case resolves the game
configuration and delegates to the LibGDX host. The host loads the spritesheet,
tile map, and tile flags, then creates a `GameSession` that instantiates the
game's entry point with `Graphics` and `Input`; the desktop adapters map
keyboard state and present the CPU-side framebuffer in a window.

The runner JAR is self-contained and named `konsole_runner.jar`. In a game
project it is placed in `libs/`; it also includes the API classes, so the game
classloader shares the runner's `konsole.Game` types instead of loading a
second API copy.

## `compose-ide`: authoring application

`modules/compose-ide` is a Compose for Desktop application. Its packages
separate responsibilities:

- `ui/` renders the project start screen, code editor, API browser,
  spritesheet editor, map editor with its tile-flags inspector, palette
  controls, and build output.
- `application/IdeController` coordinates project operations and publishes
  `IdeUiState` through `StateFlow`. It saves editor changes, runs Gradle
  processes, collects their output, and updates status/error state.
- `application/SpriteSheetEditorModel` owns the in-memory pixel editing
  operations, selection, tools, palette state, undo/redo history, and
  spritesheet/palette saving.
- `application/TileMapEditorModel` owns the map cells, paint tools, undo/redo,
  resizing, the tile-flag registry attached to spritesheet tiles, dirty
  tracking, and map/flag persistence.
- `domain/` contains screen/state models and API documentation discovery.
  `ApiDocumentation` scans the runtime `core-api` annotations, so the API
  browser, editor completion, and Ctrl-click navigation use the same API
  metadata.
- `infrastructure/ProjectRepository` validates and accesses project files;
  `IdePaths` locates the project template, projects directory, Gradle cache,
  and Java runtime for development and portable installs.

The UI observes controller/model state and forwards user actions; project
file access and external process coordination are kept out of the composable
screens. Build and packaging operations are asynchronous so the UI can report
progress and stream Gradle output.

### Project creation and execution

`ProjectRepository.createProject()` copies the staged starter template, then
creates the requested spritesheet, palette, default tile map, tile-flag file,
project settings, and project name. `ProjectRepository.openProject()` validates
the Gradle wrapper, build files, required game entry point, spritesheet, and
runner JAR before the IDE opens the project.

The IDE stages `releases/template` into
`modules/compose-ide/build/bundled-project` with the Gradle wrapper and
`libs/konsole_runner.jar`. In a portable release, this staged project is
included under `templates/project/`. `IdePaths` resolves these development or
portable locations, with `konsole.*` system properties available for explicit
overrides.

**Compile & Run** persists source, palette, and tile-flag changes, exports the
current in-memory spritesheet and map to temporary files, and runs the project's
Gradle `run` task. The template task compiles the game, stages additional
runtime dependencies, and launches the runner with `--game-dir <project>`.
`KONSOLE_SPRITESHEET` and `KONSOLE_TILEMAP` become the runner's staged asset
properties. The runner loads compiled output from `build/` and assets from
`assets/`; this workflow does not create a `.kcart`.

**Export .kcart** saves the current source and assets and invokes the
template's `packageGameCartridge` task. The cartridge contains compiled game
classes, assets, a manifest, and extra game runtime dependencies, but not a
duplicate runner or core API.

**Standalone** invokes `packageGameRelease`. The template combines the runner
JAR and cartridge, then uses `jpackage` and a full JDK to create an app image
with a private runtime and ZIP it for distribution.

## `releases/template`: independent game project

The template is a standalone Gradle application, not a fourth root-build
module. It contains the editable game under `src/main/kotlin/game/`, runtime
assets under `assets/game/`, Gradle wrapper files when staged, and the runner
fat JAR under `libs/`.

Its `build.gradle` owns game-specific tasks:

- `run` compiles and launches the compiled project through `--game-dir`.
- `packageGameCartridge` writes a `.kcart` containing game output and user
  runtime dependencies.
- `runCartridge` launches that generated cartridge using the runner.
- `packageGameRelease` packages the cartridge and runner into a
  platform-specific app image and ZIP containing a private Java runtime.

The template's `konsole.gameClass` property selects the folder-mode game
entry point; cartridges carry their entry point in
`META-INF/konsole-cartridge.properties`. The project palette, spritesheet, tile
map, tile flags, and resolution settings live under `assets/game/`.

## Root build and portable IDE release

The root `build.gradle` configures shared Gradle settings and provides release
tasks. `stageReleaseContents` builds/tests the modules, stages the IDE JAR,
starter project, launcher, licenses, and a Windows JDK. Later tasks warm the
template's Gradle cache and assemble the portable folder and ZIP. Release
layouts and commands are documented in [`RELEASE_README.md`](RELEASE_README.md).

The two distribution paths intentionally differ:

| Distribution | Contents | Use |
|---|---|---|
| Portable IDE | IDE, JDK, Gradle cache, project template, launchers, licenses | Create and edit games offline |
| Standalone game | One game's cartridge, runner, and private Java runtime | Play that game without installing Java or Gradle |

The portable IDE release is assembled by the root build; an individual
standalone game is assembled by the template project. Both reuse the same
runner and game API.
