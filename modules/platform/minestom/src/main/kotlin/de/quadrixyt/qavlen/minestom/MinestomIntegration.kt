package de.quadrixyt.qavlen.minestom

import de.quadrixyt.qavlen.commands.CommandDiscovery
import de.quadrixyt.qavlen.commands.CommandDispatcher
import de.quadrixyt.qavlen.core.Services
import net.minestom.server.command.CommandManager
import net.minestom.server.network.ConnectionManager

/** Registers indexed commands with Minestom. */
public object MinestomIntegration {
    /**
     * Discovers and registers every indexed command. Call it after the server is initialised and after registering
     * application services; closing the result unregisters the commands and closes [services].
     */
    @JvmStatic
    @JvmOverloads
    public fun install(
        manager: CommandManager,
        connections: ConnectionManager,
        classLoader: ClassLoader,
        services: Services,
        permissions: MinestomPermissions = MinestomPermissions.CONSOLE_ONLY,
    ): MinestomInstallation {
        val dispatcher = CommandDispatcher()
        services.instance(manager).instance(connections).instance(dispatcher).discover(classLoader)
        val commands = MinestomCommands(manager, connections, dispatcher, permissions)
        CommandDiscovery.instancesWith(classLoader, services).forEach(commands::register)
        CommandDiscovery.moduleDefinitions(services).forEach(commands::register)
        return MinestomInstallation(commands, services)
    }
}

/** Owns the registered commands and the supplied service container. */
public class MinestomInstallation internal constructor(
    public val commands: MinestomCommands,
    private val services: Services,
) : AutoCloseable {
    private var closed = false

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        try {
            commands.unregisterAll()
        } finally {
            services.close()
        }
    }
}
