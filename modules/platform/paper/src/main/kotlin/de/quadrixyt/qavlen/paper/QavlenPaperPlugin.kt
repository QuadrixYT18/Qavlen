package de.quadrixyt.qavlen.paper

import de.quadrixyt.qavlen.adventure.AdventureMessages
import de.quadrixyt.qavlen.commands.CommandDiscovery
import de.quadrixyt.qavlen.commands.CommandDispatcher
import de.quadrixyt.qavlen.core.Services
import org.bukkit.event.HandlerList
import org.bukkit.event.Listener
import org.bukkit.plugin.java.JavaPlugin

/** Paper plugin with service injection, indexed commands and native Bukkit listeners. */
public abstract class QavlenPaperPlugin : JavaPlugin() {
    /** Application services, available during the plugin lifecycle. */
    protected val services: Services get() = serviceScope
    private var serviceScope = Services()
    private var stopped = false

    /** Available after command discovery. */
    protected lateinit var qavlenCommands: PaperCommands
        private set

    final override fun onEnable() {
        if (stopped) {
            serviceScope = Services()
            stopped = false
        }
        try {
            services.instance(this).instance(server)
            configureServices(services)
            if (!services.contains(AdventureMessages::class.java)) {
                PaperMessages.discover(this)?.let { services.instance(AdventureMessages::class.java, it) }
            }
            services.discover(javaClass.classLoader)
            onQavlenEnable()
            commandDependencies().forEach { services.instance(it) }
            val messages = if (services.contains(AdventureMessages::class.java)) services.get(AdventureMessages::class.java) else null
            val dispatcher = if (messages == null) CommandDispatcher() else CommandDispatcher(messages.translations)
            services.instance(dispatcher)
            qavlenCommands = if (messages == null) PaperCommands(this, dispatcher) else PaperCommands(this, dispatcher, messages)
            CommandDiscovery.instancesWith(javaClass.classLoader, services).forEach(qavlenCommands::register)
            CommandDiscovery.moduleDefinitions(services).forEach(qavlenCommands::register)
            services.all().filterIsInstance<Listener>().forEach { listener ->
                if (HandlerList.getRegisteredListeners(this).none { it.listener === listener }) {
                    server.pluginManager.registerEvents(listener, this)
                }
            }
        } catch (failure: Throwable) {
            HandlerList.unregisterAll(this)
            try {
                services.close()
            } catch (closeFailure: Throwable) {
                failure.addSuppressed(closeFailure)
            }
            stopped = true
            throw failure
        }
    }

    final override fun onDisable() {
        try {
            onQavlenDisable()
        } finally {
            try {
                services.close()
            } finally {
                stopped = true
            }
        }
    }

    /** Register services and native Bukkit listeners here. */
    protected open fun configureServices(services: Services): Unit = Unit

    /** Initialize plugin resources before commands are constructed. */
    protected open fun onQavlenEnable(): Unit = Unit

    /** Additional constructor dependencies, retained for existing plugins. */
    protected open fun commandDependencies(): Array<out Any> = emptyArray()

    /** Release resources that are not owned by the service container. */
    protected open fun onQavlenDisable(): Unit = Unit
}
