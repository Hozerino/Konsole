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
