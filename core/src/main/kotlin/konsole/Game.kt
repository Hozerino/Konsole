package konsole

/**
 * A game running on the fantasy console.
 *
 * [update] is called at a fixed rate and should only change game state.
 * [draw] is called once per rendered frame and should only write pixels through
 * [Graphics].
 */
@ApiDoc(
    category = "Game",
    description = "Implement this interface to define a game. The runner initializes it, updates it at a fixed rate, and renders each frame.",
    example = "class MyGame : Game {\n    override fun initialize(graphics: Graphics) {}\n    override fun update(input: Input) {}\n    override fun draw(graphics: Graphics) {}\n}",
)
interface Game {
    @ApiDoc(
        description = "Called once before the game starts updating.",
        example = "override fun initialize(graphics: Graphics) { graphics.cls(Colors.BLACK) }",
    )
    fun initialize(graphics: Graphics)

    @ApiDoc(
        description = "Called at a fixed rate to update game state from the current input snapshot.",
        example = "if (input.isPressed(Button.A)) player.jump()",
    )
    fun update(input: Input)

    @ApiDoc(
        description = "Called once per rendered frame. Draw the current game state through Graphics.",
        example = "graphics.dot(player.x, player.y, Colors.WHITE)",
    )
    fun draw(graphics: Graphics)
}
