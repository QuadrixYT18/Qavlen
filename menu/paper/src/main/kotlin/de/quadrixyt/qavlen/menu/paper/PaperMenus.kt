package de.quadrixyt.qavlen.menu.paper

import de.quadrixyt.qavlen.menu.MenuButton
import de.quadrixyt.qavlen.menu.MenuHost
import de.quadrixyt.qavlen.menu.MenuRuntime
import de.quadrixyt.qavlen.menu.MenuSession
import de.quadrixyt.qavlen.menu.MenuSpec
import de.quadrixyt.qavlen.menu.MenuTextInput
import io.papermc.paper.event.player.AsyncChatEvent
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.inventory.ClickType
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.Plugin
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Paper and Folia adapter for the shared menu runtime. Inventory work is scheduled on each viewer's entity thread. */
public class PaperMenus(private val plugin: Plugin) : MenuTextInput<Player>, AutoCloseable, Listener {
    private val inventories: MutableMap<MenuSession<Player, ItemStack>, PaperMenuHolder> = ConcurrentHashMap()
    private val chatInput: PaperChatInput = PaperChatInput(plugin)
    private val host: MenuHost<Player, ItemStack> = PaperMenuHost(plugin, inventories)
    public val runtime: MenuRuntime<Player, ItemStack> = MenuRuntime(host) { failure ->
        plugin.logger.severe("Qavlen menu operation failed: ${failure.message}")
    }

    init {
        plugin.server.pluginManager.registerEvents(this, plugin)
    }

    /** Opens the menu for the given player. The specification is shared; values and pages are not. */
    public fun open(player: Player, menu: MenuSpec<Player, ItemStack>): MenuSession<Player, ItemStack> =
        runtime.open(player, menu)

    /** Requests one native chat message without broadcasting it. */
    override fun request(player: Player, prompt: Component, complete: (String) -> Unit, cancel: () -> Unit): Unit =
        chatInput.request(player, prompt, complete, cancel)

    /** Java-friendly text prompt overload. */
    @JvmOverloads
    public fun requestText(
        player: Player,
        prompt: Component,
        complete: java.util.function.Consumer<String>,
        cancel: Runnable = Runnable {},
    ): Unit = request(player, prompt, complete::accept, cancel::run)

    /** Cancels the viewer's pending text request. */
    override fun cancel(player: Player): Unit = chatInput.cancel(player)

    @EventHandler
    public fun onClick(event: InventoryClickEvent) {
        val holder = event.view.topInventory.holder as? PaperMenuHolder ?: return
        event.isCancelled = true
        if (event.clickedInventory !== event.view.topInventory) return
        val button = when (event.click) {
            ClickType.LEFT -> MenuButton.LEFT
            ClickType.RIGHT -> MenuButton.RIGHT
            ClickType.SHIFT_LEFT -> MenuButton.SHIFT_LEFT
            ClickType.SHIFT_RIGHT -> MenuButton.SHIFT_RIGHT
            ClickType.MIDDLE -> MenuButton.MIDDLE
            ClickType.DROP, ClickType.CONTROL_DROP -> MenuButton.DROP
            ClickType.SWAP_OFFHAND -> MenuButton.SWAP
            else -> MenuButton.OTHER
        }
        runtime.click(event.whoClicked as Player, event.slot, button)
    }

    @EventHandler
    public fun onDrag(event: InventoryDragEvent) {
        if (
            event.view.topInventory.holder is PaperMenuHolder &&
            event.rawSlots.any { it < event.view.topInventory.size }
        ) {
            event.isCancelled = true
        }
    }

    @EventHandler
    public fun onClose(event: InventoryCloseEvent) {
        val holder = event.inventory.holder as? PaperMenuHolder ?: return
        val next = event.player.openInventory.topInventory.holder as? PaperMenuHolder
        if (next?.session === holder.session) return
        chatInput.cancel(event.player as Player)
        runtime.closedByPlayer(event.player as Player, holder.session)
        inventories.remove(holder.session, holder)
    }

    @EventHandler
    public fun onQuit(event: PlayerQuitEvent) {
        chatInput.cancel(event.player)
        runtime.session(event.player)?.let(inventories::remove)
        runtime.close(event.player)
    }

    override fun close() {
        inventories.values.map { it.session.player }.distinct().forEach { runtime.close(it, closeInventory = true) }
        runtime.close()
        chatInput.close()
        inventories.clear()
        org.bukkit.event.HandlerList.unregisterAll(this)
    }
}

private class PaperMenuHost(
    private val plugin: Plugin,
    private val inventories: MutableMap<MenuSession<Player, ItemStack>, PaperMenuHolder>,
) : MenuHost<Player, ItemStack> {
    override fun execute(player: Player, action: Runnable) {
        player.scheduler.run(plugin, { action.run() }, null)
    }

    override fun render(
        player: Player,
        spec: MenuSpec<Player, ItemStack>,
        session: MenuSession<Player, ItemStack>,
        items: Map<Int, ItemStack?>,
    ) {
        val holder = inventories[session]?.takeIf { it.specId == spec.id }
            ?: PaperMenuHolder(session, spec.id).also { inventories[session] = it }
        val inventory = holder.backingInventory
            ?: org.bukkit.Bukkit.createInventory(holder, spec.size, spec.title).also { holder.backingInventory = it }
        for (slot in 0 until spec.size) inventory.setItem(slot, items[slot])
        if (player.openInventory.topInventory !== inventory) player.openInventory(inventory)
    }

    override fun close(player: Player) {
        player.closeInventory()
    }

    override fun repeat(player: Player, ticks: Long, action: Runnable): AutoCloseable {
        val task = player.scheduler.runAtFixedRate(plugin, { action.run() }, null, ticks, ticks)
        return AutoCloseable { task?.cancel() }
    }
}

private class PaperMenuHolder(val session: MenuSession<Player, ItemStack>, val specId: String) : InventoryHolder {
    var backingInventory: Inventory? = null
    override fun getInventory(): Inventory =
        checkNotNull(backingInventory) { "Menu inventory has not been created yet" }
}

/** Chat-based text prompt using Paper's normal chat event; no packets, NMS or reflective access. */
private class PaperChatInput(private val plugin: Plugin) : MenuTextInput<Player>, AutoCloseable, Listener {
    private data class Pending(val complete: (String) -> Unit, val cancel: () -> Unit)
    private val pending: MutableMap<UUID, Pending> = ConcurrentHashMap()

    init {
        plugin.server.pluginManager.registerEvents(this, plugin)
    }

    /** Requests one chat message and returns it without broadcasting it to other players. */
    override fun request(player: Player, prompt: Component, complete: (String) -> Unit, cancel: () -> Unit) {
        pending.put(player.uniqueId, Pending(complete, cancel))?.cancel?.invoke()
        player.sendMessage(prompt)
    }

    override fun cancel(player: Player) {
        pending.remove(player.uniqueId)?.cancel?.invoke()
    }

    @EventHandler
    public fun onChat(event: AsyncChatEvent) {
        val value = pending.remove(event.player.uniqueId) ?: return
        event.isCancelled = true
        val text = PlainTextComponentSerializer.plainText().serialize(event.message())
        event.player.scheduler.run(plugin, { value.complete(text) }, null)
    }

    @EventHandler
    public fun onQuit(event: PlayerQuitEvent) {
        cancel(event.player)
    }

    override fun close() {
        pending.values.forEach { it.cancel() }
        pending.clear()
        org.bukkit.event.HandlerList.unregisterAll(this)
    }
}
