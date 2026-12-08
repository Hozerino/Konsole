# Release and Palette Architecture

This document explains how FantasyKonsole loads project palettes and how the
portable IDE release is assembled and used offline.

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

## Project types

A new project is created as **LITE** or **FAT**. The choice is stored in a
`konsole.project` marker at the project root; projects created before the split
are treated as FAT when they contain Gradle files.

| | LITE | FAT |
|---|---|---|
| Build files | none | `build.gradle`, `settings.gradle`, Gradle wrapper |
| Compile | bundled Kotlin compiler | `gradlew` |
| Extra libraries | JARs in `libs/` | Gradle dependencies or JARs in `libs/` |
| Default engine | `libs/Konsole-1.0.0.jar` | `libs/Konsole-1.0.0.jar` |
| Generate Release | IDE builds `game.jar` and calls `jpackage` | `packageGameRelease` Gradle task |

Both types share the same game layout:

```text
<project>/
  src/main/kotlin/game/FakeGame.kt
  assets/game/palette.txt
  assets/game/sprites.png
  assets/game/konsole.properties
  libs/Konsole-1.0.0.jar
  konsole.project          # LITE or FAT
```

FAT adds:

```text
build.gradle
settings.gradle
gradlew, gradlew.bat
gradle/wrapper/...
```

## Building the portable IDE release

The release is a portable folder plus an optional ZIP. There is no
self-extracting executable and no payload extraction.

### Stage 1 — normal Gradle outputs

| Artifact | Location |
|---|---|
| Runnable IDE JAR | `compose-ide/build/ide/FantasyKonsoleIDE.jar` |
| Runner fat JAR | `konsole-runner/build/install/Konsole/lib/Konsole-1.0.0.jar` |
| FAT starter template | `compose-ide/build/bundled-project/fat/` |
| LITE starter template | `compose-ide/build/bundled-project/lite/` |
| Kotlin compiler | `compose-ide/build/tools/kotlinc/lib/` |

`stageBundledProject` stages both templates. `stageKotlinCompiler` copies the
embedded Kotlin compiler and its transitive jars. The IDE JAR is produced by
Compose's `packageUberJarForCurrentOS` with a `Main-Class` of
`ide.compose.IdeLauncherKt`.

### Stage 2 — release staging

`stageReleaseContents` produces:

```text
build/release/staging/
  FantasyKonsoleIDE.jar
  FantasyKonsoleIDE.cmd
  README.txt
  templates/
    fat/                 # complete Gradle starter project
    lite/                # source, assets, libs, README
  tools/
    kotlinc/lib/         # bundled Kotlin compiler
  runtime/
    jdk/                 # full JDK 21, including jmods and jpackage
  licenses/
```

The runtime must stay a full JDK, not a stripped JRE: **Generate Release** uses
its `bin/jpackage` and `jmods` to build self-contained game ZIPs.

### Stage 3 — warm and verify

`warmTemplateGradleHome` runs the staged FAT template with:

- `JAVA_HOME` = staged JDK
- `GRADLE_USER_HOME` = `build/release/template-gradle-home`
- `gradlew.bat compileKotlin jar`

The first online run downloads and caches everything the starter project needs;
later runs reuse the warm home. The verification chain then:

- `verifyReleaseTemplate` recompiles the staged FAT template offline.
- `verifyLiteProject` compiles the staged LITE template with the staged JDK and
  Kotlin compiler.
- `verifyIdeLayout` runs the staged IDE JAR with `--check`.
- `cleanVerifiedReleaseTemplate` removes generated `.gradle`, `.kotlin`, and
  `build` state from the staged FAT template.

### Stage 4 — bundle

`stageReleaseBundle` assembles:

```text
build/release/bundle/
  FantasyKonsoleIDE.jar
  FantasyKonsoleIDE.cmd
  README.txt
  templates/fat/
  templates/lite/
  tools/kotlinc/
  runtime/jdk/
  runtime/gradle/        # pruned Gradle caches and wrapper distribution
  licenses/
```

Gradle lock files are not shipped; Gradle recreates them.

### Stage 5 — folder and ZIP

`packageRelease` writes the portable folder, and `packageReleaseArchive` zips
it. Default output:

```text
release/dist/FantasyKonsole/
release/dist/FantasyKonsole-1.0.0-windows-x64.zip
```

Build it with:

```powershell
.\release\build-release.ps1
```

