package ide.compose.infrastructure

import java.nio.file.Files
import java.util.Properties
import javax.imageio.ImageIO
import konsole.PaletteEntry
import konsole.PaletteFormat
import konsole.TileFlagData
import konsole.TileFlagsFormat
import konsole.TileMap
import konsole.TileMapFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertNull
import kotlin.test.assertNotNull

class ProjectRepositoryTest {
    @Test
    fun createsConfiguredProjectsFromTheBundledTemplate() {
        val projects = Files.createTempDirectory("konsole-new-projects")
        val template = Files.createTempDirectory("konsole-project-template")
        try {
            Files.createDirectories(template.resolve("src/main/kotlin/game"))
            Files.createDirectories(template.resolve("assets/game"))
            Files.createDirectories(template.resolve("libs"))
            Files.writeString(template.resolve("build.gradle"), "")
            Files.writeString(template.resolve("settings.gradle"), "")
            Files.writeString(template.resolve("gradlew"), "")
            Files.writeString(template.resolve("gradlew.bat"), "")
            Files.createDirectories(template.resolve("gradle/wrapper"))
            Files.createFile(template.resolve("gradle/wrapper/gradle-wrapper.jar"))
            Files.writeString(template.resolve("gradle/wrapper/gradle-wrapper.properties"), "")
            Files.writeString(template.resolve("src/main/kotlin/game/FakeGame.kt"), "package game\n")
            Files.writeString(template.resolve("assets/game/palette.txt"), "BACKGROUND=000000FF\n")
            Files.createFile(template.resolve("libs/konsole_runner.jar"))

            val repository = ProjectRepository.createProject(
                projectsDirectory = projects,
                projectName = "Pixel Quest",
                templateDirectory = template,
                screenWidth = 320,
                screenHeight = 180,
                sheetWidth = 256,
                sheetHeight = 128,
                palette = listOf(
                    PaletteEntry("BLACK", 0x000000FF),
                    PaletteEntry("SPARK", 0xFF8040FF.toInt()),
                ),
                mapWidth = 48,
                mapHeight = 36,
            )

            assertEquals(projects.resolve("Pixel Quest"), repository.root)
            assertEquals("Pixel Quest", repository.projectName)
            assertEquals("0.0.1", repository.projectVersion)
            assertEquals(
                "rootProject.name = 'Pixel Quest'\n",
                Files.readString(repository.root.resolve("settings.gradle")),
            )
            assertEquals(
                listOf(0x000000FF, 0xFF8040FF.toInt()),
                Files.readAllLines(repository.palettePath).map {
                    PaletteFormat.parseColor(it.substringAfter('='))
                },
            )
            assertTrue(Files.isRegularFile(repository.palettePath))
            assertTrue(Files.readString(repository.palettePath).contains("SPARK=FF8040FF"))
            val sheet = ImageIO.read(repository.spritesheetPath.toFile())
            assertEquals(256, sheet.width)
            assertEquals(128, sheet.height)
            val configuration = Properties().apply {
                Files.newInputStream(repository.root.resolve("assets/game/konsole.properties")).use(::load)
            }
            assertEquals("320", configuration.getProperty("screen.width"))
            assertEquals("180", configuration.getProperty("screen.height"))
            assertEquals("48", configuration.getProperty("tilemap.width"))
            assertEquals("36", configuration.getProperty("tilemap.height"))
            assertEquals("8", configuration.getProperty("tilemap.tile.width"))
            assertEquals("8", configuration.getProperty("tilemap.tile.height"))
            val map = TileMapFormat.parse(Files.readString(repository.tileMapPath))
            assertEquals(48, map.width)
            assertEquals(36, map.height)
            assertTrue(map.tiles().all { it == TileMap.EMPTY })
            assertTrue(TileFlagsFormat.parse(Files.readString(repository.tileFlagsPath)).names.isEmpty())
            assertTrue(Files.isRegularFile(repository.sourcePath))
            assertEquals(
                "project.format.version=3\nproject.release.version=0.0.1\n",
                Files.readString(repository.root.resolve(".kproject")),
            )
        } finally {
            projects.toFile().deleteRecursively()
            template.toFile().deleteRecursively()
        }
    }

