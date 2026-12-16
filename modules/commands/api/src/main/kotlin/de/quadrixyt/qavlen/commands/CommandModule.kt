package de.quadrixyt.qavlen.commands

/** A discoverable group of runtime command definitions. Implementations support constructor injection. */
public fun interface CommandModule {
    /** Adds this module's commands during platform initialization. */
    public fun register(commands: CommandRegistry)
}

/** Collects command definitions before the platform registers them. */
public class CommandRegistry {
    private val entries = mutableListOf<CommandDefinition>()

    /** Adds a prebuilt definition, including definitions built with [commandDsl]. */
    public fun add(command: CommandDefinition): CommandRegistry = apply { entries.add(command) }

    /** Builds and adds a command using Kotlin receiver syntax. */
    public fun command(name: String, configure: CommandDefinition.Builder.() -> Unit): CommandDefinition =
        commandDsl(name, configure).also(entries::add)

    /** Definitions in registration order. */
    public fun definitions(): List<CommandDefinition> = entries.toList()
}
