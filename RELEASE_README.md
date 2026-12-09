# Release and Palette Architecture

This document explains how FantasyKonsole loads project palettes and how the
portable IDE release is assembled and used offline.

## Palette loading

### 1. File format

The only accepted palette format is:

```text
ALIAS=RRGGBBAA
```

Rules in `modules/core-api/src/main/kotlin/konsole/PaletteFormat.kt`:

- Blank lines and lines starting with `//` or `;` are ignored.
- The color must be exactly eight hexadecimal digits.
- The alias may be empty for a color discovered on a spritesheet.
- `PaletteFormat.format()` always writes canonical `ALIAS=RRGGBBAA`.

The six-color starter palette is `PaletteFormat.DEFAULT`:

```text
BACKGROUND=5C94FCFF
PLAYER=D82800FF
SKIN=FCA044FF
BROWN=883C00FF
GREEN=00A800FF
WHITE=FCFCFCFF
```

### 2. Runtime registry

`modules/core-api/src/main/kotlin/konsole/Palette.kt` owns the loaded aliases:

- `load(entries)` skips unnamed entries, validates aliases, and rejects
  duplicates.
- `load(text)`, `load(path)`, and `loadFromClasspath(...)` populate the
  registry.
- `resolve(alias)` returns the RGBA value or throws an error listing the
  available aliases.
- `"NAME" in Palette` and `Palette.aliases` expose membership and names.

Drawing methods such as `cls`, `dot`, `rect`, `circle`, and `line` call
`Palette.resolve(color)`.

### 3. Who loads it

**Runner startup** — `modules/konsole-runner/src/main/kotlin/konsole/runner/Main.kt`
does this before reflecting and constructing the game class:

```kotlin
Palette.loadFromClasspath("/game/palette.txt")
```

For a bundled project, `assets/` is the resource root, so that resolves to:

```text
<project>/assets/game/palette.txt
```

The starter source assets are kept under the release template:

```text
releases/template/assets/game/palette.txt
```

**IDE startup and project open** — `ProjectRepository.createProject()` writes
the chosen palette to `assets/game/palette.txt`.
`SpriteSheetEditorModel.loadPalette()` then:

1. Reads the existing palette, or falls back to `PaletteFormat.DEFAULT`.
2. Filters out fully transparent colors.
3. Adds every distinct spritesheet color as an unnamed entry if missing.
4. Writes the palette file immediately.

Names can be assigned later in the spritesheet palette panel. **Save**,
**Compile & Run**, and release generation persist pending spritesheet and
palette edits.

## Projects

Every project is a Gradle project. New projects are copied from the staged
Gradle starter template, and opening an existing project always requires the
Gradle build files and wrapper.

```text
<project>/
  src/main/kotlin/game/FakeGame.kt
  assets/game/palette.txt
  assets/game/sprites.png
  assets/game/konsole.properties
  libs/Konsole-1.0.0.jar
  build.gradle
  settings.gradle
  gradlew, gradlew.bat
  gradle/wrapper/...
```

The default engine and runner ship as `libs/Konsole-1.0.0.jar`. Extra
dependencies are declared in `build.gradle`; Gradle resolves them once and
caches them under the IDE's `runtime/gradle` folder so the portable
installation does not duplicate dependency files per project.

## Building the portable IDE release

The release is a portable folder plus an optional ZIP. There is no
self-extracting executable and no payload extraction.

### Stage 1 — normal Gradle outputs

| Artifact | Location |
|---|---|
| Runnable IDE JAR | `modules/compose-ide/build/ide/FantasyKonsoleIDE.jar` |
| Runner fat JAR | `modules/konsole-runner/build/install/Konsole/lib/Konsole-1.0.0.jar` |
| Starter template | `modules/compose-ide/build/bundled-project/` |

`stageBundledProject` stages the Gradle starter template. The IDE JAR is
produced by Compose's `packageUberJarForCurrentOS` with a `Main-Class` of
`ide.compose.IdeLauncherKt`.

### Stage 2 — release staging

`stageReleaseContents` produces:

```text
releases/build/staging/
  FantasyKonsoleIDE.jar
  FantasyKonsoleIDE.cmd
  README.txt
  templates/
    project/             # complete Gradle starter project
  runtime/
    jdk/                 # full JDK 21, including jmods and jpackage
  licenses/
```

The runtime must stay a full JDK, not a stripped JRE: **Generate Release** uses
its `bin/jpackage` and `jmods` to build self-contained game ZIPs.

### Stage 3 — warm and verify

`warmTemplateGradleHome` runs the staged template with:

- `JAVA_HOME` = staged JDK
- `GRADLE_USER_HOME` = `releases/build/template-gradle-home`
- `gradlew.bat compileKotlin jar`

The first online run downloads and caches everything the starter project needs;
later runs reuse the warm home. The verification chain then:

- `verifyReleaseTemplate` recompiles the staged template offline.
- `verifyIdeLayout` runs the staged IDE JAR with `--check`.
- `cleanVerifiedReleaseTemplate` removes generated `.gradle`, `.kotlin`, and
  `build` state from the staged template.

### Stage 4 — bundle

`stageReleaseBundle` assembles:

```text
releases/build/bundle/
  FantasyKonsoleIDE.jar
  FantasyKonsoleIDE.cmd
  README.txt
  templates/project/
  runtime/jdk/
  runtime/gradle/        # pruned Gradle caches and wrapper distribution
  licenses/
```

Gradle lock files are not shipped; Gradle recreates them.

### Stage 5 — folder and ZIP

`packageRelease` writes the portable folder, and `packageReleaseArchive` zips
it. Default output:

