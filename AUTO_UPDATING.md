# Updating Existing Projects

The IDE checks each project when it is opened. Its `.kproject` file contains
`project.format.version` and `project.release.version`. Projects without a
valid current marker, including projects with only the legacy
`.konsole-project` marker, are treated as needing an update. Projects already marked for the current IDE release open directly. If an
update is needed, the IDE asks before changing anything.
Choose **Update and open** to continue, or **Not now** to leave the project
unopened and unchanged.

The current migration:

- Adds `palette.txt`, `tilemap.txt`, or `tileflags.txt` only when missing.
- Fills in missing or invalid screen and map settings in
  `assets/game/konsole.properties`, preserving other properties.
- Adds the live tile-map forwarding to an older `build.gradle` run task so
  Compile & Run uses unsaved map edits, matching the live spritesheet.
- Replaces `libs/konsole_runner.jar` with the engine bundled with the IDE, so
  older projects receive current APIs such as `Graphics.map`.
- Writes the current project format and IDE release versions to `.kproject`
  after the migration work succeeds.

Existing source files and sprites are not replaced. Existing palette, map, and
tile-flag files are also kept. If an update fails, the IDE reports the error and
does not mark the project as current; retrying the update can finish the work.
Projects with a format version newer than the IDE supports are rejected, so
update the IDE before opening them.

Map dimensions are stored in `map.width` and `map.height` in
`assets/game/konsole.properties`. Open that file from the project assets in the
IDE and edit the dimensions (in tiles); save the file to resize the map.
Resizing preserves cells in the overlapping top-left area, fills newly added
cells with `-1` (empty), and discards cells outside the bounds if the map is
made smaller. Invalid dimensions are rejected and are not saved.

## Updating the migration

Project format detection and migration are implemented in
`ProjectRepository.requiresMigration` and `ProjectRepository.migrateProject`.
The startup migration confirmation is in `ProjectStartScreen`; the
configuration editor is the `konsole.properties` project asset.
When a future project change needs migration:

1. Increment `CURRENT_PROJECT_FORMAT_VERSION` in `ProjectRepository`.
2. Add the migration for the new version, preserving existing user data where
   possible. The bundled engine library is available to migrations as
   `bundledEngineLibrary`.
3. Keep the version marker write last, after the migration succeeds.
4. Add repository tests for the upgrade, preserved files, and failure cases.
5. Update this document to describe the new migration's effects.

## Release versioning

`releases/build-release.version` is the version used by
`releases/build-release.ps1`. It starts at `0.0.1`; each successful release
build packages that version in the IDE folder and archive names, then
increments the patch component for the next build. Failed builds do not
advance the file. To change the major or minor version, edit the file before
building; the script still increments the patch after success.
