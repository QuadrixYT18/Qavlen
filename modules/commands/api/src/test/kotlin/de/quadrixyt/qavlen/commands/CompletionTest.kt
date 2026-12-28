package de.quadrixyt.qavlen.commands

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CompletionTest {
    private val dispatcher = CommandDispatcher().also { dispatcher ->
        dispatcher.completions.register("pets") { _, _, _ -> listOf("cat", "dog", "cow") }
    }
    private val source = TestSource()

    private fun paint() = command("paint") { root ->
        root.argument("color", ArgumentTypes.word()).completion("red|green|blue")
        root.argument("pet", ArgumentTypes.word()).completion("@pets")
        root.argument("count", ArgumentTypes.integer(1, 20)).completion("@range:1-5")
        root.executes { }
    }

    @Test
    fun `fixed lists and named completions replace the type suggestions`() {
        dispatcher.register(paint())
        assertEquals(listOf("red", "green", "blue"), dispatcher.suggest(source, "paint "))
        assertEquals(listOf("green"), dispatcher.suggest(source, "paint g"))
        assertEquals(listOf("cat", "cow"), dispatcher.suggest(source, "paint red c"))
        assertEquals(listOf("dog"), dispatcher.suggest(source, "paint red d"))
    }

    @Test
    fun `range completion lists numbers and is capped`() {
        dispatcher.register(paint())
        assertEquals(listOf("1", "2", "3", "4", "5"), dispatcher.suggest(source, "paint red cat "))
        assertEquals(listOf("2"), dispatcher.suggest(source, "paint red cat 2"))
        assertEquals(100, dispatcher.completions.complete("@range:1-100000", "", source).size)
    }

    @Test
    fun `built in completions exist on every dispatcher`() {
        val completions = dispatcher.completions
        assertTrue(listOf("nothing", "booleans", "range").all { it in completions.names })
        assertEquals(emptyList(), completions.complete("@nothing", "", source))
        assertEquals(listOf("true", "false"), completions.complete("@booleans", "", source))
        assertEquals(listOf("3", "4"), completions.complete("@range:3-4", "", source))
        assertEquals(emptyList(), completions.complete("@range:broken", "", source))
    }

    @Test
    fun `unknown completions are rejected when the command is registered`() {
        val unknown = command("broken") { root ->
            root.argument("target", ArgumentTypes.word()).completion("@nobody")
            root.executes { }
        }
        val failure = assertFailsWith<IllegalArgumentException> { dispatcher.register(unknown) }
        assertTrue("@nobody" in failure.message.orEmpty() && "@pets" in failure.message.orEmpty(), failure.message)
    }

    @Test
    fun `completion needs an argument and a valid name`() {
        assertFailsWith<IllegalStateException> { CommandDefinition.builder("x").completion("@players") }
        assertFailsWith<IllegalArgumentException> { dispatcher.completions.register("Bad Name") { _, _, _ -> emptyList() } }
    }

    @Test
    fun `a failing completion yields no suggestions instead of breaking completion`() {
        dispatcher.completions.register("boom") { _, _, _ -> error("broken provider") }
        dispatcher.register(
            command("boom") { root ->
                root.argument("x", ArgumentTypes.word()).completion("@boom")
                root.executes { }
            },
        )
        assertEquals(emptyList(), dispatcher.suggest(source, "boom "))
    }

    @Test
    fun `names are case insensitive and the reference may carry a parameter`() {
        assertEquals(listOf("1", "2"), dispatcher.completions.complete("@RANGE:1-2", "", source))
    }
}
