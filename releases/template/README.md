# Konsole game project

This Gradle project contains your game source at
`src/main/kotlin/game/FakeGame.kt`, and its spritesheet and palette under
`assets/game/`. Import this folder into your external editor to edit the game.

The project uses the Gradle wrapper and includes the Konsole engine and desktop
runner as a fat JAR in `libs/`. To add another dependency, declare it in
`dependencies { ... }` in `build.gradle`; Gradle downloads it the first time and
caches it in the IDE's `runtime/gradle` folder. The bundled IDE already
contains the default engine dependencies, so the starter project can build
without internet access. Additional dependencies can be downloaded whenever a
network is available.

To develop or debug this project by running it directly in IntelliJ IDEA,
create or edit an Application run configuration for
`konsole.runner.Lwjgl3Launcher` and set:

**VM options**

```text
-Dkonsole.gameClass=game.FakeGame
```

**Program arguments**

```text
--game-dir "$PROJECT_DIR$"
```

The project's screen resolution belongs in `assets/game/konsole.properties`
as `screen.width` and `screen.height`. The runner reads both values from the
project configuration. The template defaults both dimensions to `64`.

The game class receives `Graphics` and `Input` through its constructor. Store
them as properties so `initialize`, `update`, and `draw` can all use them, for
example `graphics.cls("BACKGROUND")` or `input.isPressed(Button.A)`.

The palette file uses one `ALIAS=RRGGBBAA` color per line. Pass the alias string
to drawing methods, for example `graphics.cls("BACKGROUND")`. The runner loads
the palette before the game starts, and unknown aliases fail with an error that
lists the available colors. The Konsole game API and desktop runner are
distributed as JAR files in `libs/`; their implementation source is not part of
this project. The included Gradle wrapper and cached dependencies support
building without internet access when launched from the bundled FantasyKonsole
IDE distribution; dependencies not already cached can be resolved online.
In the IDE, use **Compile & Run** to build and launch the game, or **Standalone**
to export a self-contained ZIP under `release/` that already contains
a private Java runtime. Compile & Run launches the runner with the compiled
project folder; use **Export .kcart** to keep a slim cartridge that can be
opened by any compatible Konsole runner. Cartridges include the game classes,
the Kotlin source files, assets, and extra runtime dependencies, but not a
second copy of the runner or API.
From a shell, create a cartridge with:

```text
gradlew.bat packageGameCartridge
```

The `.kcart` is written under `build/distributions/`. To create the standalone
ZIP with its private Java runtime, run:

```text
gradlew.bat packageGameRelease
```

The exported game needs no Java installation; keep its executable beside the
`app/` and `runtime/` folders.

The standalone runner can also launch a compiled game project folder directly.
Build the project and stage its additional runtime dependencies first:

```text
gradlew.bat classes stageRunnerGameDependencies
java -jar libs/konsole_runner.jar --game-dir .
```

The runner reads compiled classes and resources from `build/`, assets from
`assets/`, and extra dependency JARs from `build/runner-libs/`, `libs/`, or
`lib/`. The folder mode requires compiled game classes; it does not compile
source code.
