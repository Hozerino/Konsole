# Release and Palette Architecture

This document explains how FantasyKonsole loads project palettes and how the
portable IDE release is assembled, installed, and used offline.

## Palette loading

### 1. File format

The only accepted palette format is:

```text
ALIAS=RRGGBBAA
```

Rules in `core/src/main/kotlin/konsole/PaletteFormat.kt`:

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

`core/src/main/kotlin/konsole/Palette.kt` owns the loaded aliases:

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

**Runner startup** — `konsole-runner/src/main/kotlin/konsole/runner/Main.kt`
does this before reflecting and constructing the game class:

```kotlin
Palette.loadFromClasspath("/game/palette.txt")
```

For a bundled project, `assets/` is the resource root, so that resolves to:

```text
<project>/assets/game/palette.txt
```

In the development repository it resolves from:

```text
core/src/main/resources/game/palette.txt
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

## Building the portable IDE release

The release is a single Windows x64 bootstrapper EXE with a ZIP payload embedded
as a resource.

### Stage 1 — normal Gradle outputs

| Artifact | Location |
|---|---|
| Core JAR | `core/build/libs/core-1.0.0.jar` |
| Runner fat JAR | `konsole-runner/build/install/Konsole/lib/Konsole-1.0.0.jar` |
| Compose IDE app image | `compose-ide/build/compose/binaries/main/app/compose-ide/` |
| Staged starter template | `compose-ide/build/bundled-project/` |

`stageBundledProject` creates the complete starter project:

```text
compose-ide/build/bundled-project/
  build.gradle, settings.gradle, gradle.properties
  gradlew, gradlew.bat, gradle/wrapper/...
  src/main/kotlin/game/FakeGame.kt
  assets/game/palette.txt, sprites.png, konsole.properties
  libs/Konsole-1.0.0.jar
```

### Stage 2 — release staging

`stageReleaseContents` produces:

```text
build/release/staging/
  compose-ide/        # Compose app image
  project-template/   # copy of bundled-project
  runtime/            # full JDK 21, including jmods and jpackage
  licenses/           # THIRD-PARTY-NOTICES.txt
```

The runtime must stay a full JDK, not a stripped JRE: `Generate Release` uses
its `bin/jpackage` and `jmods` to build self-contained game ZIPs.

### Stage 3 — warm and verify the offline Gradle home

`warmTemplateGradleHome` runs the staged template with:

- `JAVA_HOME` = staged JDK
- `GRADLE_USER_HOME` = `build/release/template-gradle-home`
- `gradlew.bat compileKotlin jar --offline`

It downloads and caches everything the starter project needs on the first
online run. `verifyReleaseTemplate` then recompiles the staged template offline.
`cleanVerifiedReleaseTemplate` removes generated `.gradle`, `.kotlin`, and
`build` state from the staged template.

### Stage 4 — bundle and payload

`stageReleaseBundle` assembles:

```text
build/release/bundle/
  compose-ide/
  project-template/
  runtime/
  gradle-home/       # pruned Gradle caches and wrapper distribution
  licenses/
```

`releasePayload` compresses that into:

```text
build/release/payload.zip
```

### Stage 5 — final EXE

`packageRelease` compiles `release/bootstrapper/Program.cs` with the built-in
.NET Framework C# compiler and embeds `payload.zip` as a resource. Default
output:

```text
release/dist/FantasyKonsoleIDE.exe
```

Build it with:

```powershell
.\release\build-release.ps1
```

The build script requires a 64-bit JDK 21 and Windows. `-Offline` uses the
already-warmed `build/release/template-gradle-home`;
`-RefreshTemplateHome` rebuilds it.

## When an end-user runs the IDE

The EXE is fully portable: it extracts its payload into a data directory beside
itself, named after the payload's SHA-256 hash.

```text
<EXE folder>\
  FantasyKonsoleIDE.exe
  FantasyKonsoleIDE-data\
    payload-<sha256>\
      compose-ide\
      project-template\
      runtime\
      gradle-home\
      licenses\
  Projects\