```text
releases/dist/FantasyKonsole/
releases/dist/FantasyKonsole-1.0.0-windows-x64.zip
```

Build it with:

```powershell
.\releases\build-release.ps1
```

The build script requires a 64-bit JDK 21 and Windows. `-Offline` uses the
already-warmed `releases/build/template-gradle-home`;
`-RefreshTemplateHome` rebuilds it.

## Runtime layout and launching

The portable folder is self-contained:

```text
FantasyKonsole/
  FantasyKonsoleIDE.cmd
  FantasyKonsoleIDE.jar
  runtime/
    jdk/
    gradle/
  templates/
    project/
  Projects/
  licenses/
  README.txt
```

`FantasyKonsoleIDE.cmd` sets:

- `JAVA_HOME=<folder>\runtime\jdk`
- `PATH=%JAVA_HOME%\bin;...`
- `GRADLE_USER_HOME=<folder>\runtime\gradle`

then starts `runtime\jdk\bin\javaw.exe -jar FantasyKonsoleIDE.jar` with
`-Dkonsole.installDir`, `-Dkonsole.projectsDir`, `-Dkonsole.templateDir`, and
`-Dkonsole.gradleUserHome`.

The folder containing the launcher is the installation root. Moving or copying
the whole folder moves the runtime, Gradle caches, templates, and projects
together. Nothing is extracted and no runtime state is stored under
`%LOCALAPPDATA%` or `%APPDATA%`.

The folder must be writable. Do not place it in `Program Files`, on read-only
media, or anywhere the current user cannot create files.

## Compile & Run

`IdeController` saves the source, palette, and live spritesheet, then runs in
the project folder:

```text
cmd.exe /c gradlew.bat run --console=plain
```

with:

- `GRADLE_USER_HOME = <folder>\runtime\gradle`
- `JAVA_HOME = <folder>\runtime\jdk`
- `KONSOLE_SPRITESHEET = <temporary spritesheet>`

The template's `run` task turns that into `-Dkonsole.spritesheet=...`, sets the
working directory to `assets/`, and applies the game resolution from
`assets/game/konsole.properties`.

The release launcher does not force `-Dkonsole.offline=true`. The bundled
Gradle home covers the default engine jars without a network, while newly added
dependencies can download when a network is available. Downloads are cached in
the portable `runtime/gradle` folder. Set `-Dkonsole.offline=true` explicitly
to restore forced-offline behavior.

The runner then:

- loads `game/sprites.png` from the working directory or classpath,
- loads `/game/palette.txt` from the project resources,
- constructs `game.FakeGame(Graphics, Input)`,
- runs the fixed-step loop.

## Generate Release

Generate Release saves every open source file plus the live spritesheet and
palette before packaging, then runs the template's `packageGameRelease` task.
Gradle builds `game.jar` with the engine, assets, and resolved dependencies,
and `jpackage` adds a private, trimmed Java runtime. The app image and
`README.txt` are then zipped.

The release is written to:

```text
<project>/release/<project>-<platform>-<arch>.zip
```

For example `TestGame-windows-x64.zip`. Players extract the ZIP and run the
included executable; they do **not** need Java, Gradle, or internet access.
The executable must stay beside the app's `app/` and `runtime/` folders.

`jpackage` comes from the portable IDE's bundled JDK (`runtime/jdk`), which
includes `jmods`. When running from IntelliJ, use a full JDK 21 as `JAVA_HOME`
or let Gradle fall back to the JDK that is running Gradle. This game ZIP is
separate from the portable IDE release folder described above.

## Legacy cleanup performed

The release and palette paths were cleaned of the old prototype and migration
support:

- **Palette legacy:** `LEGACY_DEFAULT`, `restoreLegacyAliases`, legacy palette
  migration, `legacyPaletteSourcePath`, and `removeLegacyGeneratedPalette`.
- **Old palette syntax:** bare hex, `#RRGGBBAA`, `0x...`, and 6-digit colors are
  no longer accepted. Non-comment lines must be `ALIAS=RRGGBBAA`.
- **Dead IDE/runner paths:** `konsole.palette`, `konsole.projectDir`,
  `ProjectRepository.fromSystemProperties()`, and the duplicate
  `runWithBundledJars` task.
- **Old assets:** root `assets/ui/*`, `assets/libgdx.png`,
  `generateAssetList`, and the root `assets` resource/copy paths.
- **Unused runner dependencies:** Ashley, gdx-ai, box2d, freetype, VisUI, KTX,
  Artemis, Graal/construo, plus `nativeimage.gradle`, platform icons, and
  `jarMac`/`jarWin`/`jarLinux`.
- **Release layout:** release inputs and tools live in `releases/`; generated
  staging, bundles, and distribution artifacts live under `releases/build/`
  and `releases/dist/`, which are excluded from Git.
- **Bootstrapper removal:** the self-extracting C# EXE, embedded `payload.zip`,
  and `FantasyKonsoleIDE-data\payload-<sha256>` extraction are gone. The release
  is a portable folder launched by `FantasyKonsoleIDE.cmd`, and Gradle `.lock`
  files are still excluded from the bundle.
- **Docs:** removed the LibGDX prototype section, stale sprite-0/source-checkout
  claims, duplicate README heading, and updated third-party notices.
- **Template:** the staged project now carries the fat
  `libs/Konsole-1.0.0.jar` instead of the old per-dependency jars.

Validation: `.\gradlew.bat build` passes, `:compose-ide:stageBundledProject`
passes, the staged template compiles offline against the warmed Gradle home,
and the staged IDE JAR passes `--check`. `Generate Release` produces and
packages a self-contained Windows game ZIP.
