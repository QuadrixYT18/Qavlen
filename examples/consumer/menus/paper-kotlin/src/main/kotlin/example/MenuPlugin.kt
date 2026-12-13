package example

import de.quadrixyt.qavlen.menu.paper.PaperMenus
import de.quadrixyt.qavlen.paper.ItemBuilder
import net.kyori.adventure.text.Component
import org.bukkit.Material
import org.bukkit.command.Command
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.plugin.java.JavaPlugin

class MenuPlugin : JavaPlugin() {
    private lateinit var menus: PaperMenus

    override fun onEnable() { menus = PaperMenus(this) }
    override fun onDisable() { if (::menus.isInitialized) menus.close() }

    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        if (sender !is Player) return false
        openMenu(sender)
        return true
    }

    private fun openMenu(player: Player) {
        val definition = PaperMenus.menu("example", Component.text("Example"), 1) {
            slot(4) {
                item(ItemBuilder.of(Material.DIAMOND).name(Component.text("Select")).build())
                onClick { click ->
                    click.player.sendMessage(Component.text("Selected"))
                    click.session.close()
                }
            }
        }
        menus.open(player, definition)
    }
}
