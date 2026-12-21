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
- Fills in missing or invalid screen and tile-map settings in
  `assets/game/konsole.properties`, preserving other properties. It writes
  map dimensions using `tilemap.width` and `tilemap.height`, and cell pixel
  dimensions using `tilemap.tile.width` and `tilemap.tile.height`.
- Adds the live tile-map forwarding to an older `build.gradle` run task so
  Compile & Run uses unsaved map edits, matching the live spritesheet.
- Replaces `libs/konsole_runner.jar` with the engine bundled with the IDE, so
  older projects receive current APIs such as `Graphics.map`.
- Writes the current project format and IDE release versions to `.kproject`
  after the migration work succeeds.

Existing source files and sprites are not replaced. Existing palette and
tile-flag files are kept. Existing map cell data is preserved while the map is
rewritten with canonical dimensions and tile cell sizes. If an update fails,
the IDE reports the error and does not mark the project as current; retrying
the update can finish the work.

Updating only changes project files and settings; it does not compile the game.
An older project whose source no longer builds against changed game APIs still
opens after updating. Fix the reported code errors in the editor, then use
**Save** or **Compile & Run** to build. **Force update project** in the Project
settings tab also skips compilation and leaves the build pending until then.
Projects with a format version newer than the IDE supports are rejected, so
update the IDE before opening them.

Map dimensions are stored in `tilemap.width` and `tilemap.height` in
`assets/game/konsole.properties`. `tilemap.tile.width` and
`tilemap.tile.height` set each cell's pixel dimensions; they default to the
existing map's values or 8 pixels and must be between 1 and 256. Map dimensions
must be between 1 and 4096 cells. Older `map.width` and `map.height` settings
remain readable and are converted during migration or when IDE settings are
saved. If `tilemap.txt` already exists, its map width and height are retained.
Valid configured tile cell sizes are applied; if those are missing or invalid,
the existing map's cell sizes are retained. Without a map file, valid
configured dimensions are used, or the IDE creates a default map based on the
screen size.

Open `konsole.properties` from the project assets in the IDE to edit these
values. Resizing the map preserves cells in the overlapping top-left area,
fills newly added cells with `-1` (empty), and discards cells outside the
bounds if the map is made smaller. Changing cell pixel dimensions changes
`graphics.map()` placement and `getFlagPixel` lookup; spritesheet source tiles
remain 8×8, so other cell sizes can make drawn tiles overlap or leave gaps.
When editing settings, invalid dimensions are rejected and are not saved.
During migration, missing or out-of-range values fall back to the existing map
geometry, or to the defaults for a project without a map.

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