```

A `.fantasykonsole-payload` marker inside that directory avoids re-extracting an
unchanged payload. Each new payload gets its own directory, so an IDE update
never overwrites files that a previous IDE or Gradle daemon still has open.
Gradle lock files are not shipped in the payload; Gradle recreates them. The
bootstrapper creates `FantasyKonsoleIDE-data` and every missing parent directory,
so it also works on a machine that has never run the IDE before.

The IDE, JDK, Gradle cache, template, and project files all stay in the portable
folder. No runtime state is stored under `%LOCALAPPDATA%` or `%APPDATA%`. The
folder containing the EXE is the installation root: moving or copying the whole
folder moves the runtime, Gradle caches, and projects together. Moving only the
EXE makes it extract a fresh data directory beside its new location.

The EXE folder must be writable. Do not place the portable folder in
`Program Files`, on read-only media, or in another location where the current
user cannot create files.

Old `payload-*` directories stay inside `FantasyKonsoleIDE-data` so a running
IDE is never broken by an update. After closing every IDE window and Gradle
daemon, older `FantasyKonsoleIDE-data\payload-*` directories can be deleted to
reclaim space.

The bootstrapper then launches `compose-ide\compose-ide.exe` with:

- `JAVA_HOME=<EXE folder>\FantasyKonsoleIDE-data\payload-<sha256>\runtime`
- `GRADLE_USER_HOME=<EXE folder>\FantasyKonsoleIDE-data\payload-<sha256>\gradle-home`
- `-Dkonsole.projectsDir=<EXE folder>\Projects`
- `-Dkonsole.templateDir=<EXE folder>\FantasyKonsoleIDE-data\payload-<sha256>\project-template`
- `-Dkonsole.gradleUserHome=<EXE folder>\FantasyKonsoleIDE-data\payload-<sha256>\gradle-home`
- `-Dkonsole.offline=true`

New projects are copied from `project-template` into:

```text
<EXE folder>\Projects\<ProjectName>\
```

Each project receives its own:

```text
src/main/kotlin/game/FakeGame.kt
assets/game/palette.txt
assets/game/sprites.png
assets/game/konsole.properties
libs/Konsole-1.0.0.jar
gradlew, gradlew.bat, gradle/wrapper/...
```

The end-user does not need Java, Gradle, or internet access.

## Offline game development

**Compile & Run** in `IdeController`:

1. Saves all open Kotlin source files.
2. Saves the current palette.
3. Exports the in-memory spritesheet to a temporary PNG.
4. Runs in the project folder:

```text
cmd.exe /c gradlew.bat run --offline --console=plain
```

with:

- `GRADLE_USER_HOME = <EXE folder>\FantasyKonsoleIDE-data\payload-<sha256>\gradle-home`
- `JAVA_HOME = <EXE folder>\FantasyKonsoleIDE-data\payload-<sha256>\runtime`
  (inherited from the bootstrapper)
- `KONSOLE_SPRITESHEET = <temporary spritesheet>`

The template's `run` task turns that into `-Dkonsole.spritesheet=...`, sets the
working directory to `assets/`, and applies the game resolution from
`assets/game/konsole.properties`.

The runner then:

- loads `game/sprites.png` from the working directory,
- loads `/game/palette.txt` from the project resources,
- constructs `game.FakeGame(Graphics, Input)`,
- runs the fixed-step loop.

**Generate Release** produces a self-contained game build, not just a JAR.
It first saves every open source file plus the live spritesheet and palette,
then runs the project's `packageGameRelease` task offline:

```text
cmd.exe /c gradlew.bat packageGameRelease --offline --console=plain
```

That task:

1. Builds one runnable `game.jar` containing the game classes, project assets,
   the `Konsole-1.0.0.jar` engine, dependencies, and LWJGL natives.
2. Runs `jpackage` to wrap `game.jar` in a native app image with a private,
   trimmed Java runtime.
3. Zips the app image together with a short `README.txt`.

The result is:

```text
<project>/release/<project>-<platform>-<arch>.zip
```

For example `TestGame-windows-x64.zip`. Players extract the ZIP and run the
included executable; they do **not** need Java, Gradle, or internet access.
The executable must stay beside the app's `app/` and `runtime/` folders.

`jpackage` comes from the portable IDE's bundled JDK (`runtime`), which includes
`jmods`. When running from IntelliJ, use a full JDK 21 as `JAVA_HOME` or let
Gradle fall back to the JDK that is running Gradle. This game ZIP is separate
from the portable IDE release EXE described above.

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
- **Old release leftovers:** `release/launch-studio.bat`, stale generated
  `release/dist` ZIP, old release test directories, and stale bundle/payload
  output.
- **Payload extraction:** portable extraction beside the EXE under
  `FantasyKonsoleIDE-data\payload-<sha256>`, no `%LOCALAPPDATA%`/`%APPDATA%`
  usage, and removal of Gradle `.lock` files from the bundle.
- **Docs:** removed the LibGDX prototype section, stale sprite-0/source-checkout
  claims, duplicate README heading, and updated third-party notices.
- **Template:** the staged project now carries only the fat
  `libs/Konsole-1.0.0.jar` instead of the old per-dependency jars.

Validation: `.\gradlew.bat build` passes, `:compose-ide:stageBundledProject`
passes, and the staged starter project compiles offline against the warmed
Gradle home. `packageGameRelease` also produces and launches a self-contained
Windows game ZIP using only the bundled JDK and offline Gradle cache.
