package de.quadrixyt.qavlen.minestom

import de.quadrixyt.qavlen.adventure.AdventureMessages
import de.quadrixyt.qavlen.commands.ArgumentType
import de.quadrixyt.qavlen.commands.CommandDefinition
import de.quadrixyt.qavlen.commands.CommandDescriptor
import de.quadrixyt.qavlen.commands.CommandDispatcher
import de.quadrixyt.qavlen.commands.CommandException
import de.quadrixyt.qavlen.language.Translations
import net.minestom.server.command.CommandManager
import net.minestom.server.command.CommandSender
import net.minestom.server.command.builder.Command
import net.minestom.server.command.builder.arguments.ArgumentType.StringArray
import net.minestom.server.command.builder.condition.CommandCondition
import net.minestom.server.command.builder.suggestion.SuggestionEntry
import net.minestom.server.entity.Player
import net.minestom.server.network.ConnectionManager
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import de.quadrixyt.qavlen.commands.CommandSource as QavlenSource

/** Decides whether a Minestom sender holds a permission. Minestom has no permission system of its own. */
public fun interface MinestomPermissions {
    public fun has(sender: CommandSender, permission: String): Boolean

    public companion object {
        /** Only the console and the server itself hold permissions; players hold none. This is the default. */
        @JvmField
        public val CONSOLE_ONLY: MinestomPermissions = MinestomPermissions { sender, _ -> sender !is Player }

        /** Every sender holds every permission. Useful for development servers. */
        @JvmField
        public val ALLOW_ALL: MinestomPermissions = MinestomPermissions { _, _ -> true }
    }
}

/**
 * Registers Qavlen commands with Minestom's [CommandManager].
 *
 * Each command becomes one Minestom command that takes the remaining words as free text and hands them to the
 * [CommandDispatcher]. Parsing, permissions, cooldowns and translated errors therefore match every other platform.
 * Tab completion is answered by the dispatcher too. Minestom does not know the argument structure, so the client
 * shows the command with a single free-text argument instead of a typed tree.
 *
 * Creating an instance adds a [MinestomPlayerArgument] to the dispatcher's registry. Minestom runs commands on the
 * thread that sends them, usually the connection's thread, so executors must not block for long.
 *
 * @param permissions how permission nodes are answered; defaults to [MinestomPermissions.CONSOLE_ONLY]
 */
public class MinestomCommands @JvmOverloads constructor(
    private val manager: CommandManager,
    connections: ConnectionManager,
    public val dispatcher: CommandDispatcher,
    public val permissions: MinestomPermissions = MinestomPermissions.CONSOLE_ONLY,
    public val messages: AdventureMessages = AdventureMessages(dispatcher.messages.translations),
) {
    private val registered = ConcurrentHashMap<String, Command>()

    init {
        dispatcher.argumentTypes.register(MinestomPlayerArgument(connections))
    }

    /** Registers [command] with the dispatcher and with Minestom. */
    public fun register(command: CommandDefinition): CommandDefinition {
        dispatcher.register(command)
        val minestom = build(command)
        registered.put(command.name.lowercase(Locale.ROOT), minestom)?.let(manager::unregister)
        manager.register(minestom)
        return command
    }

    /** Registers an instance of an `@Command` class. */
    public fun register(annotated: Any): CommandDefinition =
        register(CommandDescriptor.definitionOf(annotated, dispatcher.argumentTypes))

    /** Removes [name] from Minestom and the dispatcher. */
    public fun unregister(name: String) {
        registered.remove(name.lowercase(Locale.ROOT))?.let(manager::unregister)
        dispatcher.unregister(name)
    }

    /** Removes every command registered through this instance. */
    public fun unregisterAll() {
        registered.keys.toList().forEach(::unregister)
    }

    /** Wraps a Minestom sender as a Qavlen command source. */
    public fun source(sender: CommandSender): MinestomCommandSource = MinestomCommandSource(sender, messages, permissions)

    private fun build(definition: CommandDefinition): Command {
        val command = Command(definition.name, *definition.aliases.toTypedArray())
        // A null command string asks whether the command is visible; execution is left to the dispatcher so a
        // denied sender receives the translated no-permission message instead of Minestom's generic one.
        command.condition = CommandCondition { sender, commandString ->
            commandString != null || dispatcher.canUse(source(sender), listOf(definition))
        }
        command.setDefaultExecutor { sender, context -> run(sender, context.commandName, "") }
        val rest = StringArray("arguments")
        rest.setSuggestionCallback { sender, context, suggestion ->
            dispatcher.suggest(source(sender), context.input).forEach { suggestion.addEntry(SuggestionEntry(it)) }
        }
        command.addSyntax({ sender, context ->
            run(sender, context.commandName, context.get(rest).joinToString(" "))
        }, rest)
        return command
    }

    private fun run(sender: CommandSender, label: String, arguments: String) {
        dispatcher.execute(source(sender), if (arguments.isBlank()) label else "$label $arguments")
    }
}

/** A Minestom command sender. Players use their client locale; the console uses the default locale. */
public class MinestomCommandSource(
    public val sender: CommandSender,
    private val messages: AdventureMessages,
    private val permissions: MinestomPermissions = MinestomPermissions.CONSOLE_ONLY,
) : QavlenSource {
    override val name: String get() = (sender as? Player)?.username ?: "console"

    override val id: String get() = (sender as? Player)?.uuid?.toString() ?: "console"

    override val locale: Locale get() = (sender as? Player)?.locale ?: messages.translations.defaultLocale

    override val handle: Any get() = sender

    override fun hasPermission(permission: String): Boolean = permissions.has(sender, permission)

    override fun sendMessage(message: String) {
        sender.sendMessage(message)
    }

    override fun sendTranslated(translations: Translations, key: String, placeholders: Map<String, Any?>) {
        val renderer = if (translations === messages.translations) messages else AdventureMessages(translations)
        sender.sendMessage(renderer.render(locale, key, placeholders))
    }
}

/** A player connected to the server, by exact name. */
public class MinestomPlayerArgument(private val connections: ConnectionManager) : ArgumentType<Player> {
    override val valueType: Class<Player> get() = Player::class.java

    override fun parse(input: String, source: QavlenSource): Player =
        connections.getOnlinePlayerByUsername(input)
            ?: throw CommandException(CommandException.INVALID_ARGUMENT, mapOf("input" to input))

    override fun suggest(input: String, source: QavlenSource): List<String> =
        connections.onlinePlayers.map(Player::getUsername)
}
