package example

import de.quadrixyt.qavlen.menu.menu
import de.quadrixyt.qavlen.menu.minestom.MinestomMenus
import net.kyori.adventure.text.Component
import net.minestom.server.MinecraftServer
import net.minestom.server.entity.Player
import net.minestom.server.event.player.PlayerSpawnEvent
import net.minestom.server.item.ItemStack
import net.minestom.server.item.Material

fun main() {
    val server = MinecraftServer.init()
    val menus = MinestomMenus()
    val definition = menu<Player, ItemStack>("welcome", Component.text("Welcome"), 1) {
        item(4, ItemStack.of(Material.DIAMOND)) { click ->
            click.player.sendMessage(Component.text("Hello from Qavlen"))
        }
    }
    MinecraftServer.getGlobalEventHandler().addListener(PlayerSpawnEvent::class.java) { event ->
        if (event.isFirstSpawn) menus.open(event.player, definition)
    }
    Runtime.getRuntime().addShutdownHook(Thread { menus.close(); MinecraftServer.stopCleanly() })
    server.start("0.0.0.0", 25565)
}
