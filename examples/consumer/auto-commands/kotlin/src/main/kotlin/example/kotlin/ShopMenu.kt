package example.kotlin

import de.quadrixyt.qavlen.menu.paper.PaperMenus
import org.bukkit.Material
import org.bukkit.inventory.ItemStack

val shop = PaperMenus.menu("shop", "Shop", rows = 3) {
    button(13, ItemStack.of(Material.DIAMOND)) {
        player.sendMessage("Diamond selected")
        session.close()
    }
}
