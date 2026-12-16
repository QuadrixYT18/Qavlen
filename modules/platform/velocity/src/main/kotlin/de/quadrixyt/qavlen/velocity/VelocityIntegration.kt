package de.quadrixyt.qavlen.velocity

import com.velocitypowered.api.event.Subscribe
import com.velocitypowered.api.proxy.ProxyServer
import de.quadrixyt.qavlen.commands.CommandDiscovery
import de.quadrixyt.qavlen.commands.CommandDispatcher
import de.quadrixyt.qavlen.core.Services

/** Registers indexed commands and native @Subscribe listeners with Velocity. */
public object VelocityIntegration {
    /** Call during proxy initialization after registering application services. */
    @JvmStatic
    public fun install(plugin: Any, server: ProxyServer, services: Services): AutoCloseable {
        val dispatcher = CommandDispatcher()
        services.instance(plugin).instance(server).instance(dispatcher).discover(plugin.javaClass.classLoader)
        val commands = VelocityCommands(server, plugin, dispatcher)
        CommandDiscovery.instancesWith(plugin.javaClass.classLoader, services).forEach(commands::register)
        CommandDiscovery.moduleDefinitions(services).forEach(commands::register)
        val listeners = services.all().filter { candidate ->
            candidate !== plugin && candidate.javaClass.methods.any { it.isAnnotationPresent(Subscribe::class.java) }
        }
        listeners.forEach { server.eventManager.register(plugin, it) }
        return AutoCloseable {
            listeners.forEach { server.eventManager.unregisterListener(plugin, it) }
            services.close()
        }
    }
}
