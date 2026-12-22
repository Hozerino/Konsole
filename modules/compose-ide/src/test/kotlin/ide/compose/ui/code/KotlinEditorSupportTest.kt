package ide.compose.ui.code

import ide.compose.ui.code.intellisense.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class KotlinEditorSupportTest {
    @Test
    fun acceptingAnApiFunctionCompletionAddsParenthesesAndPlacesTheCaretInside() {
        val source = "graphics."
        val method = kotlinCompletionItems(source, source.length).first { it.label == "cls" }

        val insertion = completionInsertion(source, source.length, source.length, method)

        assertEquals("graphics.cls()", insertion.text)
        assertEquals("graphics.cls(".length, insertion.cursor)
    }

    @Test
    fun acceptingAnApiFunctionCompletionReusesExistingParentheses() {
        val source = "graphics.()"
        val cursor = "graphics.".length
        val method = kotlinCompletionItems("graphics.", cursor).first { it.label == "cls" }

        val insertion = completionInsertion(source, cursor, cursor, method)

        assertEquals("graphics.cls()", insertion.text)
        assertEquals("graphics.cls(".length, insertion.cursor)
    }

    @Test
    fun nonApiFunctionCompletionsKeepTheirExistingInsertionBehavior() {
        val completion = KotlinCompletion(
            label = "update",
            kind = CompletionKind.FUNCTION,
            origin = CompletionOrigin.FILE,
        )

        val insertion = completionInsertion("up", 0, 2, completion)

        assertEquals("update", insertion.text)
        assertEquals("update".length, insertion.cursor)
    }

    @Test
    fun parameterInfoWaitsHalfASecond() {
        assertEquals(500L, PARAMETER_INFO_DELAY_MS)
    }

    @Test
    fun doesNotSuggestIdentifierAlreadyPresentAroundCursor() {
        val source = "input.isPressed"
        val cursor = source.indexOf("isPress") + "isPress".length

        val suggestions = kotlinCompletionItems(source, cursor).map { it.label }

        assertFalse("isPressed" in suggestions)
    }

    @Test
    fun suggestsIdentifierWhenCurrentTokenIsOnlyAPrefix() {
        val source = "input.isPress"

        val suggestions = kotlinCompletionItems(source, source.length).map { it.label }

        assertTrue("isPressed" in suggestions)
    }

    @Test
    fun onlyAllowsCompletionsWhenCursorHasWhitespaceOrLineEndAfterIt() {
        assertFalse(hasCompletionSpaceAfterCursor("isPressed", 7))
        assertTrue(hasCompletionSpaceAfterCursor("isPress ed", 7))
        assertTrue(hasCompletionSpaceAfterCursor("isPress", 7))
    }

    @Test
    fun handlesTheCaretOnAnEmptyTrailingLine() {
        val source = "package game\n\n"

        assertTrue(kotlinCompletionItems(source, source.length).isEmpty())
        assertNull(analyzeParameterInfo(source, source.length))
    }

    @Test
    fun suggestsAnnotatedApiMembersAfterDot() {
        val source = "graphics."
        val completions = kotlinCompletionItems(source, source.length)

        val cls = completions.firstOrNull { it.label == "cls" }
        assertTrue(cls != null)
        assertTrue(cls.description.contains("Clears the whole screen"))
        assertTrue(completions.any { it.label == "dot" })
        assertTrue(completions.any { it.label == "spr" })
        assertFalse(completions.any { it.label == "sprTile" })
        assertTrue(completions.any { it.label == "framebuffer" })
    }

    @Test
    fun resolvesChainedApiTypesAfterDot() {
        val source = "graphics.framebuffer."
        val completions = kotlinCompletionItems(source, source.length)
        val labels = completions.map(KotlinCompletion::label)

        assertTrue("setPixel" in labels)
        assertTrue("getPixel" in labels)
        assertTrue("width" in labels)
        assertTrue("height" in labels)
    }

    @Test
    fun suggestsObjectMembersAfterDot() {
        val colors = kotlinCompletionItems("Colors.", "Colors.".length)
            .map(KotlinCompletion::label)
        val buttons = kotlinCompletionItems("Button.", "Button.".length)
            .map(KotlinCompletion::label)

        assertTrue("TRANSPARENT" in colors)
        assertTrue("rgb" in colors)
        assertTrue("rgba" in colors)
        assertTrue("A" in buttons)
        assertTrue("B" in buttons)
    }

    @Test
    fun suggestsProjectPaletteAliasesInsideColorStrings() {
        val source = "graphics.cls(\"BA"
        val analysis = analyzeCompletions(
            source,
            source.length,
            paletteAliases = listOf("BACKGROUND", "PLAYER"),
        )

        assertTrue(analysis.items.any { it.label == "BACKGROUND" })
        assertFalse(analysis.items.any { it.label == "PLAYER" })
    }

    @Test
    fun suggestsProjectPaletteAliasesInAnEmptyColorString() {
        val source = "graphics.cls(\""
        val analysis = analyzeCompletions(
            source,
            source.length,
            paletteAliases = listOf("BACKGROUND", "PLAYER"),
        )

        assertTrue(analysis.items.any { it.label == "BACKGROUND" })
        assertTrue(analysis.items.any { it.label == "PLAYER" })
    }

    @Test
    fun resolvesParameterTypesFromTheCurrentFile() {
        val source = """
            class FakeGame : Game {
                override fun draw(graphics: Graphics) {
                    graphics.
                }
            }
        """.trimIndent()
        val cursor = source.indexOf("graphics.\n") + "graphics.".length
        val labels = kotlinCompletionItems(source, cursor).map(KotlinCompletion::label)

        assertTrue("cls" in labels)
        assertTrue("circle" in labels)
    }

    @Test
    fun suggestsMembersOfClassesDeclaredInTheCurrentFile() {
        val source = """
            class Player(var x: Int, var y: Int, var spriteTile: Int = 4) {
                fun jump() {}
            }
            val player = Player(0, 0)
            player.
        """.trimIndent()
        val labels = kotlinCompletionItems(source, source.length)
            .map(KotlinCompletion::label)

        assertTrue("x" in labels)
        assertTrue("y" in labels)
        assertTrue("spriteTile" in labels)
        assertTrue("jump" in labels)
    }

    @Test
    fun suggestsWordsDeclaredEarlierInTheFile() {
        val source = "private var maxX = 56\nmax"
        val completions = kotlinCompletionItems(source, source.length)

        assertTrue(completions.any { it.label == "maxX" })
    }

    @Test
    fun plainLinesSuggestVariableNamesButNotApiTypeNames() {
        val source = """
            fun draw(graphics: Graphics) {
                graphics.cls(Colors.BLACK)
                g
            }
        """.trimIndent()
        val cursor = source.indexOf("    g\n") + "    g".length
        val completions = kotlinCompletionItems(source, cursor)

        assertTrue(completions.any { it.label == "graphics" })
        assertFalse(completions.any { it.label == "Graphics" })
        assertFalse(completions.any { it.label == "cls" })
    }

    @Test
    fun doesNotSuggestApiTypesWhenNoVariableOfThatNameExists() {
        val source = "Graph"
        val completions = kotlinCompletionItems(source, source.length)

        assertFalse(completions.any { it.label == "Graphics" })
    }

    @Test
    fun marksFileWordsAndApiMembersWithDifferentOrigins() {
        val fileSource = "val position = 1\npos"
        val apiSource = "graphics."
        val fileCompletion = kotlinCompletionItems(fileSource, fileSource.length)
            .first { it.label == "position" }
        val apiCompletion = kotlinCompletionItems(apiSource, apiSource.length)
            .first { it.label == "cls" }

        assertEquals(CompletionOrigin.FILE, fileCompletion.origin)
        assertEquals(CompletionOrigin.API, apiCompletion.origin)
    }

    @Test
    fun unknownDotReceiversOnlyRepeatMembersAlreadyUsedAfterDots() {
        val source = "val unrelated = 1\nsomething.health\nfoo."
        val completions = kotlinCompletionItems(source, source.length)
        val labels = completions.map(KotlinCompletion::label)

        assertTrue("health" in labels)
        assertFalse("unrelated" in labels)
    }

    @Test
    fun infersReceiverTypeFromMembersUsedAfterIt() {
        val source = "mystery.cls(Colors.BLACK)\nmystery."
        val labels = kotlinCompletionItems(source, source.length)
            .map(KotlinCompletion::label)

        assertTrue("dot" in labels)
        assertTrue("framebuffer" in labels)
    }

    @Test
    fun reportsThatTheReceiverTypeCameFromItsDeclaration() {
        val source = "fun draw(graphics: Graphics) {\n    graphics.cls(Colors.BLACK)\n    graphics."
        val analysis = analyzeCompletions(source, source.length)

        assertEquals("Graphics", analysis.receiver?.typeName)
        assertEquals("its declared type", analysis.receiver?.reason)
    }

    @Test
    fun reportsThatTheReceiverTypeCameFromHowItIsUsed() {
        val source = "mystery.cls(Colors.BLACK)\nmystery."
        val analysis = analyzeCompletions(source, source.length)

        assertEquals("Graphics", analysis.receiver?.typeName)
        assertTrue(analysis.receiver?.reason.orEmpty().contains("members used after"))
    }

    @Test
    fun infersTheReceiverTypeFromAConstructorCall() {
        val source = "val buffer = Framebuffer()\nbuffer."
        val analysis = analyzeCompletions(source, source.length)

        assertEquals("Framebuffer", analysis.receiver?.typeName)
        assertTrue(analysis.items.any { it.label == "setPixel" })
    }

    @Test
    fun infersTheReceiverTypeFromACast() {
        val source = "val view = unknown as Graphics\nview."
        val analysis = analyzeCompletions(source, source.length)

        assertEquals("Graphics", analysis.receiver?.typeName)
        assertTrue(analysis.items.any { it.label == "cls" })
    }

    @Test
    fun prefersTheDeclaredTypeOverAUsageGuess() {
        val source = "fun draw(target: Input) {\n    target.cls(Colors.BLACK)\n    target."
        val analysis = analyzeCompletions(source, source.length)

        assertEquals("Input", analysis.receiver?.typeName)
        assertEquals("its declared type", analysis.receiver?.reason)
    }

    @Test
    fun doesNotSuggestWordsThatOnlyAppearAfterTheCursor() {
        val source = "l laterWord"
        val completions = kotlinCompletionItems(source, 1)

        assertFalse(completions.any { it.label == "laterWord" })
    }

    @Test
    fun showsApiParametersWhenTheCaretIsInsideACall() {
        val source = "graphics.spr("

        val info = analyzeParameterInfo(source, source.length)

        assertTrue(info != null)
        assertEquals("spr", info.callableName)
        assertEquals(0, info.activeIndex)
        assertEquals(
            listOf("x", "y", "tileX", "tileY", "widthTiles", "heightTiles", "flipX", "flipY"),
            info.parameters.map(ParameterHint::name),
        )
    }

    @Test
    fun tracksTheActiveArgumentAcrossCommas() {
        val source = "graphics.spr(0, 0, "

        val info = analyzeParameterInfo(source, source.length)

        assertTrue(info != null)
        assertEquals(2, info.activeIndex)
        assertEquals("tileX", info.parameters[info.activeIndex].name)
    }

    @Test
    fun ignoresCommasInsideStringLiterals() {
        val source = "graphics.line(1, 2, \"x,y\", "

        val info = analyzeParameterInfo(source, source.length)

        assertTrue(info != null)
        assertEquals(3, info.activeIndex)
        assertEquals("y1", info.parameters[info.activeIndex].name)
    }

    @Test
    fun showsParametersDeclaredInTheCurrentFile() {
        val source = """
            fun greet(name: String, times: Int) {
            }
            greet("hi", 
        """.trimIndent()

        val info = analyzeParameterInfo(source, source.length)

        assertTrue(info != null)
        assertEquals("greet", info.callableName)
        assertEquals(1, info.activeIndex)
        assertEquals(listOf("name", "times"), info.parameters.map(ParameterHint::name))
    }

    @Test
    fun showsPrimaryConstructorParametersForLocalClasses() {
        val source = """
            class Player(var x: Int, var y: Int)
            val p = Player(0, 
        """.trimIndent()

        val info = analyzeParameterInfo(source, source.length)

        assertTrue(info != null)
        assertEquals("Player", info.callableName)
        assertEquals(1, info.activeIndex)
        assertEquals("y", info.parameters[1].name)
    }

    @Test
    fun resolvesTheInnermostCall() {
        val source = "graphics.dot(Colors.rgba(1, 2, "

        val info = analyzeParameterInfo(source, source.length)

        assertTrue(info != null)
        assertEquals("rgba", info.callableName)
        assertEquals(2, info.activeIndex)
    }

    @Test
    fun fallsBackToCommonStdlibParameters() {
        val source = "listOf(1, "

        val info = analyzeParameterInfo(source, source.length)

        assertTrue(info != null)
        assertEquals("elements", info.parameters.first().name)
    }

    @Test
    fun doesNotShowParametersOutsideParentheses() {
        val source = "graphics.cls"

        assertNull(analyzeParameterInfo(source, source.length))
    }

    @Test
    fun ignoresControlFlowParentheses() {
        assertNull(analyzeParameterInfo("if (", 4))
        assertNull(analyzeParameterInfo("for (", 5))
    }

    @Test
    fun ignoresFunctionDeclarations() {
        assertNull(analyzeParameterInfo("fun draw(", "fun draw(".length))
    }

    @Test
    fun breakingALineKeepsTheCurrentIndentation() {
        val source = "fun example() {\n    val x = 10\n}"
        val caret = source.indexOf("\n}")

        val edit = insertEditorNewline(source, caret, caret)

        assertEquals("fun example() {\n    val x = 10\n    \n}", edit.text)
        assertEquals("fun example() {\n    val x = 10\n    ".length, edit.cursor)
    }

    @Test
    fun breakingALineAfterAnOpeningBraceAddsAnExtraFourSpaces() {
        val source = "fun example() {\n    if (ready) {\n    }\n}"
        val marker = "if (ready) {"
        val caret = source.indexOf(marker) + marker.length

        val edit = insertEditorNewline(source, caret, caret)

        assertEquals("fun example() {\n    if (ready) {\n        \n    }\n}", edit.text)
        assertEquals("fun example() {\n    if (ready) {\n        ".length, edit.cursor)
    }

    @Test
    fun breakingALineAfterABraceWithTrailingSpacesAddsTheExtraIndent() {
        val source = "if (ready) {   "

        val edit = insertEditorNewline(source, source.length, source.length)

        assertEquals("if (ready) {   \n    ", edit.text)
    }
}
