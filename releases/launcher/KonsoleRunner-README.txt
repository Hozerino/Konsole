FantasyKonsole Runner
=====================

This is a standalone player for FantasyKonsole cartridges and compiled game
folders. It includes its own Java runtime and does not require an installed
Java.

To play a cartridge:
  1. Run KonsoleRunner.cmd MyGame.kcart
  2. Or run KonsoleRunner.cmd without arguments to browse for a cartridge.
  3. You can also drag a .kcart file onto KonsoleRunner.cmd.

To launch a compiled game project folder:
  KonsoleRunner.cmd --game-dir path\to\game-project

The project must already be compiled and have its runtime dependencies staged.
See the project README for the `classes stageRunnerGameDependencies` Gradle
tasks. This folder mode does not compile source code.

Keep KonsoleRunner.cmd, Runner/, and runtime/ together. The Runner/ folder
contains konsole_runner.jar; runtime/jdk contains its private Java runtime.
Third-party notices are included under licenses/.
