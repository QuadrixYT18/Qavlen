package example;

import de.quadrixyt.qavlen.menu.MenuClickContext;
import de.quadrixyt.qavlen.menu.MenuSpec;
import de.quadrixyt.qavlen.menu.MenusApi;
import de.quadrixyt.qavlen.menu.minestom.MinestomMenus;
import net.kyori.adventure.text.Component;
import net.minestom.server.MinecraftServer;
import net.minestom.server.coordinate.Pos;
import net.minestom.server.entity.Player;
import net.minestom.server.event.player.AsyncPlayerConfigurationEvent;
import net.minestom.server.event.player.PlayerSpawnEvent;
import net.minestom.server.instance.block.Block;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

public final class Main {
    private Main() { }

    public static void main(String[] args) {
        var server = MinecraftServer.init();
        var menus = new MinestomMenus();
        var instance = MinecraftServer.getInstanceManager().createInstanceContainer();
        instance.setGenerator(unit -> unit.modifier().fillHeight(0, 40, Block.GRASS_BLOCK));
        MenuSpec<Player, ItemStack> definition = MenusApi.<Player, ItemStack>builder(
                "welcome-java", Component.text("Welcome"), 1)
            .item(4, ItemStack.of(Material.DIAMOND), (MenuClickContext<Player, ItemStack> click) -> {
                click.getPlayer().sendMessage(Component.text("Hello from Java"));
                click.getSession().close();
            })
            .build();
        var events = MinecraftServer.getGlobalEventHandler();
        events.addListener(AsyncPlayerConfigurationEvent.class, event -> {
            event.setSpawningInstance(instance);
            event.getPlayer().setRespawnPoint(new Pos(0.5, 40, 0.5));
        });
        events.addListener(PlayerSpawnEvent.class, event -> {
            if (event.isFirstSpawn()) menus.open(event.getPlayer(), definition);
        });
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            menus.close();
            MinecraftServer.stopCleanly();
        }));
        server.start("127.0.0.1", 25565);
    }
}
