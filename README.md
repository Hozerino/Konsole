# FantasyKonsole

FantasyKonsole is a pseudo-fantasy console, if I can say that, the idea is to bring the restraints of a fantasy console (fixed FPS, fixed resolution, limited color palette, integrated tools etc), but as I'm not the best hardware-to-software dev, I built these restraints on top of LibGDX and Kotlin. After all I wish it is fun to use.

## Multi-project
This project is subdivided into 3 parts:
- The Game
  - Contains the APIs of the console allowing the user to write his game logic.
  - Contains the Spritesheet asset!
  - Outputs a Framebuffer that represents the pixel outputs of the engine
- The Runner
    - Uses a FramebufferRenderer to read the Framebuffer output of the game and render using LibGDX
    - Reads the game configuration and runs the game loop, calling initialize, update and draw.
- The IDE
    - The whole idea was to make a PICO-8 inspired IDE, so this is the mostly AI-coded part as I suck with UI and mainly code-declared UI, but I will revisit that! 
    - The IDE is a Kotlin Compose project that knows how to compile the user's game code, edit the spritesheet and run the game using the embedded runner. It also builds the project and exports it as a runnable jar file.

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
