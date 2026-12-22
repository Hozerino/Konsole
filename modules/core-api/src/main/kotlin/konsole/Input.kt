package konsole


@ApiDoc(category = "Input", description = "Console buttons that can be queried from an Input snapshot.")
enum class Button {
    UP,
    DOWN,
    LEFT,
    RIGHT,
    A,
    B,
}


@ApiDoc(
    category = "Input",
    description = "Read-only input state for the current game update.",
    example = "if (input.isPressed(Button.A)) player.jump()",
)
fun interface Input {
    @ApiDoc(
        description = "Returns whether the specified console button is held in the current update.",
        example = "if (input.isPressed(Button.RIGHT)) player.moveRight()",
    )
    fun isPressed(button: Button): Boolean
}
