package konsole

/** Abstract console buttons, independent of any physical keyboard or gamepad. */
@ApiDoc(category = "Input", description = "Console buttons that can be queried from an Input snapshot.")
enum class Button {
    UP,
    DOWN,
    LEFT,
    RIGHT,
    A,
    B,
}

/**
 * Read-only input snapshot for the current update.
 *
 * Platform modules implement this (for example with libGDX's keyboard state),
 * so game code never needs to reference a windowing library.
 */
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
