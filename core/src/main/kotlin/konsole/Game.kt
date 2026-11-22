package konsole

/**
 * A game running on the fantasy console.
 *
 * [update] is called at a fixed rate and should only change game state.
 * [draw] is called once per rendered frame and should only write pixels through
 * [Graphics].
 */
interface Game {
    fun initialize(graphics: Graphics)

    fun update(input: Input)

    fun draw(graphics: Graphics)
}
