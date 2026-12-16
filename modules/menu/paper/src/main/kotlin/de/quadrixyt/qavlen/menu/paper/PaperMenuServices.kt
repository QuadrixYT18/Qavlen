package de.quadrixyt.qavlen.menu.paper

import de.quadrixyt.qavlen.core.ServiceContributor
import de.quadrixyt.qavlen.core.Services
import org.bukkit.plugin.Plugin

/** Makes the optional Paper menu adapter available to the plugin's service container. */
public class PaperMenuServices : ServiceContributor {
    override fun contribute(services: Services) {
        if (services.contains(Plugin::class.java) && !services.contains(PaperMenus::class.java)) {
            services.factory(PaperMenus::class.java) { PaperMenus(it.get(Plugin::class.java)) }
        }
    }
}
