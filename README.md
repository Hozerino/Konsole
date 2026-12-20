# FantasyKonsole

FantasyKonsole is a pseudo-fantasy console. I mean "pseudo" because it doesn't actually emulate hardware, it just exposes a set of APIs that interact with a controlled environment.
Basically, the way it works is that it runs a game loop that calls some functions at a fixed rate and push the output to a pixel buffer that is then rendered to the screen via LibGDX. The game loop is managed by the runner, which is a separate project from the IDE and the game itself.

## Quick Start: The Game API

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

---

## Colors
Colors come from the project palette, which can be set during project startup and/or
edited in the spritesheet screen. It is persisted as name=value and in the file `palette.txt` in the game project folder. 

The format is `COLOR_NAME=RRGGBBAA`. Use the string on method calls, for example `graphics.cls("BACKGROUND")`. The runner loads
the palette before the game starts, and unknown aliases fail with an error that
lists the available colors.

---

## Multi-project
This project is subdivided into 3 Gradle modules under `modules/`:
- The Game
  - `core-api` contains the APIs of the console allowing the user to write his game logic.
  - The actual starter game files and its spritesheet assets live in `releases/template`, not in the API library.
  - Outputs a Framebuffer that represents the pixel outputs of the engine
- The Runner
    - `konsole-runner` uses a FramebufferRenderer to read the Framebuffer output of the game and render using LibGDX
    - Reads the game configuration and runs the game loop, calling initialize, update and draw.
- The IDE
    - `compose-ide` is a PICO-8 inspired IDE built with Kotlin Compose. It handles compilation, spritesheet editing, and runs the game using the embedded runner.

```mermaid
flowchart TD
    root["Root Gradle project<br/>Wrapper and shared build config"]
    core["modules/core-api<br/>Game API and framebuffer<br/>Produces core_api.jar"]
    runner["modules/konsole-runner<br/>LibGDX game loop and renderer<br/>Produces konsole_runner.jar with core API + dependencies"]
    ide["modules/compose-ide<br/>Kotlin Compose IDE<br/>Produces fantasy_konsole_ide.jar"]
    releases["releases/<br/>Starter template and release tools<br/>Generated release output (ignored)"]

    root --> core
    root --> runner
    root --> ide
    runner -->|"Gradle dependency"| core
    ide -->|"Gradle dependency"| core
    ide -->|"Stages the runner JAR"| runner
    ide -->|"Stages the starter template"| releases
    root -.->|"Copies Gradle wrapper into template"| releases
```

The root `gradle/` directory contains the standard Gradle wrapper configuration
used to build this repository and is copied into the starter project.

## Game builds and distribution

The IDE uses Gradle to compile the editable Kotlin game. **Compile & Run**
launches the runner in game-folder mode using the project's compiled classes
and assets; **Export .kcart** creates a slim cartridge containing the game
classes, Kotlin sources, assets, and additional runtime dependencies, but not a
copy of the runner or core API. The runner loads game classes and dependencies separately
so they share the runner's API types.
**Standalone** packages the runner, cartridge, and a private Java runtime in a
platform-specific ZIP. Players can also open a `.kcart` with the runner using
`java -jar konsole_runner.jar --cartridge MyGame.kcart`.
To run a compiled project folder, build it and stage its runtime dependencies,
then use `KonsoleRunner.cmd --game-dir path\to\game-project`.

In the IDE code editor, Ctrl-click a documented API type or member to open its
entry in the API browser. For members, the editor uses the receiver's declared
API type, so calls such as `graphics.cls()` navigate to the `Graphics` entry.

## Overall architecture
This is not a real fantasy console, so there isn't a CPU, Memory, GPU etc, the most "low-level" part we got are the APIs for each "in/out" device, those being:
- Game
- Graphics
- Input
- SpriteSheet
- FrameBuffer
- Color

## AI use in this project
My end-goal was to have a PICO-8 inspired environment but merged together with the JVM and Kotlin ecosystem; but as sometimes I'm lazy to build the tools from scratch, I relied on assistants to prototype my tools.

I don't intend to release and maintain a pure-AI project, as I must know the ins and outs before having to ask a robot to tell me how my project works; however, as the prototyping phase is the hottest right now, I first build the feature, make the robots refactor it, dive into the code to understand and to one more refactor not for performance but for human readability and to add my own spice, and this may take a while for some features... I'll think of something to mark the to-do features that require the "human-spice".
