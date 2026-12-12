package example

import de.quadrixyt.qavlen.menu.menu
import de.quadrixyt.qavlen.menu.paper.PaperMenus
import de.quadrixyt.qavlen.paper.ItemBuilder
import net.kyori.adventure.text.Component
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.java.JavaPlugin

class MenuPlugin : JavaPlugin() {
    private lateinit var menus: PaperMenus

    override fun onEnable() { menus = PaperMenus(this) }
    override fun onDisable() { if (::menus.isInitialized) menus.close() }

    fun openMenu(player: Player) {
        val definition = menu<Player, ItemStack>("example", Component.text("Example"), 1) {
            item(4, ItemBuilder.of(Material.DIAMOND).name(Component.text("Select")).build()) { click ->
                click.player.sendMessage(Component.text("Selected"))
            }
        }
        menus.open(player, definition)
    }
}
