package konsole

/** Abstract console buttons, independent of any physical keyboard or gamepad. */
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
fun interface Input {
    fun isPressed(button: Button): Boolean
}
