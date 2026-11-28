package ide.compose.domain

enum class IdeScreen(val label: String) {
    CODE("Code"),
    SPRITESHEET("Spritesheet"),
    API("API"),
}

data class ApiEntry(
    val category: String,
    val name: String,
    val signature: String,
    val description: String,
    val example: String,
)

data class IdeUiState(
    val screen: IdeScreen = IdeScreen.CODE,
    val sourceFiles: List<String> = emptyList(),
    val openSourceFiles: List<SourceDocument> = emptyList(),
    val activeSourceFile: String = "",
    val projectTree: List<ProjectTreeNode> = emptyList(),
    val externalEditorEnabled: Boolean = false,
    val projectPath: String = "",
    val sourcePath: String = "",
    val spritesheetPath: String = "",
    val spritesheetError: String? = null,
    val status: String = "Loading project…",
    val output: String = "",
    val isBuilding: Boolean = false,
) {
    val activeSourceDocument: SourceDocument?
        get() = openSourceFiles.find { it.path == activeSourceFile }
    val source: String
        get() = activeSourceDocument?.content.orEmpty()
    val sourceLoaded: Boolean
        get() = activeSourceDocument != null
    val sourceDirty: Boolean
        get() = openSourceFiles.any(SourceDocument::isDirty)
}

data class SourceDocument(
    val path: String,
    val content: String,
    val isDirty: Boolean = false,
)

data class ProjectTreeNode(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val children: List<ProjectTreeNode> = emptyList(),
)

val apiEntries = listOf(
    ApiEntry(
        "Game", "Game", "interface Game",
        "Implement this interface to define the game lifecycle.",
        "class MyGame : Game {\n    override fun initialize(graphics: Graphics) {}\n    override fun update(input: Input) {}\n    override fun draw(graphics: Graphics) {}\n}",
    ),
    ApiEntry(
        "Game", "initialize", "fun initialize(graphics: Graphics)",
        "Called once before the game loop to prepare game state.",
        "override fun initialize(graphics: Graphics) {\n}",
    ),
    ApiEntry(
        "Game", "update", "fun update(input: Input)",
        "Called at a fixed 60 updates per second. Read input and update state here.",
        "override fun update(input: Input) {\n    if (input.isPressed(Button.A)) jump()\n}",
    ),
    ApiEntry(
        "Game", "draw", "fun draw(graphics: Graphics)",
        "Called every rendered frame. Draw the current game state through Graphics.",
        "override fun draw(graphics: Graphics) {\n    graphics.cls(Colors.BLACK)\n}",
    ),
    ApiEntry(
        "Graphics", "cls", "fun cls(color: Int)",
        "Fill the screen with a color. Colors are RGBA8888 integers.",
        "graphics.cls(Colors.BLACK)",
    ),
    ApiEntry(
        "Graphics", "dot", "fun dot(x: Int, y: Int, color: Int)",
        "Draw one pixel. Out-of-bounds pixels are clipped.",
        "graphics.dot(10, 12, Colors.WHITE)",
    ),
    ApiEntry(
        "Graphics", "sprTile", "fun sprTile(tileX, tileY, x, y, width = 1, height = 1)",
        "Draw one or more 8×8 tiles from the sprite sheet.",
        "graphics.sprTile(tileX = 0, tileY = 0, x = 20, y = 20)",
    ),
    ApiEntry(
        "Input", "Button", "enum class Button",
        "Console buttons: UP, DOWN, LEFT, RIGHT, A, and B.",
        "if (input.isPressed(Button.LEFT)) playerX--",
    ),
    ApiEntry(
        "Colors", "rgb", "fun rgb(red: Int, green: Int, blue: Int): Int",
        "Create an opaque RGBA8888 color. Each channel is clamped to 0..255.",
        "val sky = Colors.rgb(90, 160, 220)",
    ),
)
