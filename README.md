# Konsole

A [libGDX](https://libgdx.com/) project generated with [gdx-liftoff](https://github.com/libgdx/gdx-liftoff).

## Architecture

The project is split so that game code never touches libGDX:

- `core` is pure Kotlin. `Framebuffer` is a low-resolution RGBA8888 pixel matrix, and `Graphics` provides the drawing primitives (`cls`, `dot`, `line`, `circle`, `rect`). All drawing only changes pixels in that matrix.
- `lwjgl3` is the libGDX desktop backend. It runs the fixed-step loop, maps the keyboard to console buttons, and uploads the framebuffer to a nearest-neighbour texture that is scaled to the window.

A game implements `konsole.Game`:

```kotlin
class MyGame : Game {
    override fun initialize(graphics: Graphics) = Unit
    override fun update(input: Input) = Unit
    override fun draw(graphics: Graphics) {
        graphics.cls(Colors.BLACK)
        graphics.dot(10, 10, Colors.RED)
    }
}
```

The framebuffer uses a bottom-left origin, so `y` grows upwards.

## Sprite sheets

Place game PNG assets in `core/src/main/resources/game`, next to the game module.
The desktop backend loads `game/sprites.png` as an 8x8-tile sheet and passes its
pixels to the platform-independent `Graphics` API. Sprite numbers count
left-to-right and top-to-bottom, like PICO-8; transparent pixels do not
overwrite the screen.

```kotlin
graphics.spr(0, x, y)                 // one 8x8 sprite
graphics.spr(4, x, y, width = 2)      // two adjacent tiles
```

`FakeGame` uses sprite 0 from the sample sheet at
`core/src/main/resources/game/sprites.png`. To use a different PNG or tile size,
change the `SpriteSheetLoader.load` call in the desktop backend.

## IDE prototype

Run `gradlew.bat :ide:run` on Windows or `./gradlew :ide:run` on macOS/Linux to
open the LibGDX-based IDE prototype. It edits
`core/src/main/kotlin/game/FakeGame.kt`; **Save** writes the file and
**Compile & Run** invokes `:lwjgl3:run`, showing Gradle/compiler output in the
IDE and opening the game in its own window. **Stop** closes the running game.
This first prototype is intentionally wired to the included sample game.

## Building a portable Windows release

The Windows release bundle includes the IDE, a Java 17 JDK, the Gradle wrapper
distribution and warmed dependency caches, and a starter game project. Build it
from PowerShell on a Windows machine with:

```powershell
.\release\build-release.ps1 -JdkPath "C:\path\to\jdk-17"
```

The script builds and tests the project, verifies the starter project can
compile offline, then creates a folder and ZIP under `release`. The JDK path
must point to an extracted 64-bit Java 17 JDK. Users launch `launch-studio.bat`;
they do not need to install Java or Gradle or download build dependencies. The
first release script targets Windows x64 only. Review
`release/THIRD-PARTY-NOTICES.txt` and all bundled dependency licenses before
redistributing a release.

## Platforms

- `core`: Platform-independent game logic and the pixel framebuffer.
- `lwjgl3`: Primary desktop platform using LWJGL3; was called 'desktop' in older docs.

## Gradle

This project uses [Gradle](https://gradle.org/) to manage dependencies.
The Gradle wrapper was included, so you can run Gradle tasks using `gradlew.bat` or `./gradlew` commands.
Useful Gradle tasks and flags:

- `--continue`: when using this flag, errors will not stop the tasks from running.
- `--daemon`: thanks to this flag, Gradle daemon will be used to run chosen tasks.
- `--offline`: when using this flag, cached dependency archives will be used.
- `--refresh-dependencies`: this flag forces validation of all dependencies. Useful for snapshot versions.
- `build`: builds sources and archives of every project.
- `cleanEclipse`: removes Eclipse project data.
- `cleanIdea`: removes IntelliJ project data.
- `clean`: removes `build` folders, which store compiled classes and built archives.
- `eclipse`: generates Eclipse project data.
- `idea`: generates IntelliJ project data.
- `lwjgl3:jar`: builds application's runnable jar, which can be found at `lwjgl3/build/libs`.
- `lwjgl3:run`: starts the application.
- `test`: runs unit tests (if any).

Note that most tasks that are not specific to a single project can be run with `name:` prefix, where the `name` should be replaced with the ID of a specific project.
For example, `core:clean` removes `build` folder only from the `core` project.
