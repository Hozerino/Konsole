# Konsole game project

This Gradle project contains your game source at
`src/main/kotlin/game/FakeGame.kt`, and its spritesheet and palette under
`assets/game/`. Import this folder into your external editor to edit the game.

The game class receives `Graphics` and `Input` through its constructor. Store
them as properties so `initialize`, `update`, and `draw` can all use them, for
example `graphics.cls("BACKGROUND")` or `input.isPressed(Button.A)`.

The palette file uses one `ALIAS=RRGGBBAA` color per line. Pass the alias string
to drawing methods, for example `graphics.cls("BACKGROUND")`. The runner loads
the palette before the game starts, and unknown aliases fail with an error that
lists the available colors. The Konsole game API and desktop runner are
distributed as JAR files in `libs/`; their implementation source is not part of
this project. The included Gradle wrapper and cached dependencies support
offline builds when launched from the bundled FantasyKonsole IDE distribution.
In the IDE, use **Compile & Run** to build and launch the game, or **Generate
Release** to export a self-contained ZIP under `release/` that already contains
a private Java runtime. From a shell, the equivalent task is:

```text
gradlew.bat packageGameRelease
```

The exported game needs no Java installation; keep its executable beside the
`app/` and `runtime/` folders.