    @Test
    fun resizingAnExistingMapPreservesCellsAndAddsEmptySpace() {
        val root = Files.createTempDirectory("konsole-project-map-resize")
        try {
            Files.writeString(root.resolve("build.gradle"), "")
            Files.writeString(root.resolve("settings.gradle"), "")
            Files.writeString(root.resolve("gradlew.bat"), "")
            Files.createDirectories(root.resolve("src/main/kotlin/game"))
            Files.createDirectories(root.resolve("assets/game"))
            Files.createDirectories(root.resolve("libs"))
            Files.writeString(root.resolve("src/main/kotlin/game/FakeGame.kt"), "package game\n")
            Files.writeString(root.resolve("assets/game/sprites.png"), "png")
            Files.writeString(root.resolve("libs/konsole_runner.jar"), "")
            Files.writeString(
                root.resolve("assets/game/konsole.properties"),
                "screen.width=64\nscreen.height=64\nmap.width=2\nmap.height=2\n",
            )
            Files.writeString(
                root.resolve("assets/game/tilemap.txt"),
                TileMapFormat.format(
                    TileMap(2, 2, intArrayOf(3, 4, 5, 6)),
                ),
            )
            val engineLibrary = root.resolve("current-engine.jar")
            Files.writeString(engineLibrary, "current engine")
            val repository = ProjectRepository.openProject(
                root,
                migrateLegacy = true,
                bundledEngineLibrary = engineLibrary,
            )

            repository.resizeMap(
                ide.compose.domain.ProjectSettings(
                    screenWidth = 64,
                    screenHeight = 64,
                    mapWidth = 3,
                    mapHeight = 4,
                ),
            )

            val resized = TileMapFormat.parse(Files.readString(repository.tileMapPath))
            assertEquals(3, resized.width)
            assertEquals(4, resized.height)
            assertEquals(3, resized[0, 0])
            assertEquals(4, resized[1, 0])
            assertEquals(5, resized[0, 1])
            assertEquals(6, resized[1, 1])
            assertEquals(TileMap.EMPTY, resized[2, 0])
            assertEquals(TileMap.EMPTY, resized[2, 3])
            assertEquals(3, repository.readSettings().mapWidth)
            assertEquals(4, repository.readSettings().mapHeight)
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun requiresGradleFilesForBundledProjects() {
        val root = Files.createTempDirectory("konsole-gradle-required")
        try {
            Files.createDirectories(root.resolve("src/main/kotlin/game"))
            Files.createDirectories(root.resolve("assets/game"))
            Files.createDirectories(root.resolve("libs"))
            Files.writeString(root.resolve("src/main/kotlin/game/FakeGame.kt"), "package game\n")
            Files.writeString(root.resolve("assets/game/sprites.png"), "png")
            Files.writeString(root.resolve("libs/konsole_runner.jar"), "")

            assertEquals(
                "Missing required Gradle file: build.gradle or build.gradle.kts",
                ProjectRepository.validateProjectRoot(root),
            )
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun asksForMigrationBeforeOpeningProjectsWithoutAMarkerFile() {
        val root = Files.createTempDirectory("konsole-bundled-project")
        try {
            Files.writeString(root.resolve("build.gradle"), "")
            Files.writeString(root.resolve("settings.gradle"), "")
            Files.writeString(root.resolve("gradlew.bat"), "")
            Files.createDirectories(root.resolve("src/main/kotlin/game"))
            Files.createDirectories(root.resolve("assets/game"))
            Files.createDirectories(root.resolve("libs"))
            Files.writeString(root.resolve("src/main/kotlin/game/FakeGame.kt"), "package game\n")
            Files.writeString(root.resolve("assets/game/sprites.png"), "png")
            Files.writeString(root.resolve("libs/konsole_runner.jar"), "")

            assertTrue(ProjectRepository.requiresMigration(root))
            assertFailsWith<IllegalArgumentException> {
                ProjectRepository.openProject(root)
            }
            assertFalse(Files.exists(root.resolve(".konsole-project")))

            val engineLibrary = root.resolve("current-engine.jar")
            Files.writeString(engineLibrary, "current engine")
            val repository = ProjectRepository.openProject(
                root,
                migrateLegacy = true,
                bundledEngineLibrary = engineLibrary,
            )
            assertEquals(root, repository.root)
            assertEquals(
                "project.format.version=3\nproject.release.version=0.0.1\n",
                Files.readString(root.resolve(".kproject")),
            )
            assertEquals("current engine", Files.readString(root.resolve("libs/konsole_runner.jar")))
            assertTrue(Files.isRegularFile(repository.palettePath))
            assertTrue(Files.isRegularFile(repository.tileMapPath))
            assertTrue(Files.isRegularFile(repository.tileFlagsPath))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun opensOutdatedProjectWithoutUpdatingWhenRequested() {
        val root = Files.createTempDirectory("konsole-open-outdated")
        try {
            Files.writeString(root.resolve("build.gradle"), "")
            Files.writeString(root.resolve("settings.gradle"), "")
            Files.writeString(root.resolve("gradlew.bat"), "")
            Files.createDirectories(root.resolve("src/main/kotlin/game"))
            Files.createDirectories(root.resolve("assets/game"))
            Files.createDirectories(root.resolve("libs"))
            Files.writeString(root.resolve("src/main/kotlin/game/FakeGame.kt"), "package game\n")
            Files.writeString(root.resolve("assets/game/sprites.png"), "png")
            Files.writeString(root.resolve("libs/konsole_runner.jar"), "")
            Files.writeString(root.resolve(".kproject"), "project.format.version=2\n")
            val metadata = Files.readString(root.resolve(".kproject"))

            assertTrue(ProjectRepository.requiresMigration(root, "0.0.2"))
            assertFailsWith<IllegalArgumentException> {
                ProjectRepository.openProject(root, currentReleaseVersion = "0.0.2")
            }
            val repository = ProjectRepository.openProject(
                root,
                currentReleaseVersion = "0.0.2",
                openWithoutUpdating = true,
            )

            assertEquals(root, repository.root)
            assertEquals(metadata, Files.readString(root.resolve(".kproject")))
            assertFalse(Files.exists(root.resolve("assets/game/palette.txt")))
            assertFalse(Files.exists(root.resolve("assets/game/tilemap.txt")))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun opensProjectsMarkedForTheCurrentReleaseWithoutMigration() {
        val root = Files.createTempDirectory("konsole-current-project")
        try {
            Files.writeString(root.resolve("build.gradle"), "")
            Files.writeString(root.resolve("settings.gradle"), "")
            Files.writeString(root.resolve("gradlew.bat"), "")
            Files.createDirectories(root.resolve("src/main/kotlin/game"))
            Files.createDirectories(root.resolve("assets/game"))
            Files.createDirectories(root.resolve("libs"))
            Files.writeString(root.resolve("src/main/kotlin/game/FakeGame.kt"), "package game\n")
            Files.writeString(root.resolve("assets/game/sprites.png"), "png")
            Files.writeString(root.resolve("libs/konsole_runner.jar"), "")
            Files.writeString(
                root.resolve(".kproject"),
                "project.format.version=3\nproject.release.version=0.0.1\n",
            )

            assertFalse(ProjectRepository.requiresMigration(root, "0.0.1"))
            assertEquals(root, ProjectRepository.openProject(root, currentReleaseVersion = "0.0.1").root)
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun requiresMigrationWhenProjectReleaseIsOlderThanTheIde() {
        val root = Files.createTempDirectory("konsole-outdated-project")
        try {
            Files.writeString(root.resolve("build.gradle"), "")
            Files.writeString(root.resolve("settings.gradle"), "")
            Files.writeString(root.resolve("gradlew.bat"), "")
            Files.createDirectories(root.resolve("src/main/kotlin/game"))
            Files.createDirectories(root.resolve("assets/game"))
            Files.createDirectories(root.resolve("libs"))
            Files.writeString(root.resolve("src/main/kotlin/game/FakeGame.kt"), "package game\n")
            Files.writeString(root.resolve("assets/game/sprites.png"), "png")
            Files.writeString(root.resolve("libs/konsole_runner.jar"), "")
            Files.writeString(
                root.resolve(".kproject"),
                "project.format.version=2\n",
            )

            assertTrue(ProjectRepository.requiresMigration(root, "0.0.1"))
            Files.writeString(
                root.resolve(".kproject"),
                "project.format.version=3\nproject.release.version=0.0.1\n",
            )
            assertTrue(ProjectRepository.requiresMigration(root, "0.0.2"))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun migratesLegacyProjectsWithoutReplacingExistingAssets() {
        val root = Files.createTempDirectory("konsole-legacy-project")
        try {
            Files.writeString(root.resolve("build.gradle"), "")
            Files.writeString(root.resolve("settings.gradle"), "")
            Files.writeString(root.resolve("gradlew.bat"), "")
            Files.createDirectories(root.resolve("src/main/kotlin/game"))
            Files.createDirectories(root.resolve("assets/game"))
            Files.createDirectories(root.resolve("libs"))
            Files.writeString(root.resolve("src/main/kotlin/game/FakeGame.kt"), "package game\n")
            Files.writeString(root.resolve("assets/game/sprites.png"), "png")
            Files.writeString(root.resolve("libs/konsole_runner.jar"), "")
            Files.writeString(root.resolve("assets/game/konsole.properties"), "screen.width=80\ncustom=value\n")
            Files.writeString(root.resolve("assets/game/palette.txt"), "CUSTOM=123456FF\n")
            Files.writeString(root.resolve(".konsole-project"), "project.format.version=1\n")

            assertFailsWith<IllegalArgumentException> {
                ProjectRepository.openProject(root)
            }
            val engineLibrary = root.resolve("current-engine.jar")
            Files.writeString(engineLibrary, "current engine")
            val repository = ProjectRepository.openProject(
                root,
                migrateLegacy = true,
                bundledEngineLibrary = engineLibrary,
            )

            val properties = Properties().apply {
                Files.newInputStream(repository.propertiesPath).use(::load)
            }
            assertEquals("80", properties.getProperty("screen.width"))
            assertEquals("value", properties.getProperty("custom"))
            assertEquals("10", properties.getProperty("tilemap.width"))
            assertEquals("8", properties.getProperty("tilemap.height"))
            assertEquals("8", properties.getProperty("tilemap.tile.width"))
            assertEquals("8", properties.getProperty("tilemap.tile.height"))
            assertEquals("CUSTOM=123456FF\n", Files.readString(repository.palettePath))
            assertTrue(TileMapFormat.parse(Files.readString(repository.tileMapPath)).tiles().all {
                it == TileMap.EMPTY
            })
            assertTrue(TileFlagsFormat.parse(Files.readString(repository.tileFlagsPath)).names.isEmpty())
            assertEquals(
                "project.format.version=3\nproject.release.version=0.0.1\n",
                Files.readString(root.resolve(".kproject")),
            )
            assertEquals("current engine", Files.readString(root.resolve("libs/konsole_runner.jar")))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun migrationForwardsTheLiveTileMapToCompileAndRun() {
        val root = Files.createTempDirectory("konsole-tilemap-forwarding")
        try {
            Files.writeString(
                root.resolve("build.gradle"),
                """
                apply plugin: 'application'
                tasks.named('run') {
                    def stagedSpritesheet = System.getenv('KONSOLE_SPRITESHEET')
                    if (stagedSpritesheet) systemProperty 'konsole.spritesheet', stagedSpritesheet
                }
                """.trimIndent() + "\n",
            )
            Files.writeString(root.resolve("settings.gradle"), "")
            Files.writeString(root.resolve("gradlew.bat"), "")
            Files.createDirectories(root.resolve("src/main/kotlin/game"))
            Files.createDirectories(root.resolve("assets/game"))
            Files.createDirectories(root.resolve("libs"))
            Files.writeString(root.resolve("src/main/kotlin/game/FakeGame.kt"), "package game\n")
            Files.writeString(root.resolve("assets/game/sprites.png"), "png")
            Files.writeString(root.resolve("libs/konsole_runner.jar"), "")
            Files.writeString(
                root.resolve(".kproject"),
                "project.format.version=2\nproject.release.version=0.0.1\n",
            )

            assertTrue(ProjectRepository.requiresMigration(root, "0.0.1"))

            val engineLibrary = root.resolve("current-engine.jar")
            Files.writeString(engineLibrary, "current engine")
            ProjectRepository.openProject(
                root,
                migrateLegacy = true,
                bundledEngineLibrary = engineLibrary,
                currentReleaseVersion = "0.0.1",
            )

            val buildScript = Files.readString(root.resolve("build.gradle"))
            assertTrue(buildScript.contains("def stagedTileMap = System.getenv('KONSOLE_TILEMAP')"))
            assertTrue(buildScript.contains("systemProperty 'konsole.tilemap', stagedTileMap"))
            assertEquals(
                "project.format.version=3\nproject.release.version=0.0.1\n",
                Files.readString(root.resolve(".kproject")),
            )
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun forceUpdatesProjectsEvenWhenMetadataMatchesTheCurrentRelease() {
        val root = Files.createTempDirectory("konsole-force-update")
        try {
            Files.writeString(
                root.resolve("build.gradle"),
                """
                apply plugin: 'application'
                tasks.named('run') {
                    def stagedSpritesheet = System.getenv('KONSOLE_SPRITESHEET')
                    if (stagedSpritesheet) systemProperty 'konsole.spritesheet', stagedSpritesheet
                }
                """.trimIndent() + "\n",
            )
            Files.writeString(root.resolve("settings.gradle"), "")
            Files.writeString(root.resolve("gradlew.bat"), "")
            Files.createDirectories(root.resolve("src/main/kotlin/game"))
            Files.createDirectories(root.resolve("assets/game"))
            Files.createDirectories(root.resolve("libs"))
            val source = "package game\n\nfun main() = println(\"custom game\")\n"
            Files.writeString(root.resolve("src/main/kotlin/game/FakeGame.kt"), source)
            Files.writeString(root.resolve("assets/game/sprites.png"), "custom-sheet")
            Files.writeString(root.resolve("libs/konsole_runner.jar"), "stale engine")
            Files.writeString(
                root.resolve("assets/game/konsole.properties"),
                "screen.width=80\nscreen.height=48\ntilemap.width=10\ntilemap.height=6\n" +
                    "tilemap.tile.width=8\ntilemap.tile.height=8\ncustom.key=keep\n",
            )
            Files.writeString(root.resolve("assets/game/palette.txt"), "CUSTOM=123456FF\n")
            val tileFlags = TileFlagsFormat.format(TileFlagData(listOf("SOLID"), mapOf(1 to setOf("SOLID"))))
            Files.writeString(root.resolve("assets/game/tileflags.txt"), tileFlags)
            Files.writeString(
                root.resolve("assets/game/tilemap.txt"),
                TileMapFormat.format(TileMap(10, 6, IntArray(60) { it })),
            )
            Files.writeString(
                root.resolve(".kproject"),
                "project.format.version=3\nproject.release.version=0.0.1\n",
            )
            assertFalse(ProjectRepository.requiresMigration(root, "0.0.1"))
            val engineLibrary = root.resolve("current-engine.jar")
            Files.writeString(engineLibrary, "current engine")

            val repository = ProjectRepository.openProject(
                root,
                bundledEngineLibrary = engineLibrary,
                currentReleaseVersion = "0.0.1",
                forceUpdate = true,
            )

            assertEquals(root, repository.root)
            assertEquals("current engine", Files.readString(root.resolve("libs/konsole_runner.jar")))
            assertEquals(
                "project.format.version=3\nproject.release.version=0.0.1\n",
                Files.readString(root.resolve(".kproject")),
            )
            assertTrue(Files.readString(root.resolve("build.gradle")).contains("KONSOLE_TILEMAP"))
            assertEquals(source, Files.readString(root.resolve("src/main/kotlin/game/FakeGame.kt")))
            assertEquals("custom-sheet", Files.readString(root.resolve("assets/game/sprites.png")))
            assertEquals("CUSTOM=123456FF\n", Files.readString(root.resolve("assets/game/palette.txt")))
            assertEquals(tileFlags, Files.readString(root.resolve("assets/game/tileflags.txt")))
            val properties = Properties().apply {
                Files.newInputStream(root.resolve("assets/game/konsole.properties")).use(::load)
            }
            assertEquals("keep", properties.getProperty("custom.key"))
            assertEquals("80", properties.getProperty("screen.width"))
            assertEquals("48", properties.getProperty("screen.height"))
            assertEquals("10", properties.getProperty("tilemap.width"))
            assertEquals("6", properties.getProperty("tilemap.height"))
            val map = TileMapFormat.parse(Files.readString(root.resolve("assets/game/tilemap.txt")))
            assertEquals(10, map.width)
            assertEquals(6, map.height)
            assertEquals((0 until 60).toList(), map.tiles().toList())
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun updatesLegacyProjectsWithNonCompilingGameCodeWithoutBuilding() {
        val root = Files.createTempDirectory("konsole-broken-source-update")
        try {
            Files.writeString(root.resolve("build.gradle"), "")
            Files.writeString(root.resolve("settings.gradle"), "")
            Files.writeString(root.resolve("gradlew.bat"), "")
            Files.createDirectories(root.resolve("src/main/kotlin/game"))
            Files.createDirectories(root.resolve("assets/game"))
            Files.createDirectories(root.resolve("libs"))
            val source = "package game\n\nimport konsole.RemovedGraphicsApi\n\nfun main( = broken\n"
            Files.writeString(root.resolve("src/main/kotlin/game/FakeGame.kt"), source)
            Files.writeString(root.resolve("assets/game/sprites.png"), "png")
            Files.writeString(root.resolve("libs/konsole_runner.jar"), "stale engine")
            Files.writeString(
                root.resolve(".kproject"),
                "project.format.version=2\nproject.release.version=0.0.1\n",
            )
            val engineLibrary = root.resolve("current-engine.jar")
            Files.writeString(engineLibrary, "current engine")

            assertTrue(ProjectRepository.requiresMigration(root, "0.0.1"))
            val repository = ProjectRepository.openProject(
                root,
                migrateLegacy = true,
                bundledEngineLibrary = engineLibrary,
                currentReleaseVersion = "0.0.1",
            )

            assertEquals(root, repository.root)
            assertEquals(source, Files.readString(root.resolve("src/main/kotlin/game/FakeGame.kt")))
            assertEquals("current engine", Files.readString(root.resolve("libs/konsole_runner.jar")))
            assertTrue(Files.isRegularFile(root.resolve("assets/game/palette.txt")))
            assertTrue(Files.isRegularFile(root.resolve("assets/game/tilemap.txt")))
            assertTrue(Files.isRegularFile(root.resolve("assets/game/tileflags.txt")))
            assertEquals(
                "project.format.version=3\nproject.release.version=0.0.1\n",
                Files.readString(root.resolve(".kproject")),
            )
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun refusesToOpenProjectsFromANewerFormatVersion() {
        val root = Files.createTempDirectory("konsole-newer-project")
        try {
            Files.writeString(root.resolve("build.gradle"), "")
            Files.writeString(root.resolve("settings.gradle"), "")
            Files.writeString(root.resolve("gradlew.bat"), "")
            Files.createDirectories(root.resolve("src/main/kotlin/game"))
            Files.createDirectories(root.resolve("assets/game"))
            Files.createDirectories(root.resolve("libs"))
            Files.writeString(root.resolve("src/main/kotlin/game/FakeGame.kt"), "package game\n")
            Files.writeString(root.resolve("assets/game/sprites.png"), "png")
            Files.writeString(root.resolve("libs/konsole_runner.jar"), "")
            Files.writeString(
                root.resolve(".kproject"),
                "project.format.version=4\nproject.release.version=0.0.1\n",
            )

            val error = assertFailsWith<IllegalArgumentException> {
                ProjectRepository.openProject(root)
            }

            assertTrue(error.message.orEmpty().contains("newer than this IDE supports"))
            val engineLibrary = root.resolve("current-engine.jar")
            Files.writeString(engineLibrary, "current engine")
            assertFailsWith<IllegalArgumentException> {
                ProjectRepository.openProject(
                    root,
                    bundledEngineLibrary = engineLibrary,
                    forceUpdate = true,
                )
            }
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun rejectsInvalidProjectCreationSettingsAndExistingDestination() {
        val projects = Files.createTempDirectory("konsole-project-validation")
        val template = Files.createTempDirectory("konsole-project-template-validation")
        try {
            assertFailsWith<IllegalArgumentException> {
                ProjectRepository.createProject(
                    projects, "Nope", template, 0, 64, 128, 128, listOf(PaletteEntry("BLACK", 0x000000FF)),
                )
            }
            assertFailsWith<IllegalArgumentException> {
                ProjectRepository.createProject(
                    projects, "Nope", template, 64, 64, 129, 128, listOf(PaletteEntry("BLACK", 0x000000FF)),
                )
            }

            val target = projects.resolve("Existing")
            Files.createDirectory(target)
            assertFailsWith<java.nio.file.FileAlreadyExistsException> {
                ProjectRepository.createProject(
                    projects, "Existing", template, 64, 64, 128, 128, listOf(PaletteEntry("BLACK", 0x000000FF)),
                )
            }
            assertTrue(Files.isDirectory(target))
        } finally {
            projects.toFile().deleteRecursively()
            template.toFile().deleteRecursively()
        }
    }

    @Test
    fun reportsIncompleteTemplatesWithoutLeavingAPartialProject() {
        val projects = Files.createTempDirectory("konsole-incomplete-template-projects")
        val template = Files.createTempDirectory("konsole-incomplete-template")
        try {
            Files.writeString(template.resolve("build.gradle"), "")
            Files.writeString(template.resolve("settings.gradle"), "")

            val error = assertFailsWith<IllegalArgumentException> {
                ProjectRepository.createProject(
                    projects, "Game", template, 64, 64, 128, 128,
                    listOf(PaletteEntry("BLACK", 0x000000FF)),
                )
            }

            assertTrue(error.message.orEmpty().contains("is incomplete"))
            assertTrue(error.message.orEmpty().contains("Gradle wrapper"))
            assertTrue(error.message.orEmpty().contains("stageBundledProject"))
            assertFalse(Files.exists(projects.resolve("Game")))
        } finally {
            projects.toFile().deleteRecursively()
            template.toFile().deleteRecursively()
        }
    }

    @Test
    fun validatesJarBasedProjectsAndReportsMissingRequirements() {
        val root = Files.createTempDirectory("konsole-valid-project")
        try {
            Files.writeString(root.resolve("build.gradle"), "")
            Files.writeString(root.resolve("settings.gradle"), "")
            Files.writeString(root.resolve("gradlew.bat"), "")
            Files.createDirectories(root.resolve("src/main/kotlin/game"))
            Files.createDirectories(root.resolve("assets/game"))
            Files.createDirectories(root.resolve("libs"))
            Files.writeString(root.resolve("src/main/kotlin/game/FakeGame.kt"), "package game\n")
            Files.writeString(root.resolve("assets/game/sprites.png"), "png")
            Files.writeString(root.resolve("libs/konsole_runner.jar"), "")

            assertNull(ProjectRepository.validateProjectRoot(root))
            val engineLibrary = root.resolve("current-engine.jar")
            Files.writeString(engineLibrary, "current engine")
            assertEquals(
                root,
                ProjectRepository.openProject(
                    root,
                    migrateLegacy = true,
                    bundledEngineLibrary = engineLibrary,
                ).root,
            )

            Files.delete(root.resolve("assets/game/sprites.png"))
            assertEquals(
                "Missing required spritesheet: assets/game/sprites.png",
                ProjectRepository.validateProjectRoot(root),
            )
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun rejectsTheRepositoryWorkspaceAsAGameProject() {
        val root = Files.createTempDirectory("konsole-source-project")
        try {
            Files.writeString(root.resolve("build.gradle"), "")
            Files.writeString(root.resolve("settings.gradle"), "")
            Files.writeString(root.resolve("gradlew"), "")
            Files.createDirectories(root.resolve("modules/core-api"))
            Files.createDirectories(root.resolve("modules/konsole-runner"))
            Files.createDirectories(root.resolve("modules/compose-ide"))
            assertEquals(
                "Missing required game source: src/main/kotlin/game/FakeGame.kt",
                ProjectRepository.validateProjectRoot(root),
            )

            Files.delete(root.resolve("build.gradle"))
            assertEquals(
                "Missing required Gradle file: build.gradle or build.gradle.kts",
                ProjectRepository.validateProjectRoot(root),
            )
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun explainsMissingProjectEntryPoint() {
        val root = Files.createTempDirectory("konsole-incomplete-project")
        try {
            assertNotNull(ProjectRepository.validateProjectRoot(root))
            assertFailsWith<IllegalArgumentException> {
                ProjectRepository.openProject(root)
            }
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun listsKotlinSourcesAndReadOnlyTextFilesFromTheGameTree() {
        val root = Files.createTempDirectory("konsole-project")
        try {
            val gameSource = root.resolve("src/main/kotlin/game")
            Files.createDirectories(gameSource)
            Files.createDirectories(root.resolve("src/main/kotlin/game/entities"))
            Files.createDirectories(root.resolve("src/main/resources"))
            Files.createDirectories(root.resolve("assets/game"))
            Files.createDirectories(root.resolve("libs"))
            Files.writeString(gameSource.resolve("FakeGame.kt"), "package game\n")
            Files.writeString(root.resolve("src/main/kotlin/game/entities/Player.kt"), "package game.entities\n")
            Files.writeString(gameSource.resolve("notes.txt"), "read-only notes\n")
            Files.writeString(root.resolve("src/main/resources/Secret.kt"), "not source")
            Files.writeString(root.resolve("Outside.kt"), "not part of source root")
            Files.writeString(root.resolve("assets/game/sprites.png"), "")
            Files.writeString(root.resolve("libs/konsole.jar"), "")
            Files.writeString(root.resolve("libs/notes.txt"), "not shown")

            val repository = ProjectRepository.fromRoot(root)
            assertEquals(
                listOf(
                    "src/main/kotlin/game/FakeGame.kt",
                    "src/main/kotlin/game/entities/Player.kt",
                    "src/main/kotlin/game/notes.txt",
                ),
                repository.sourceFiles(),
            )
            assertEquals("read-only notes\n", repository.readSource("src/main/kotlin/game/notes.txt"))
            assertFailsWith<IllegalArgumentException> {
                repository.saveSource("src/main/kotlin/game/notes.txt", "changed")
            }

            val newFile = repository.createSourceFile("World.kt")
            assertEquals("src/main/kotlin/game/World.kt", newFile)
            assertEquals("package game\n\n", repository.readSource(newFile))

            val treePaths = repository.projectTree().flatMap(::flattenTreePaths)
            assertTrue("src/main/kotlin/game/entities/Player.kt" in treePaths)
            assertTrue("src/main/kotlin/game/notes.txt" in treePaths)
            assertTrue("src/main/kotlin/game/World.kt" in treePaths)
            assertFalse("assets/game/sprites.png" in treePaths)
            assertFalse("libs/konsole.jar" in treePaths)
            assertFalse("libs/notes.txt" in treePaths)
            assertFalse("Outside.kt" in treePaths)
            assertFalse("src/main/resources/Secret.kt" in treePaths)
            assertEquals(
                listOf("assets/game/sprites.png"),
                repository.projectAssets().map { it.path },
            )
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun rejectsInvalidNamesAndPathsOutsideKotlinSourceRoot() {
        val root = Files.createTempDirectory("konsole-project-boundary")
        try {
            val gameSource = root.resolve("src/main/kotlin/game")
            Files.createDirectories(gameSource)
            Files.createDirectories(root.resolve("libs"))
            Files.writeString(gameSource.resolve("FakeGame.kt"), "package game\n")

            val repository = ProjectRepository.fromRoot(root)
            assertFailsWith<IllegalArgumentException> {
                repository.createSourceFile("../Escape.kt")
            }
            assertFailsWith<IllegalArgumentException> {
                repository.readSource("build.gradle")
            }
            assertFalse(Files.exists(root.resolve("Escape.kt")))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun renamesAndDeletesGameSourcesAndFoldersButProtectsEntryPoint() {
        val root = Files.createTempDirectory("konsole-project-actions")
        try {
            val gameSource = root.resolve("src/main/kotlin/game")
            val nestedFolder = gameSource.resolve("entities")
            Files.createDirectories(nestedFolder)
            Files.createDirectories(root.resolve("libs"))
            Files.writeString(gameSource.resolve("FakeGame.kt"), "package game\n")
            Files.writeString(gameSource.resolve("Player.kt"), "package game\n")
            Files.writeString(nestedFolder.resolve("Enemy.kt"), "package game\n")

            val repository = ProjectRepository.fromRoot(root)
            assertFailsWith<IllegalArgumentException> {
                repository.renameSourceEntry("src/main/kotlin/game/FakeGame.kt", "Main.kt")
            }
            assertFailsWith<IllegalArgumentException> {
                repository.deleteSourceEntry("src/main/kotlin/game")
            }

            val renamedFile = repository.renameSourceEntry(
                "src/main/kotlin/game/Player.kt",
                "Hero.kt",
            )
            assertEquals("src/main/kotlin/game/Hero.kt", renamedFile)
            val renamedFolder = repository.renameSourceEntry(
                "src/main/kotlin/game/entities",
                "actors",
            )
            assertEquals("src/main/kotlin/game/actors", renamedFolder)
            assertTrue(Files.exists(root.resolve("$renamedFolder/Enemy.kt")))

            repository.deleteSourceEntry(renamedFolder)
            repository.deleteSourceEntry(renamedFile)
            assertFalse(Files.exists(root.resolve(renamedFolder)))
            assertFalse(Files.exists(root.resolve(renamedFile)))
            assertTrue(Files.exists(gameSource.resolve("FakeGame.kt")))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun usesTheBundledGameLayoutForSourceAndAssets() {
        val root = Files.createTempDirectory("konsole-game-project")
        try {
            val gameSource = root.resolve("src/main/kotlin/game")
            val gameAssets = root.resolve("assets/game")
            Files.createDirectories(gameSource)
            Files.createDirectories(gameAssets)
            Files.writeString(gameSource.resolve("FakeGame.kt"), "package game\n")
            Files.writeString(gameAssets.resolve("sprites.png"), "")
            Files.writeString(gameAssets.resolve("palette.txt"), "")

            val repository = ProjectRepository.fromRoot(root)
            assertEquals(
                listOf("src/main/kotlin/game/FakeGame.kt"),
                repository.sourceFiles(),
            )
            val treePaths = repository.projectTree().flatMap(::flattenTreePaths)
            assertEquals(listOf("src/main/kotlin/game/FakeGame.kt"), treePaths)
            val assetPaths = repository.projectAssets().map { it.path }
            assertTrue("assets/game/sprites.png" in assetPaths)
            assertTrue("assets/game/palette.txt" in assetPaths)
            assertFalse("assets/game/sprites.png" in treePaths)
            assertFalse("assets/game/palette.txt" in treePaths)
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun readsAndWritesProjectSettings() {
        val root = Files.createTempDirectory("konsole-project-settings")
        try {
            val gameAssets = root.resolve("assets/game")
            Files.createDirectories(root.resolve("src/main/kotlin/game"))
            Files.createDirectories(gameAssets)
            Files.writeString(root.resolve("src/main/kotlin/game/FakeGame.kt"), "package game\n")
            Files.writeString(gameAssets.resolve("sprites.png"), "")
            Files.writeString(
                gameAssets.resolve("konsole.properties"),
                "screen.width=320\nscreen.height=180\nversion=1.0.0\n",
            )

            val repository = ProjectRepository.fromRoot(root)
            assertEquals(
                ide.compose.domain.ProjectSettings(
                    screenWidth = 320,
                    screenHeight = 180,
                    mapWidth = 40,
                    mapHeight = 23,
                ),
                repository.readSettings(),
            )

            repository.saveSettings(
                ide.compose.domain.ProjectSettings(screenWidth = 160, screenHeight = 144),
            )
            val properties = Properties()
            Files.newInputStream(gameAssets.resolve("konsole.properties")).use(properties::load)
            assertEquals("160", properties.getProperty("screen.width"))
            assertEquals("144", properties.getProperty("screen.height"))
            assertEquals("20", properties.getProperty("tilemap.width"))
            assertEquals("18", properties.getProperty("tilemap.height"))
            assertEquals("8", properties.getProperty("tilemap.tile.width"))
            assertEquals("8", properties.getProperty("tilemap.tile.height"))
            assertEquals("1.0.0", properties.getProperty("version"))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun editingMapDimensionsInProjectPropertiesResizesTheMap() {
        val root = Files.createTempDirectory("konsole-project-properties-map-size")
        try {
            val gameAssets = root.resolve("assets/game")
            Files.createDirectories(root.resolve("src/main/kotlin/game"))
            Files.createDirectories(gameAssets)
            Files.writeString(root.resolve("src/main/kotlin/game/FakeGame.kt"), "package game\n")
            Files.writeString(gameAssets.resolve("sprites.png"), "")
            Files.writeString(
                gameAssets.resolve("konsole.properties"),
                "# game config\nscreen.width=64\nscreen.height=64\nmap.width=2\nmap.height=2\nversion=1.0.0\n",
            )
            val originalMap = TileMap(2, 2, intArrayOf(7, 8, 9, 10))
            Files.writeString(gameAssets.resolve("tilemap.txt"), TileMapFormat.format(originalMap))

            val repository = ProjectRepository.fromRoot(root)
            val updated = repository.saveProjectProperties(
                "# keep comments\nscreen.width=64\nscreen.height=64\nmap.width=3\nmap.height=1\nversion=1.0.0\n",
            )

            assertEquals(3, updated.mapWidth)
            assertEquals(1, updated.mapHeight)
            assertEquals(
                "# keep comments\nscreen.width=64\nscreen.height=64\nmap.width=3\nmap.height=1\nversion=1.0.0\n",
                Files.readString(repository.propertiesPath),
            )
            val resized = TileMapFormat.parse(Files.readString(repository.tileMapPath))
            assertEquals(3, resized.width)
            assertEquals(1, resized.height)
            assertEquals(listOf(7, 8, TileMap.EMPTY), resized.tiles().toList())
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun rejectsInvalidMapDimensionsInProjectPropertiesWithoutSaving() {
        val root = Files.createTempDirectory("konsole-project-invalid-properties-map-size")
        try {
            val gameAssets = root.resolve("assets/game")
            Files.createDirectories(root.resolve("src/main/kotlin/game"))
            Files.createDirectories(gameAssets)
            Files.writeString(root.resolve("src/main/kotlin/game/FakeGame.kt"), "package game\n")
            Files.writeString(gameAssets.resolve("sprites.png"), "")
            val originalProperties = "map.width=2\nmap.height=2\n"
            Files.writeString(gameAssets.resolve("konsole.properties"), originalProperties)
            val originalMap = TileMap(2, 2, intArrayOf(7, 8, 9, 10))
            Files.writeString(gameAssets.resolve("tilemap.txt"), TileMapFormat.format(originalMap))

            val repository = ProjectRepository.fromRoot(root)
            assertFailsWith<IllegalArgumentException> {
                repository.saveProjectProperties("map.width=5000\nmap.height=1\n")
            }

            assertEquals(originalProperties, Files.readString(repository.propertiesPath))
            assertEquals(originalMap.tiles().toList(), TileMapFormat.parse(
                Files.readString(repository.tileMapPath),
            ).tiles().toList())
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    @Test
    fun exposesPaletteAsReadOnlyTextAndPropertiesAsEditableText() {
        val root = Files.createTempDirectory("konsole-text-assets")
        try {
            val gameSource = root.resolve("src/main/kotlin/game")
            val gameAssets = root.resolve("assets/game")
            Files.createDirectories(gameSource)
            Files.createDirectories(gameAssets)
            Files.writeString(gameSource.resolve("FakeGame.kt"), "package game\n")
            Files.writeString(gameAssets.resolve("sprites.png"), "")
            Files.writeString(gameAssets.resolve("palette.txt"), "BACKGROUND=000000FF\n")
            Files.writeString(gameAssets.resolve("konsole.properties"), "screen.width=64\n")

            val repository = ProjectRepository.fromRoot(root)
            val palettePath = repository.textAssetPath(
                ide.compose.domain.ProjectAssetKind.PALETTE,
            )
            val propertiesPath = repository.textAssetPath(
                ide.compose.domain.ProjectAssetKind.PROPERTIES,
            )
            assertEquals("BACKGROUND=000000FF\n", repository.readTextAsset(
                ide.compose.domain.ProjectAssetKind.PALETTE,
            ))
            assertEquals("screen.width=64\n", repository.readTextAsset(
                ide.compose.domain.ProjectAssetKind.PROPERTIES,
            ))

            val updatedProperties = "screen.width=320\nscreen.height=180\n"
            repository.saveEditorDocument(propertiesPath, updatedProperties)
            assertEquals(updatedProperties, Files.readString(root.resolve(propertiesPath)))
            assertFailsWith<IllegalArgumentException> {
                repository.saveEditorDocument(palettePath, "BACKGROUND=FFFFFFFF\n")
            }
            assertEquals("BACKGROUND=000000FF\n", Files.readString(root.resolve(palettePath)))
        } finally {
            root.toFile().deleteRecursively()
        }
    }

    private fun flattenTreePaths(
        node: ide.compose.domain.ProjectTreeNode,
    ): List<String> = listOf(node.path) + node.children.flatMap(::flattenTreePaths)
}
