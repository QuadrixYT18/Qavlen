package com.example.qavlen.paper;

import de.quadrixyt.qavlen.commands.annotations.Command;
import de.quadrixyt.qavlen.commands.annotations.Execute;
import de.quadrixyt.qavlen.commands.annotations.Sender;
import de.quadrixyt.qavlen.menu.MenuClickContext;
import de.quadrixyt.qavlen.menu.MenuSpec;
import de.quadrixyt.qavlen.menu.MenusApi;
import de.quadrixyt.qavlen.menu.paper.PaperMenus;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

@Command(name = "menu")
public final class MenuCommand {
    private final PaperMenus menus;

    public MenuCommand(PaperMenus menus) {
        this.menus = menus;
    }

    @Execute
    public void open(@Sender Player player) {
        MenuSpec<Player, ItemStack> menu = MenusApi.<Player, ItemStack>builder(
                "java-example-menu", Component.text("Example menu"), 3)
            .item(13, ItemStack.of(Material.DIAMOND), (MenuClickContext<Player, ItemStack> click) -> {
                click.getPlayer().sendMessage(Component.text("You selected the diamond."));
            })
            .build();
        menus.open(player, menu);
    }
}
