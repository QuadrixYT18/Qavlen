package de.quadrixyt.qavlen.menu.minestom

import de.quadrixyt.qavlen.menu.MenuCapability
import de.quadrixyt.qavlen.menu.MenuKind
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
        val definition = MinestomMenus.menu("test", Component.text("Test menu"), 3) {
            item(13, ItemStack.of(Material.DIAMOND))
        }

        try {
            val adapterNode = globalEvents.children.single { it !in previousChildren }
            val inventory = Inventory(InventoryType.CHEST_3_ROW, Component.text("Test menu"))
            val icon = ItemStack.of(Material.DIAMOND)
            inventory.setItemStack(13, icon)

            assertTrue(adapterNode.name.startsWith("qavlen-menu-"))
            assertTrue(adapterNode.hasListener(InventoryPreClickEvent::class.java))
            assertTrue(MenuCapability.CHEST_MENUS in menus.supportedCapabilities)
            assertTrue(MenuCapability.HOPPER_MENUS in menus.supportedCapabilities)
            assertTrue(MenuCapability.NATIVE_INVENTORY_TYPES in menus.supportedCapabilities)
            assertTrue(MenuCapability.NATIVE_CRAFTING in menus.supportedCapabilities)
            assertTrue(MenuCapability.NATIVE_MERCHANT in menus.supportedCapabilities)
            assertTrue(MenuCapability.NATIVE_DIALOGS !in menus.supportedCapabilities)
            assertEquals(27, definition.size)
            assertEquals(setOf(13), definition.slots.keys)
            assertEquals(27, inventory.size)
            assertEquals(icon, inventory.getItemStack(13))

            val hopper = MinestomMenus.menu("hopper", Component.text("Hopper"), 1) {
                kind(MenuKind.HOPPER)
                item(4, ItemStack.of(Material.DIAMOND))
            }
            assertEquals(5, hopper.size)
            assertEquals(5, Inventory(InventoryType.HOPPER, Component.text("Hopper")).size)

            menus.close()

            assertFalse(globalEvents.children.contains(adapterNode))
        } finally {
            menus.close()
            MinecraftServer.stopCleanly()
        }
    }
}