The build script requires a 64-bit JDK 21 and Windows. `-Offline` uses the
already-warmed `build/release/template-gradle-home`;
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
  tools/
    kotlinc/
  templates/
    fat/
    lite/
  Projects/
  licenses/
  README.txt
```

`FantasyKonsoleIDE.cmd` sets:

- `JAVA_HOME=<folder>\runtime\jdk`
- `PATH=%JAVA_HOME%\bin;...`
- `GRADLE_USER_HOME=<folder>\runtime\gradle`

then starts `runtime\jdk\bin\javaw.exe -jar FantasyKonsoleIDE.jar` with
`-Dkonsole.installDir`, `-Dkonsole.projectsDir`, `-Dkonsole.templateDir`,
`-Dkonsole.liteTemplateDir`, `-Dkonsole.kotlincDir`, and
`-Dkonsole.gradleUserHome`.

The folder containing the launcher is the installation root. Moving or copying
the whole folder moves the runtime, Gradle caches, templates, and projects
together. Nothing is extracted and no runtime state is stored under
`%LOCALAPPDATA%` or `%APPDATA%`.

The folder must be writable. Do not place it in `Program Files`, on read-only
media, or anywhere the current user cannot create files.

## Compile & Run

**LITE** projects do not use Gradle. `IdeController` saves the source, palette,
and live spritesheet, then runs:

```text
<runtime java> -cp tools/kotlinc/lib/*
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler
  -classpath "libs\*"
  -d build/classes
  -jvm-target 11
  src/main/kotlin/game/*.kt
```

After a successful compile it launches:

```text
<runtime java> --add-exports=java.base/jdk.internal.misc=ALL-UNNAMED
  -Dkonsole.gameClass=game.FakeGame
  -Dkonsole.width=... -Dkonsole.height=...
  [-Dkonsole.spritesheet=<temporary spritesheet>]
  -cp "build/classes;assets;libs\*"
  konsole.runner.Lwjgl3Launcher
```

The runtime Java is `java.home` from the IDE process. In the portable release
that is `runtime/jdk`; a direct `java -jar FantasyKonsoleIDE.jar` uses the
user's Java.

**FAT** projects run in the project folder:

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

The release launcher no longer forces `-Dkonsole.offline=true`. The bundled
Gradle home covers the default engine jars without a network, while newly added
FAT dependencies can download when a network is available. Set
`-Dkonsole.offline=true` explicitly to restore the old forced-offline behavior.

The runner then:

- loads `game/sprites.png` from the working directory or classpath,
- loads `/game/palette.txt` from the project resources,
- constructs `game.FakeGame(Graphics, Input)`,
- runs the fixed-step loop.

## Generate Release

Both project types save every open source file plus the live spritesheet and
palette before packaging.

**LITE** packages without Gradle:

1. Compile the project with the bundled Kotlin compiler.
2. Merge `build/classes`, `assets/`, and every `libs/*.jar` into
   `build/release/input/game.jar`. Engine copies of `game/**` are excluded so
   the project's own classes and assets win.
3. Run `jpackage --type app-image` from `runtime/jdk` (or the user's full JDK)
   with `game.jar` as the main JAR and a private, trimmed Java runtime.
4. Zip the app image plus `README.txt`.

**FAT** runs the template's `packageGameRelease` task, which performs the same
steps through Gradle.

Both paths produce:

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
- **Old release leftovers:** `release/launch-studio.bat`, stale generated
  files under `release/dist`, old release test directories, and stale
  bundle/payload output.
- **Bootstrapper removal:** the self-extracting C# EXE, embedded `payload.zip`,
  and `FantasyKonsoleIDE-data\payload-<sha256>` extraction are gone. The release
  is a portable folder launched by `FantasyKonsoleIDE.cmd`, and Gradle `.lock`
  files are still excluded from the bundle.
- **Docs:** removed the LibGDX prototype section, stale sprite-0/source-checkout
  claims, duplicate README heading, and updated third-party notices.
- **Template:** the staged project now carries the fat
  `libs/Konsole-1.0.0.jar` instead of the old per-dependency jars.

Validation: `.\gradlew.bat build` passes, `:compose-ide:stageBundledProject`
and `:compose-ide:stageKotlinCompiler` pass, the staged FAT template compiles
offline against the warmed Gradle home, the LITE template compiles with the
bundled Kotlin compiler, and the staged IDE JAR passes `--check`. A LITE
`Generate Release` produces and packages a self-contained Windows game ZIP.
