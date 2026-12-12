package de.quadrixyt.qavlen.menu.minestom

import de.quadrixyt.qavlen.menu.MenuButton
import de.quadrixyt.qavlen.menu.MenuHost
import de.quadrixyt.qavlen.menu.MenuRuntime
import de.quadrixyt.qavlen.menu.MenuSession
import de.quadrixyt.qavlen.menu.MenuSpec
import de.quadrixyt.qavlen.menu.MenuTextInput
import net.kyori.adventure.text.Component
import net.minestom.server.MinecraftServer
import net.minestom.server.component.DataComponent
import net.minestom.server.component.DataComponents
import net.minestom.server.entity.Player
import net.minestom.server.event.EventNode
import net.minestom.server.event.inventory.InventoryCloseEvent
import net.minestom.server.event.inventory.InventoryPreClickEvent
import net.minestom.server.event.player.PlayerChatEvent
import net.minestom.server.event.player.PlayerDisconnectEvent
import net.minestom.server.inventory.AbstractInventory
import net.minestom.server.inventory.Inventory
import net.minestom.server.inventory.InventoryType
import net.minestom.server.inventory.click.Click
import net.minestom.server.item.ItemStack
import net.minestom.server.item.Material
import net.minestom.server.timer.Task
import net.minestom.server.timer.TaskSchedule
import java.time.temporal.ChronoUnit
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** Minestom menu adapter. Each viewer receives a distinct native container and entity-owned scheduling. */
public class MinestomMenus : AutoCloseable, MenuTextInput<Player> {
    internal data class NativeMenu(val specId: String, val inventory: Inventory)
    private val bySession: MutableMap<MenuSession<Player, ItemStack>, NativeMenu> = ConcurrentHashMap()
    private val byInventory: MutableMap<AbstractInventory, MenuSession<Player, ItemStack>> = ConcurrentHashMap()
    private val byPlayer: MutableMap<Player, MenuSession<Player, ItemStack>> = ConcurrentHashMap()
    private val host: MenuHost<Player, ItemStack> = MinestomMenuHost(bySession, byInventory, byPlayer)
    public val runtime: MenuRuntime<Player, ItemStack> = MenuRuntime(host) { failure ->
        System.getLogger("de.quadrixyt.qavlen.menu").log(
            System.Logger.Level.ERROR,
            "Qavlen menu operation failed",
            failure,
        )
    }
    private val eventNode: EventNode<*> = EventNode.all("qavlen-menu-${UUID.randomUUID()}")
        .addListener(InventoryPreClickEvent::class.java, ::onPreClick)
        .addListener(InventoryCloseEvent::class.java, ::onClose)
        .addListener(PlayerDisconnectEvent::class.java) { event ->
            cancel(event.player)
            runtime.close(event.player)
        }
        .addListener(PlayerChatEvent::class.java, ::onChat)

    init {
        MinecraftServer.getGlobalEventHandler().addChild(eventNode)
    }

    /** Opens the menu for the given player. A definition is safe to share between players. */
    public fun open(player: Player, menu: MenuSpec<Player, ItemStack>): MenuSession<Player, ItemStack> =
        runtime.open(player, menu)

    private fun onPreClick(event: InventoryPreClickEvent) {
        val session = byPlayer[event.player] ?: return
        event.isCancelled = true
        val native = bySession[session] ?: return
        if (event.inventory !== native.inventory) return
        val slot = event.slot
        if (slot !in 0 until native.inventory.size) return
        val button = when (event.click) {
            is Click.Left -> MenuButton.LEFT
            is Click.Right -> MenuButton.RIGHT
            is Click.LeftShift -> MenuButton.SHIFT_LEFT
            is Click.RightShift -> MenuButton.SHIFT_RIGHT
            is Click.Middle -> MenuButton.MIDDLE
            is Click.DropSlot, is Click.DropCursor -> MenuButton.DROP
            is Click.OffhandSwap, is Click.HotbarSwap -> MenuButton.SWAP
            else -> MenuButton.OTHER
        }
        runtime.click(event.player, slot, button)
    }

    private fun onClose(event: InventoryCloseEvent) {
        val session = byInventory[event.inventory] ?: return
        val next = event.newInventory
        if (next != null && byInventory[next] === session) return
        cancel(event.player)
        byPlayer.remove(event.player, session)
        runtime.closedByPlayer(event.player, session)
        byInventory.remove(event.inventory)
        bySession.remove(session)
    }

    private fun onChat(event: PlayerChatEvent) {
        val pending = inputs.remove(event.player.uuid) ?: return
        event.isCancelled = true
        val message = event.rawMessage
        event.player.scheduler().scheduleNextTick { pending.complete(message) }
    }

    private data class PendingInput(val complete: (String) -> Unit, val cancel: () -> Unit)
    private val inputs: MutableMap<UUID, PendingInput> = ConcurrentHashMap()

    /** Requests one native chat message and prevents it from being broadcast. */
    override fun request(player: Player, prompt: Component, complete: (String) -> Unit, cancel: () -> Unit) {
        inputs.put(player.uuid, PendingInput(complete, cancel))?.cancel?.invoke()
        player.scheduler().scheduleNextTick { player.sendMessage(prompt) }
    }

