package konsole.runner.application

import konsole.Game
import konsole.Graphics
import konsole.Input

internal object GameFactory {
    fun create(
        entryPoint: String,
        classLoader: ClassLoader,
        graphics: Graphics,
        input: Input,
    ): Game {
        val type = Class.forName(entryPoint, true, classLoader)
        val constructor = try {
            type.getDeclaredConstructor(Graphics::class.java, Input::class.java)
        } catch (error: NoSuchMethodException) {
            throw IllegalArgumentException(
                "$entryPoint must declare a constructor with (Graphics, Input) parameters.",
                error,
            )
        }
        return constructor.newInstance(graphics, input) as? Game
            ?: throw IllegalArgumentException("$entryPoint does not implement konsole.Game")
    }
}
