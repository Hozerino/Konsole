# Updating Existing Projects

The IDE checks each project when it is opened. Its `.konsole-project` file
contains `project.format.version`; projects without this file are treated as
legacy. If an update is needed, the IDE asks before changing anything. Choose
**Update and open** to continue, or **Not now** to leave the project unopened
and unchanged.

The current migration:

- Adds `palette.txt`, `tilemap.txt`, or `tileflags.txt` only when missing.
- Fills in missing or invalid screen and map settings in
  `assets/game/konsole.properties`, preserving other properties.
- Replaces `libs/konsole_runner.jar` with the engine bundled with the IDE, so
  older projects receive current APIs such as `Graphics.map`.
- Writes the current project format version to `.konsole-project` after the
  migration work succeeds.

Existing source files and sprites are not replaced. Existing palette, map, and
tile-flag files are also kept. If an update fails, the IDE reports the error and
does not mark the project as current; retrying the update can finish the work.
Projects with a format version newer than the IDE supports are rejected, so
update the IDE before opening them.

After migration, the startup screen shows the map's current dimensions and lets
you resize it before opening. Resizing preserves cells in the overlapping
top-left area, fills newly added cells with `-1` (empty), and discards cells
outside the bounds if the map is made smaller.

## Updating the migration

Project format detection and migration are implemented in
`ProjectRepository.requiresMigration` and `ProjectRepository.migrateProject`.
The startup confirmation and map-size prompt are in `ProjectStartScreen`.
When a future project change needs migration:

1. Increment `CURRENT_PROJECT_FORMAT_VERSION` in `ProjectRepository`.
2. Add the migration for the new version, preserving existing user data where
   possible. The bundled engine library is available to migrations as
   `bundledEngineLibrary`.
3. Keep the version marker write last, after the migration succeeds.
4. Add repository tests for the upgrade, preserved files, and failure cases.
5. Update this document to describe the new migration's effects.
