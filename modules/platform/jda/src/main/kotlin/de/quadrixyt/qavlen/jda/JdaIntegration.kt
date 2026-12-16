package de.quadrixyt.qavlen.jda

import de.quadrixyt.qavlen.commands.CommandDiscovery
import de.quadrixyt.qavlen.commands.CommandDispatcher
import de.quadrixyt.qavlen.core.Services
import net.dv8tion.jda.api.JDA
import net.dv8tion.jda.api.hooks.EventListener

/** Installs indexed commands and native JDA listeners. */
public object JdaIntegration {
    /** Registers local handlers. Call syncGlobal or syncGuild when ready to update Discord. */
    @JvmStatic
    public fun install(jda: JDA, classLoader: ClassLoader, services: Services): JdaInstallation {
        val dispatcher = CommandDispatcher()
        services.instance(jda).instance(dispatcher).discover(classLoader)
        val commands = JdaCommands(dispatcher)
        CommandDiscovery.instancesWith(classLoader, services).forEach(commands::register)
        CommandDiscovery.moduleDefinitions(services).forEach(commands::register)
        val listeners = services.all().filterIsInstance<EventListener>()
        jda.addEventListener(commands, *listeners.toTypedArray())
        return JdaInstallation(jda, commands, listeners, services)
    }
}

/** Owns the JDA listener registrations and the supplied service container. */
public class JdaInstallation internal constructor(
    private val jda: JDA,
    public val commands: JdaCommands,
    private val listeners: List<EventListener>,
    private val services: Services,
) : AutoCloseable {
    private var closed = false

    @Synchronized
    override fun close() {
        if (closed) return
        closed = true
        jda.removeEventListener(commands, *listeners.toTypedArray())
        try {
            commands.close()
        } finally {
            services.close()
        }
    }
}
