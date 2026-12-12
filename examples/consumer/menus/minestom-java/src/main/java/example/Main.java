package example;

import de.quadrixyt.qavlen.menu.MenuClickContext;
import de.quadrixyt.qavlen.menu.MenuSpec;
import de.quadrixyt.qavlen.menu.MenusApi;
import de.quadrixyt.qavlen.menu.minestom.MinestomMenus;
import net.kyori.adventure.text.Component;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.Player;
import net.minestom.server.event.player.PlayerSpawnEvent;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;

public final class Main {
    private Main() { }

    public static void main(String[] args) {
        var server = MinecraftServer.init();
        var menus = new MinestomMenus();
        MenuSpec<Player, ItemStack> definition = MenusApi.<Player, ItemStack>builder(
                "welcome-java", Component.text("Welcome"), 1)
            .item(4, ItemStack.of(Material.DIAMOND), (MenuClickContext<Player, ItemStack> click) ->
                click.getPlayer().sendMessage(Component.text("Hello from Java")))
            .build();
        MinecraftServer.getGlobalEventHandler().addListener(PlayerSpawnEvent.class, event -> {
            if (event.isFirstSpawn()) menus.open(event.getPlayer(), definition);
        });
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            menus.close();
            MinecraftServer.stopCleanly();
        }));
        server.start("0.0.0.0", 25565);
    }
}
