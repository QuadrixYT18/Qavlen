package de.quadrixyt.qavlen.menu.minestom

import net.kyori.adventure.text.Component
import net.minestom.server.MinecraftServer
import net.minestom.server.event.inventory.InventoryPreClickEvent
import net.minestom.server.inventory.Inventory
import net.minestom.server.inventory.InventoryType
import net.minestom.server.item.ItemStack
import net.minestom.server.item.Material
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MinestomMenusTest {
    @Test
    fun `adapter unregisters its inventory listeners and native menus retain their chest size`() {
        MinecraftServer.init()
        val globalEvents = MinecraftServer.getGlobalEventHandler()
        val previousChildren = globalEvents.children.toSet()
        val menus = MinestomMenus()

        try {
            val adapterNode = globalEvents.children.single { it !in previousChildren }
            val inventory = Inventory(InventoryType.CHEST_3_ROW, Component.text("Test menu"))
            val icon = ItemStack.of(Material.DIAMOND)
            inventory.setItemStack(13, icon)

            assertTrue(adapterNode.name.startsWith("qavlen-menu-"))
            assertTrue(adapterNode.hasListener(InventoryPreClickEvent::class.java))
            assertEquals(27, inventory.size)
            assertEquals(icon, inventory.getItemStack(13))

            menus.close()

            assertFalse(globalEvents.children.contains(adapterNode))
        } finally {
            menus.close()
            MinecraftServer.stopCleanly()
        }
    }
}
