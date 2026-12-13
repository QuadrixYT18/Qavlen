package example;

import de.quadrixyt.qavlen.menu.MenuClickContext;
import de.quadrixyt.qavlen.menu.MenuSpec;
import de.quadrixyt.qavlen.menu.MenusApi;
import de.quadrixyt.qavlen.menu.paper.PaperMenus;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public final class MenuPlugin extends JavaPlugin {
    private PaperMenus menus;

    @Override public void onEnable() { menus = new PaperMenus(this); }
    @Override public void onDisable() { if (menus != null) menus.close(); }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            return false;
        }
        openMenu(player);
        return true;
    }

    private void openMenu(Player player) {
        MenuSpec<Player, ItemStack> definition = MenusApi.<Player, ItemStack>builder(
                "java-example", Component.text("Java example"), 1)
            .item(4, ItemStack.of(Material.DIAMOND), (MenuClickContext<Player, ItemStack> click) -> {
                click.getPlayer().sendMessage(Component.text("Selected"));
                click.getSession().close();
            })
            .build();
        menus.open(player, definition);
    }
}
