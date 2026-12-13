package example

import de.quadrixyt.qavlen.menu.minestom.MinestomMenus
import net.kyori.adventure.text.Component
import net.minestom.server.MinecraftServer
import net.minestom.server.coordinate.Pos
import net.minestom.server.event.player.AsyncPlayerConfigurationEvent
import net.minestom.server.event.player.PlayerSpawnEvent
import net.minestom.server.instance.block.Block
import net.minestom.server.item.ItemStack
import net.minestom.server.item.Material

fun main() {
    val server = MinecraftServer.init()
    val menus = MinestomMenus()
    val instance = MinecraftServer.getInstanceManager().createInstanceContainer()
    instance.setGenerator { unit -> unit.modifier().fillHeight(0, 40, Block.GRASS_BLOCK) }
    val definition = MinestomMenus.menu("welcome", Component.text("Welcome"), 1) {
        slot(4) {
            item(ItemStack.of(Material.DIAMOND))
            onClick { click ->
                click.player.sendMessage(Component.text("Hello from Qavlen"))
                click.session.close()
            }
        }
    }
    val events = MinecraftServer.getGlobalEventHandler()
    events.addListener(AsyncPlayerConfigurationEvent::class.java) { event ->
        event.spawningInstance = instance
        event.player.respawnPoint = Pos(0.5, 40.0, 0.5)
    }
    events.addListener(PlayerSpawnEvent::class.java) { event ->
        if (event.isFirstSpawn) menus.open(event.player, definition)
    }
    Runtime.getRuntime().addShutdownHook(Thread {
        menus.close()
        MinecraftServer.stopCleanly()
    })
    server.start("127.0.0.1", 25565)
}
