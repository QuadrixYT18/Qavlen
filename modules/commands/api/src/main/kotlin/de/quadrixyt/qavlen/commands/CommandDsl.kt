package de.quadrixyt.qavlen.commands

/** Kotlin receiver DSL for commands constructed at runtime. */
public fun commandDsl(name: String, configure: CommandDefinition.Builder.() -> Unit): CommandDefinition =
    CommandDefinition.builder(name).apply(configure).build()

/** Adds a subcommand using the same receiver DSL. */
public fun CommandDefinition.Builder.sub(name: String, configure: CommandDefinition.Builder.() -> Unit): CommandDefinition.Builder =
    subcommand(commandDsl(name, configure))

/** Runs the command with a Kotlin context receiver. */
public fun CommandDefinition.Builder.onExecute(block: CommandContext.() -> Unit): CommandDefinition.Builder =
    executes { context -> context.block() }
