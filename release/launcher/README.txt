FantasyKonsole IDE
==================

This folder is a complete, portable FantasyKonsole installation. It includes
its own Java runtime, Gradle home, Kotlin compiler, and starter project
templates, so no separate Java or Gradle installation is required.

To start the IDE:
  1. Double-click FantasyKonsoleIDE.cmd (or run it from a terminal).
  2. Use "Open a project" to load an existing game, or create a new one.

Your projects are created under Projects/ by default.

Project types
-------------
LITE projects have no build tool. Compile & Run uses the bundled Kotlin
compiler and the runtime Java. Put extra JARs in libs/ if the game needs them.

FAT projects use the Gradle wrapper in the project folder. The bundled
runtime/gradle home already contains the default engine dependencies, and
Gradle can download extra dependencies you declare in build.gradle.

Generate Release works for both types and writes a self-contained game ZIP to
the project's release/ folder. The game ZIP includes its own private runtime, so
players do not need Java.

Do not move FantasyKonsoleIDE.cmd away from FantasyKonsoleIDE.jar, runtime/,
tools/, or templates/.
