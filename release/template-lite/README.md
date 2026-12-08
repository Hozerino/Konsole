# Konsole LITE game project

This project contains your game source at `src/main/kotlin/game/FakeGame.kt`,
and its spritesheet and palette under `assets/game/`. Everything else the game
needs lives in `libs/`.

LITE projects have no Gradle files. The FantasyKonsole IDE compiles the sources
with the bundled Kotlin compiler and launches the game with the live runtime
Java, so **Compile & Run** works without any build tool installed.

The game class receives `Graphics` and `Input` through its constructor. Store
them as properties so `initialize`, `update`, and `draw` can all use them, for
example `graphics.cls("BACKGROUND")` or `input.isPressed(Button.A)`.

The palette file uses one `ALIAS=RRGGBBAA` color per line. Pass the alias string
to drawing methods, for example `graphics.cls("BACKGROUND")`. The runner loads
the palette before the game starts, and unknown aliases fail with an error that
lists the available colors.

Use **Generate Release** to export a self-contained ZIP under `release/` that
already contains a private Java runtime. Players do not need Java installed.

To use an extra library in a LITE project, copy its JAR into `libs/`. If the
library has transitive dependencies, add those JARs too or create a FAT project
instead so Gradle can resolve them.
