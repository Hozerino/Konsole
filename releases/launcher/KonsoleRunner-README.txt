FantasyKonsole Runner
=====================

This is a standalone player for FantasyKonsole cartridges. It includes its
own Java runtime and does not require the IDE, Gradle, or an installed Java.

To play a cartridge:
  1. Run KonsoleRunner.cmd MyGame.kcart
  2. Or run KonsoleRunner.cmd without arguments to browse for a cartridge.
  3. You can also drag a .kcart file onto KonsoleRunner.cmd.

Keep KonsoleRunner.cmd, Runner/, and runtime/ together. The Runner/ folder
contains konsole_runner.jar; runtime/jdk contains its private Java runtime.
Third-party notices are included under licenses/.