    /** Java-friendly text prompt overload. */
    @JvmOverloads
    public fun requestText(
        player: Player,
        prompt: Component,
        complete: java.util.function.Consumer<String>,
        cancel: Runnable = Runnable {},
    ): Unit = request(player, prompt, complete::accept, cancel::run)

    /** Cancels this player's pending chat input. */
    override fun cancel(player: Player) {
        inputs.remove(player.uuid)?.cancel?.invoke()
    }

    override fun close() {
        byPlayer.keys.toList().forEach { runtime.close(it, closeInventory = true) }
        runtime.close()
        inputs.values.forEach { it.cancel() }
        inputs.clear()
        MinecraftServer.getGlobalEventHandler().removeChild(eventNode)
        byInventory.clear()
        bySession.clear()
        byPlayer.clear()
    }
}

private class MinestomMenuHost(
    private val bySession: MutableMap<MenuSession<Player, ItemStack>, MinestomMenus.NativeMenu>,
    private val byInventory: MutableMap<AbstractInventory, MenuSession<Player, ItemStack>>,
    private val byPlayer: MutableMap<Player, MenuSession<Player, ItemStack>>,
) : MenuHost<Player, ItemStack> {
    override fun execute(player: Player, action: Runnable) {
        player.scheduler().scheduleNextTick(action)
    }

    override fun render(
        player: Player,
        spec: MenuSpec<Player, ItemStack>,
        session: MenuSession<Player, ItemStack>,
        items: Map<Int, ItemStack?>,
    ) {
        var native = bySession[session]
        if (native == null || native.specId != spec.id) {
            native?.let { byInventory.remove(it.inventory) }
            val type = InventoryType.valueOf("CHEST_${spec.rows}_ROW")
            native = MinestomMenus.NativeMenu(spec.id, Inventory(type, spec.title))
            bySession[session] = native
            byInventory[native.inventory] = session
        }
        for (slot in 0 until spec.size) native.inventory.setItemStack(slot, items[slot] ?: ItemStack.AIR)
        byPlayer[player] = session
        if (player.openInventory !== native.inventory) player.openInventory(native.inventory)
    }

    override fun close(player: Player) {
        player.closeInventory()
    }

    override fun repeat(player: Player, ticks: Long, action: Runnable): AutoCloseable {
        val task: Task = player.scheduler().buildTask { action.run() }
            .repeat(TaskSchedule.duration(ticks * 50, ChronoUnit.MILLIS))
            .schedule()
        return AutoCloseable { task.cancel() }
    }
}

/** Immutable Minestom item builder for menu icons. */
public class MinestomItemBuilder private constructor(private val material: Material) {
    private var amount: Int = 1
    private var name: Component? = null
    private var lore: List<Component> = emptyList()
    private var glowing: Boolean? = null
    private var unbreakable: Boolean = false
    private var model: String? = null
    private var customFloats: List<Float> = emptyList()
    private var customFlags: List<Boolean> = emptyList()
    private var customStrings: List<String> = emptyList()
    private val componentValues: MutableList<ComponentValue<*>> = mutableListOf()

    public fun amount(amount: Int): MinestomItemBuilder = apply {
        require(amount in 1..material.maxStackSize()) { "Amount exceeds the material stack size" }
        this.amount = amount
    }

    public fun name(name: Component): MinestomItemBuilder = apply { this.name = name }
    public fun lore(vararg lines: Component): MinestomItemBuilder = apply { lore = lines.toList() }
    public fun glowing(glowing: Boolean = true): MinestomItemBuilder = apply { this.glowing = glowing }
    public fun unbreakable(unbreakable: Boolean = true): MinestomItemBuilder = apply { this.unbreakable = unbreakable }
    public fun model(model: String): MinestomItemBuilder = apply { this.model = model }
    public fun customModelData(
        floats: List<Float> = emptyList(),
        flags: List<Boolean> = emptyList(),
        strings: List<String> = emptyList(),
    ): MinestomItemBuilder = apply {
        customFloats = floats.toList()
        customFlags = flags.toList()
        customStrings = strings.toList()
    }

    /** Sets one native Minestom item data component. */
    public fun <T : Any> data(component: DataComponent<T>, value: T): MinestomItemBuilder = apply {
        componentValues.add(ComponentValue(component, value))
    }

    public fun build(): ItemStack {
        val builder = ItemStack.builder(material).amount(amount)
        name?.let(builder::customName)
        if (lore.isNotEmpty()) builder.lore(*lore.toTypedArray())
        glowing?.let(builder::glowing)
        if (unbreakable) builder.set(DataComponents.UNBREAKABLE)
        model?.let(builder::itemModel)
        if (customFloats.isNotEmpty() || customFlags.isNotEmpty() || customStrings.isNotEmpty()) {
            builder.customModelData(customFloats, customFlags, customStrings, emptyList())
        }
        componentValues.forEach { it.applyTo(builder) }
        return builder.build()
    }

    public companion object {
        @JvmStatic
        public fun of(material: Material): MinestomItemBuilder = MinestomItemBuilder(material)
    }
}

private class ComponentValue<T : Any>(private val component: DataComponent<T>, private val value: T) {
    fun applyTo(builder: ItemStack.Builder) {
        builder.set(component, value)
    }
}
