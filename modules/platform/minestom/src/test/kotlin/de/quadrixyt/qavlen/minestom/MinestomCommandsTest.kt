package de.quadrixyt.qavlen.minestom

import de.quadrixyt.qavlen.commands.ArgumentTypes
import de.quadrixyt.qavlen.commands.CommandDispatcher
import de.quadrixyt.qavlen.commands.argument
import de.quadrixyt.qavlen.commands.argumentOrNull
import de.quadrixyt.qavlen.commands.command
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import net.minestom.server.command.CommandManager
import net.minestom.server.command.ConsoleSender
import net.minestom.server.command.builder.arguments.ArgumentWord
import net.minestom.server.command.builder.arguments.number.ArgumentInteger
import net.minestom.server.network.ConnectionManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MinestomCommandsTest {
    /** A console that records what it receives instead of logging it. */
    private class RecordingSender : ConsoleSender() {
        val received = mutableListOf<String>()

        override fun sendMessage(message: String) {
            received += message
        }

        override fun sendMessage(message: Component) {
            received += PlainTextComponentSerializer.plainText().serialize(message)
        }
    }

    private val log = mutableListOf<String>()
    private val manager = CommandManager()

    private fun commands(
        permissions: MinestomPermissions = MinestomPermissions.CONSOLE_ONLY,
        manager: CommandManager = this.manager,
    ): MinestomCommands =
        MinestomCommands(manager, ConnectionManager(), CommandDispatcher(), permissions).also { commands ->
            commands.register(
                command("lobby") { root ->
                    root.aliases("hub")
                    root.argument("times", ArgumentTypes.integer(1, 3)).executes { log += "lobby ${it.argument<Int>("times")}" }
                },
            )
            commands.register(
                command("secret") { root ->
                    root.permission("qavlen.secret")
                    root.executes { log += "secret" }
                },
            )
        }

    @Test
    fun `runs a registered command with parsed arguments`() {
        commands()
        manager.execute(RecordingSender(), "lobby 2")
        assertEquals(listOf("lobby 2"), log)
    }

    @Test
    fun `aliases reach the same command`() {
        commands()
        manager.execute(RecordingSender(), "hub 3")
        assertEquals(listOf("lobby 3"), log)
    }

    @Test
    fun `invalid input is answered with a translated message and does not run the command`() {
        commands()
        val sender = RecordingSender()
        manager.execute(sender, "lobby 9")
        assertEquals(emptyList(), log)
        assertTrue(sender.received.isNotEmpty(), "the sender should be told what went wrong")
    }

    @Test
    fun `a missing argument is answered with the usage line`() {
        commands()
        val sender = RecordingSender()
        manager.execute(sender, "lobby")
        assertEquals(emptyList(), log)
        assertTrue(sender.received.single().contains("/lobby"), sender.received.toString())
    }

    @Test
    fun `permissions come from the configured provider`() {
        commands(MinestomPermissions { _, permission -> permission != "qavlen.secret" })
        val sender = RecordingSender()
        manager.execute(sender, "secret")
        assertEquals(emptyList(), log)
        assertTrue(sender.received.single().contains("permission"), sender.received.toString())

        val open = CommandManager()
        commands(MinestomPermissions.ALLOW_ALL, open)
        open.execute(RecordingSender(), "secret")
        assertEquals(listOf("secret"), log)
    }

    @Test
    fun `unregister removes the command from minestom`() {
        val commands = commands()
        assertNotNull(manager.getCommand("lobby"))
        commands.unregister("lobby")
        assertNull(manager.getCommand("lobby"))
    }

    private fun registerCoins() {
        val commands = commands()
        commands.register(
            command("coins") { root ->
                root.subcommand("give") { give ->
                    give.argument("target", ArgumentTypes.word()).completion("alex|alice|bob")
                    give.argument("amount", ArgumentTypes.integer(1, 1000))
                    give.optionalArgument("note", ArgumentTypes.greedyString())
                    give.executes { log += "give ${it.argument<String>("target")} ${it.argument<Int>("amount")} ${it.argumentOrNull<String>("note")}" }
                }
                root.subcommand("balance") { balance -> balance.executes { log += "balance" } }
            },
        )
    }

    @Test
    fun `arguments are declared with their minestom types`() {
        commands()
        val syntax = manager.getCommand("lobby")!!.syntaxes.single()
        val argument = syntax.arguments.single()
        assertTrue(argument is ArgumentInteger, argument.toString())
        assertEquals(1, argument.min)
        assertEquals(3, argument.max)
    }

    @Test
    fun `subcommands and optional arguments are declared and run`() {
        registerCoins()
        val coins = manager.getCommand("coins")!!
        assertEquals(setOf("give", "balance"), coins.subcommands.map { it.name }.toSet())
        val give = coins.subcommands.single { it.name == "give" }
        assertEquals(listOf(2, 3), give.syntaxes.map { it.arguments.size }.sorted())
        assertTrue(give.syntaxes.flatMap { it.arguments.toList() }.any { it is ArgumentWord })

        manager.execute(RecordingSender(), "coins give alex 5")
        manager.execute(RecordingSender(), "coins give alex 7 thanks for the help")
        manager.execute(RecordingSender(), "coins balance")
        assertEquals(listOf("give alex 5 null", "give alex 7 thanks for the help", "balance"), log)
    }

    @Test
    fun `input that minestom cannot match gets a translated error from the dispatcher`() {
        registerCoins()
        val sender = RecordingSender()
        manager.execute(sender, "coins give alex lots")
        manager.execute(sender, "coins give alex 5000")
        assertEquals(emptyList(), log)
        assertEquals(2, sender.received.size, sender.received.toString())
        assertTrue(sender.received.all { it.isNotBlank() })
    }

    @Test
    fun `completions reach the client as suggestions`() {
        registerCoins()
        val sender = RecordingSender()
        val suggestion = manager.parseCommand(sender, "coins give a").suggestion(sender)
        assertNotNull(suggestion)
        assertEquals(listOf("alex", "alice"), suggestion.entries.map { it.entry })
    }
}
