# FantasyKonsole

FantasyKonsole is a pseudo-fantasy console. It brings the restraints of a fantasy console (fixed FPS, fixed resolution, limited color palette, integrated tools etc) built on top of LibGDX and Kotlin.

## Quick Start: The Game API

To create a game, implement the `Game` interface. The runner passes `Graphics` and `Input` through your constructor, in that order, so store them as properties and use them from any method:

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

The starter project puts its game in `src/main/kotlin/game/KGame.kt`, but that
filename and class name are not special. After the project is compiled, the IDE
and folder-mode runner use reflection to find the single concrete class that
implements `konsole.Game`. A project must define exactly one such class.

```mermaid
flowchart LR
    source["Kotlin source<br/>(any .kt file)"] --> compile["Gradle compiles<br/>the project"]
    compile --> classes["build/classes/..."]
    classes --> reflect["Reflection scans compiled<br/>classes for konsole.Game"]
    reflect -->|"exactly one"| entry["Game class + source file"]
    entry --> ide["IDE opens and protects<br/>that source file"]
    entry --> runner["Runner creates<br/>that game class"]
    reflect -->|"none or more than one"| invalid["Project validation error"]
```

Before the first build there are no classes to inspect, so the IDE only checks
that a Kotlin source file exists under `src/main/kotlin`, opens the project, and
compiles it on the first run. The standalone folder-mode runner requires
compiled classes and can use `-Dkonsole.gameClass=<name>` to choose one when a
project intentionally has more than one implementation.

The runner manages the game loop, calling these methods in order:

### 1. `initialize()`
Called once when the game starts. Use the injected `graphics` and `input` to set up your game state, clear the screen, or load initial data.
*   **Example:** `override fun initialize() { graphics.cls("BACKGROUND") }`

### 2. `update()`
Called at a fixed rate. This is where your game logic lives. Read from the injected `input` and only change the state of your game here.
*   **Example:** `if (input.isPressed(Button.A)) { player.jump() }`

### 3. `draw()`
Called once per frame. This is the only place where you should write pixels to the screen through the injected `graphics`.
*   **Example:** `graphics.dot(player.x, player.y, "WHITE")`

Colors come from the project palette, which is edited in the startup or
spritesheet screens and saved as `ALIAS=RRGGBBAA` lines. Pass the alias string
to drawing methods, for example `graphics.cls("BACKGROUND")`. The runner loads
the palette before the game starts, and unknown aliases fail with an error that
lists the available colors.

---

## Multi-project
This project is subdivided into 3 Gradle modules under `modules/`:
- The Game
  - `core-api` contains the APIs of the console allowing the user to write his game logic.
  - The starter game and its spritesheet assets live in `releases/template`, not in the API library.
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
classes, assets, and additional runtime dependencies, but not a copy of the
runner or core API. The runner loads game classes and dependencies separately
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
