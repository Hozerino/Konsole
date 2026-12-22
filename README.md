# FantasyKonsole

FantasyKonsole is a small game development framework made in Kotlin + LibGDX. It contains an optional Editor and all needed dependencies (JDK and Gradle) are embedded in the release.

Despite the name, Konsole is not an actual Fantasy Console as it does not emulate hardware at all, it just encapsulates the game execution environment while exposing tools and APIs similar to those of actual Fantasy Consoles, such as PICO-8 (which is awesome and the reason of all this).

## Quick Start: The IDE and Game API

The releases contain two executables:
- **The IDE**: A visual project editor, it contains a simple code editor, spritesheet editor etc. The idea was to make a standalone development environment.

- **The Runner**: A jarfile that receives as arguments a project path or a .kcart file and executes and renders the game.

1. Starting a project
![img.png](img.png)

2. Spritesheet editor
![img_1.png](img_1.png)

3. Code editor (with sprite preview)
![img_2.png](img_2.png)
and dark mode:
![img_4.png](img_4.png)

4. Running the game
![img_3.png](img_3.png)

## Game implementation
To create a game, implement the `Game` interface. The Konsole APIs `Graphics` and `Input` are injected through the constructor:

```kotlin
class MyGame(
    private val graphics: Graphics,
    private val input: Input,
) : Game {
    override fun initialize() {}
    override fun update() {}
    override fun draw() {}
}
```

The runner manages the game loop, calling these methods in order:

### 1. `initialize()`
Called once when the game starts. Use the injected `graphics` and `input` to set up your game state, clear the screen, or load initial data.
* `override fun initialize() { graphics.cls("BACKGROUND") }`

### 2. `update()`
Called at a fixed rate. This is where your game logic lives. Read from the injected `input` and only change the state of your game here.
* `if (input.isPressed(Button.A)) { player.jump() }`

### 3. `draw()`
Called once per frame. This is the only place where you should write pixels to the screen through the injected `graphics`.
* `graphics.dot(player.x, player.y, "WHITE")`


### Project properties

Project have a set of pre-defined (but dynamic) properties, such as:
- Screen resolution in pixels
- Spritesheet size in pixels
- Map's tile size in pixels
- Map size in tiles
- Palette (color names etc)

These settings are set on project setup and can be modified by editing the file `assets/game/konsole.properties`.

---

## Using external IDEs and tools
The user's game project is simply a Gradle project with the necessary dependencies embedded, you can import it on any IDE you wish (I strongly recommend IntelliJ, though).

As for the spritesheet, it is a .png image so you can edit that from outside, the color palette will update automatically.

---

## Colors
Colors come from the project palette, which can be set during project startup and/or
edited in the spritesheet screen. It is persisted as name=value and in the file `palette.txt` in the game project folder. 

The format is `COLOR_NAME=RRGGBBAA`. Use the string on method calls, for example `graphics.cls("BACKGROUND")`. The runner loads
the palette before the game starts, and unknown aliases fail with an error that
lists the available colors.

---

## Multi-project
Konsole is subdivided into 3 Gradle modules under `modules/`:
- The Game
  - `core-api` contains the APIs of the console allowing the user to write his game logic.
  - The actual starter game files and its spritesheet assets live in `releases/template`, not in the API library.
  - Outputs a Framebuffer that represents the pixel outputs of the engine
- The Runner
    - `konsole-runner` uses a FramebufferRenderer to read the Framebuffer output of the game and render using LibGDX
    - Reads the game configuration and runs the game loop, calling initialize, update and draw.
- The IDE
    - `compose-ide` is a PICO-8 inspired IDE built with Kotlin Compose. It handles compilation, spritesheet editing, and runs the game using the embedded runner.

The root `gradle/` directory contains the standard Gradle wrapper configuration
used to build this repository and is copied into the starter project.

## Game builds and distribution
(To be written someday)
