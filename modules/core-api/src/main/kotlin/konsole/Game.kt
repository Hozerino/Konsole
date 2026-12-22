package konsole


@ApiDoc(
    category = "Game",
    description = "Implement this interface to define a game. The runner injects Graphics and Input through the constructor, then calls initialize, update at a fixed rate, and draw each frame.",
    example = "class MyGame(\n    private val graphics: Graphics,\n    private val input: Input,\n) : Game {\n    override fun initialize() {}\n    override fun update() {}\n    override fun draw() {}\n}",
)
interface Game {
    @ApiDoc(
        description = "Called once before the game starts updating. Use the injected Graphics and Input properties.",
        example = "override fun initialize() { graphics.cls(\"BACKGROUND\") }",
    )
    fun initialize()

    @ApiDoc(
        description = "Called at a fixed rate to update game state from the injected Input.",
        example = "override fun update() { if (input.isPressed(Button.A)) player.jump() }",
    )
    fun update()

    @ApiDoc(
        description = "Called once per rendered frame. Draw the current game state through the injected Graphics.",
        example = "override fun draw() { graphics.dot(player.x, player.y, \"WHITE\") }",
    )
    fun draw()
}
