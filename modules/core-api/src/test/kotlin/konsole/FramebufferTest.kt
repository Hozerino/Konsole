package konsole

import java.nio.IntBuffer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FramebufferTest {
    init {
        TestColors.installPalette()
    }

    @Test
    fun `clear fills every pixel`() {
        val framebuffer = Framebuffer(3, 2)
        framebuffer.clear("RED")

        for (y in 0 until 2) {
            for (x in 0 until 3) {
                assertEquals(TestColors.RED, framebuffer.getPixel(x, y))
            }
        }
    }

    @Test
    fun `setPixel clips outside the screen`() {
        val framebuffer = Framebuffer(2, 2)

        framebuffer.setPixel(-1, 0, "RED")
        framebuffer.setPixel(0, 2, "RED")

        assertEquals(Colors.TRANSPARENT, framebuffer.getPixel(0, 0))
        assertEquals(Colors.TRANSPARENT, framebuffer.getPixel(-1, 0))
    }

    @Test
    fun `revision only changes when a pixel changes`() {
        val framebuffer = Framebuffer(2, 2)
        val initial = framebuffer.revision

        framebuffer.setPixel(0, 0, "RED")
        assertTrue(framebuffer.revision > initial)

        val afterFirstChange = framebuffer.revision
        framebuffer.setPixel(0, 0, "RED")
        assertEquals(afterFirstChange, framebuffer.revision)
    }

    @Test
    fun `writeTo flips rows so the top row comes first`() {
        val framebuffer = Framebuffer(2, 2)
        framebuffer.setPixel(0, 0, "RED")   // bottom-left
        framebuffer.setPixel(0, 1, "GREEN") // top-left

        val target = IntBuffer.allocate(4)
        framebuffer.writeTo(target, flipVertically = true)
        target.position(0)

        assertEquals(TestColors.GREEN, target.get(0))
        assertEquals(Colors.TRANSPARENT, target.get(1))
        assertEquals(TestColors.RED, target.get(2))
        assertEquals(Colors.TRANSPARENT, target.get(3))
    }

    @Test
    fun `writeTo can keep the original row order`() {
        val framebuffer = Framebuffer(2, 2)
        framebuffer.setPixel(0, 0, "RED")
        framebuffer.setPixel(0, 1, "GREEN")

        val target = IntBuffer.allocate(4)
        framebuffer.writeTo(target, flipVertically = false)
        target.position(0)

        assertEquals(TestColors.RED, target.get(0))
        assertEquals(TestColors.GREEN, target.get(2))
    }
}
