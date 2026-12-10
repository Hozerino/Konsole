FantasyKonsole IDE
==================

This folder is a complete, portable FantasyKonsole IDE installation. It includes
its own Java runtime, Gradle home, and starter project template, so no separate
Java or Gradle installation is required.

To start the IDE:
  1. Double-click FantasyKonsoleIDE.cmd (or run it from a terminal).
  2. Use "Open a project" to load an existing game, or create a new one.

Your projects are created under Projects/ by default.

Projects
--------
Every project uses the Gradle wrapper in the project folder. The bundled
runtime/gradle home already contains the default engine dependencies, and
Gradle can download extra dependencies you declare in build.gradle. Everything
downloaded is cached under runtime/gradle so the installation stays portable.

Standalone writes a self-contained game ZIP to the project's release/ folder.
The game ZIP includes its own private runtime, so players do not need Java.

The separate FantasyKonsoleRunner release can play exported .kcart files
without the IDE or Gradle. Run `KonsoleRunner.cmd` to browse for a cartridge,
pass `path\to\MyGame.kcart`, or drag a `.kcart` file onto that launcher. To run
a compiled game project folder, use
`KonsoleRunner.cmd --game-dir path\to\game-project` after building the project
and staging its runtime dependencies.

Do not move FantasyKonsoleIDE.cmd away from fantasy_konsole_ide.jar, runtime/,
or templates/.
