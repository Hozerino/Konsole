package ide.compose.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ApiDocumentationTest {
    @Test
    fun generatesEntriesFromAnnotatedApiTypesAndMembers() {
        val entries = ApiDocumentation.entries()

        assertTrue(entries.any { it.category == "Game" && it.signature == "interface Game" })
        assertTrue(entries.any { it.category == "Graphics" && it.name == "dot" })
        assertTrue(entries.any {
            it.category == "Graphics" &&
                it.signature == "fun circle(cx: Int, cy: Int, radius: Float, color: String): Unit"
        })
        assertTrue(entries.any {
            it.category == "Graphics" &&
                it.signature.contains("width: Int = ...")
        })
        assertTrue(entries.any { it.category == "Input" && it.name == "isPressed" })
        assertTrue(entries.any { it.category == "Input" && it.name == "Button.A" })
        assertTrue(entries.any { it.category == "Colors" && it.name == "TRANSPARENT" })
        assertTrue(entries.any { it.category == "Colors" && it.name == "rgba" })
        assertTrue(entries.any { it.category == "Framebuffer" && it.name == "setPixel" })
        assertTrue(entries.any { it.category == "SpriteSheet" && it.name == "drawTile" })
    }

    @Test
    fun generatedEntriesIncludeDocumentationAndExamples() {
        val dot = ApiDocumentation.entries().firstOrNull { it.category == "Graphics" && it.name == "dot" }

        assertNotNull(dot)
        assertEquals("Sets one pixel to a project palette color.", dot.description)
        assertEquals("graphics.dot(10, 12, \"WHITE\")", dot.example)
        assertEquals("fun dot(x: Int, y: Int, color: String): Unit", dot.signature)
        assertFalse(dot.signature.isBlank())
    }

    @Test
    fun discoversTypesAndMembersFromAnnotationsForCompletions() {
        assertTrue(ApiDocumentation.hasType("Graphics"))
        assertTrue(ApiDocumentation.membersForType("Graphics").any { it.name == "cls" })
        assertTrue(ApiDocumentation.membersForType("Graphics").any { it.name == "framebuffer" })
        assertEquals("Framebuffer", ApiDocumentation.memberType("Graphics", "framebuffer"))
        assertEquals("Int", ApiDocumentation.memberType("Framebuffer", "width"))
        assertTrue(ApiDocumentation.membersForType("Button").any { it.name == "A" })
    }
}
