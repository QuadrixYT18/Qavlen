package de.quadrixyt.qavlen.menu.paper

import de.quadrixyt.qavlen.core.ServiceContributor
import de.quadrixyt.qavlen.core.Services
import net.kyori.adventure.text.Component
import org.bukkit.entity.Player
import org.bukkit.plugin.Plugin

/** Makes the optional Paper menu adapter available to the plugin's service container. */
public class PaperMenuServices : ServiceContributor {
    override fun contribute(services: Services) {
        if (services.contains(Plugin::class.java) && !services.contains(PaperMenus::class.java)) {
            services.factory(PaperMenus::class.java) {
                val plugin = it.get(Plugin::class.java)
                val type = try {
                    Class.forName("de.quadrixyt.qavlen.adventure.AdventureMessages", false, javaClass.classLoader)
                } catch (_: ClassNotFoundException) {
                    null
                }
                if (type != null && it.contains(type)) {
                    localizedPaperMenus(plugin, it, type)
                } else {
                    PaperMenus(plugin)
                }
            }
        }
    }
}

private fun localizedPaperMenus(plugin: Plugin, services: Services, type: Class<*>): PaperMenus {
    val messages = services.get(type) as de.quadrixyt.qavlen.adventure.AdventureMessages
    val render: (Player, String, Map<String, Any?>) -> Component = { player, key, values ->
        messages.render(player, key, values)
    }
    return PaperMenus(plugin, render)
}
