package de.quadrixyt.qavlen.menu.paper

import de.quadrixyt.qavlen.menu.MenuBuilder
import de.quadrixyt.qavlen.menu.MenuButton
import de.quadrixyt.qavlen.menu.MenuCapability
import de.quadrixyt.qavlen.menu.MenuHost
import de.quadrixyt.qavlen.menu.MenuKind
import de.quadrixyt.qavlen.menu.MenuRuntime
import de.quadrixyt.qavlen.menu.MenuSession
import de.quadrixyt.qavlen.menu.MenuSpec
import de.quadrixyt.qavlen.menu.MenuTextInput
import io.papermc.paper.dialog.Dialog
import io.papermc.paper.event.player.AsyncChatEvent
import io.papermc.paper.registry.data.dialog.ActionButton
import io.papermc.paper.registry.data.dialog.DialogBase
import io.papermc.paper.registry.data.dialog.action.DialogAction
import io.papermc.paper.registry.data.dialog.action.DialogActionCallback
import io.papermc.paper.registry.data.dialog.body.DialogBody
import io.papermc.paper.registry.data.dialog.type.DialogType
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.event.ClickCallback
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.inventory.ClickType
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryView
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.MenuType
import org.bukkit.inventory.view.AnvilView
import org.bukkit.plugin.Plugin
import java.time.Duration
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import de.quadrixyt.qavlen.menu.menu as buildMenu

/** Paper and Folia adapter for the shared menu runtime. Inventory work is scheduled on each viewer's entity thread. */
public class PaperMenus internal constructor(
    private val plugin: Plugin,
    viewFactory: (Player, MenuSpec<Player, ItemStack>) -> InventoryView,
    private val anvilViewFactory: (Player, Component) -> InventoryView = ::createPaperAnvilView,
    private val renderTitle: ((Player, String, Map<String, Any?>) -> Component)? = null,
    private val anvilItemFactory: (String) -> ItemStack = ::createAnvilInputItem,
) : MenuTextInput<Player>, AutoCloseable, Listener {
    /** Capabilities implemented by this Paper/Folia adapter. */
    public val supportedCapabilities: Set<MenuCapability> = setOf(
        MenuCapability.CHEST_MENUS,
        MenuCapability.HOPPER_MENUS,
        MenuCapability.NATIVE_INVENTORY_TYPES,
        MenuCapability.PRIVATE_CHAT_INPUT,
        MenuCapability.NATIVE_ANVIL_INPUT,
        MenuCapability.NATIVE_DIALOGS,
        MenuCapability.NATIVE_CRAFTING,
        MenuCapability.NATIVE_MERCHANT,
    )

    public constructor(plugin: Plugin) : this(plugin, ::createPaperMenuView)

    internal constructor(plugin: Plugin, renderTitle: (Player, String, Map<String, Any?>) -> Component) :
        this(plugin, ::createPaperMenuView, renderTitle = renderTitle)

    /** Creates a menu whose title is translated for the player opening it. */
    public fun menu(
        id: String,
        titleKey: String,
        rows: Int = 3,
        placeholders: Map<String, Any?> = emptyMap(),
        configure: MenuBuilder<Player, ItemStack>.() -> Unit,
    ): MenuSpec<Player, ItemStack> =
        MenuBuilder<Player, ItemStack>(id, Component.empty(), rows)
            .titleFrom { player -> localizedTitle(player, titleKey, placeholders) }
            .apply(configure).build()

    /** Java entry point for a menu with a viewer-specific translated title. */
    @JvmOverloads
    public fun localizedBuilder(
        id: String,
        titleKey: String,
        rows: Int = 3,
        placeholders: Map<String, Any?> = emptyMap(),
    ): de.quadrixyt.qavlen.menu.JavaMenuBuilder<Player, ItemStack> =
        de.quadrixyt.qavlen.menu.JavaMenuBuilder<Player, ItemStack>(id, Component.empty(), rows)
            .titleFrom { player -> localizedTitle(player, titleKey, placeholders) }

    private fun localizedTitle(player: Player, key: String, placeholders: Map<String, Any?>): Component =
        checkNotNull(renderTitle) { "Register PaperMessages before using localized menus" }(player, key, placeholders)

    public companion object {
        /** Creates a chest menu with a plain text title. */
        public fun menu(
            id: String,
            title: String,
            rows: Int = 3,
            configure: MenuBuilder<Player, ItemStack>.() -> Unit,
        ): MenuSpec<Player, ItemStack> = buildMenu(id, Component.text(title), rows, configure)

        /** Creates a Paper menu definition without exposing platform type parameters in Kotlin call sites. */
        public fun menu(
            id: String,
            title: Component,
            rows: Int,
            configure: MenuBuilder<Player, ItemStack>.() -> Unit,
        ): MenuSpec<Player, ItemStack> = buildMenu(id, title, rows, configure)
    }

    private val inventories: MutableMap<MenuSession<Player, ItemStack>, PaperMenuView> = ConcurrentHashMap()
    private val sessionsByInventory: MutableMap<Inventory, MenuSession<Player, ItemStack>> = ConcurrentHashMap()
    private val renderedItems: MutableMap<MenuSession<Player, ItemStack>, Map<Int, ItemStack>> = ConcurrentHashMap()
    private val chatInput: PaperChatInput = PaperChatInput(plugin)
    private val pendingAnvilInputs: MutableMap<UUID, PaperAnvilInput> = ConcurrentHashMap()
    private val host: MenuHost<Player, ItemStack> = PaperMenuHost(
        plugin,
        inventories,
        sessionsByInventory,
        renderedItems,
        pendingAnvilInputs,
        viewFactory,
    )
    public val runtime: MenuRuntime<Player, ItemStack> = MenuRuntime(host) { failure ->
        plugin.logger.severe("Qavlen menu operation failed: ${failure.message}")
    }

    init {
        plugin.server.pluginManager.registerEvents(this, plugin)
    }

    /** Opens the menu for the given player. The specification is shared; values and pages are not. */
    public fun open(player: Player, menu: MenuSpec<Player, ItemStack>): MenuSession<Player, ItemStack> =
        runtime.open(player, menu)

    /** Opens a native Paper inventory view with its platform interactions left enabled. */
    public fun openNative(
        player: Player,
        type: MenuType,
        title: Component,
    ): java.util.concurrent.CompletableFuture<InventoryView> {
        val result = java.util.concurrent.CompletableFuture<InventoryView>()
        val task = player.scheduler.run(
            plugin,
            {
                runCatching { type.create(player, title).also(player::openInventory) }
                    .onSuccess(result::complete)
                    .onFailure(result::completeExceptionally)
            },
            { result.cancel(false) },
        )
        if (task == null) result.cancel(false)
        return result
    }

    /** Requests one native chat message without broadcasting it. */
    override fun request(player: Player, prompt: Component, complete: (String) -> Unit, cancel: () -> Unit): Unit =
        chatInput.request(player, prompt, complete, cancel)

    /** Opens the native Paper anvil text field and restores this adapter's menu when it completes. */
    override fun requestAnvil(
        player: Player,
        title: Component,
        initialText: String,
        complete: (String) -> Unit,
        cancel: () -> Unit,
    ): Boolean {
        val input = PaperAnvilInput(complete, cancel)
        val replaced = pendingAnvilInputs.put(player.uniqueId, input)
        replaced?.cancel()
        val task = player.scheduler.run(
            plugin,
            {
                if (pendingAnvilInputs[player.uniqueId] !== input || input.isFinished) return@run
                runCatching {
                    val view = anvilViewFactory(player, title)
                    val session = runtime.session(player)
                    val previousView = session?.let { inventories[it]?.view }
                    input.activate(view, session, previousView)
                    replaced?.view?.topInventory?.clear(0)
                    view.topInventory.setItem(0, anvilItemFactory(initialText))
                    player.openInventory(view)
                }.onFailure { failure ->
                    if (pendingAnvilInputs.remove(player.uniqueId, input)) input.cancel()
                    plugin.logger.severe("Unable to open native anvil input: ${failure.message}")
                }
            },
            {
                if (pendingAnvilInputs.remove(player.uniqueId, input)) input.cancel()
            },
        )
        if (task == null && pendingAnvilInputs.remove(player.uniqueId, input)) input.cancel()
        return task != null
    }

    /** Java-friendly text prompt overload. */
    @JvmOverloads
    public fun requestText(
        player: Player,
        prompt: Component,
        complete: java.util.function.Consumer<String>,
        cancel: Runnable = Runnable {},
    ): Unit = request(player, prompt, complete::accept, cancel::run)

    /** Java-friendly native anvil prompt. Returns false when no native input is available. */
    public fun requestAnvilText(
        player: Player,
        title: Component,
        initialText: String,
        complete: java.util.function.Consumer<String>,
        cancel: Runnable = Runnable {},
    ): Boolean = requestAnvil(player, title, initialText, complete::accept, cancel::run)

    /** Shows a native Paper confirmation dialog. Dialog callbacks run on the player's entity scheduler. */
    public fun showConfirmation(
        player: Player,
        title: Component,
        message: Component,
        confirmLabel: Component,
        cancelLabel: Component,
        onConfirm: Runnable,
        onCancel: Runnable,
    ) {
        player.scheduler.run(
            plugin,
            {
                val callbackOptions = ClickCallback.Options.builder().uses(1).lifetime(Duration.ofMinutes(5)).build()
                fun button(label: Component, action: Runnable): ActionButton = ActionButton.builder(label)
                    .action(
                        DialogAction.customClick(
                            DialogActionCallback { _, audience ->
                                val viewer = audience as? Player ?: return@DialogActionCallback
                                viewer.scheduler.run(plugin, { action.run() }, null)
                            },
                            callbackOptions,
                        ),
                    )
                    .build()

                val dialog = Dialog.create { factory ->
                    factory.empty()
                        .base(DialogBase.builder(title).body(listOf(DialogBody.plainMessage(message))).build())
                        .type(DialogType.confirmation(button(confirmLabel, onConfirm), button(cancelLabel, onCancel)))
                }
                player.showDialog(dialog)
            },
            null,
        )
    }

    /** Cancels the viewer's pending text request. */
    override fun cancel(player: Player) {
        chatInput.cancel(player)
        val input = pendingAnvilInputs.remove(player.uniqueId) ?: return
        try {
            input.cancel()
        } finally {
            restoreMenu(player, input)
        }
    }

    @EventHandler
    public fun onClick(event: InventoryClickEvent) {
        val anvilInput = pendingAnvilInputs[event.whoClicked.uniqueId]
        if (anvilInput?.view != null && event.view === anvilInput.view) {
            event.isCancelled = true
            if (event.rawSlot == 2) {
                val value = (event.view as? AnvilView)?.renameText.orEmpty()
                if (pendingAnvilInputs.remove(event.whoClicked.uniqueId, anvilInput)) {
                    event.view.topInventory.clear(0)
                    try {
                        anvilInput.complete(value)
                    } finally {
                        restoreMenu(event.whoClicked as Player, anvilInput)
                    }
                }
            }
            return
        }
        val session = sessionsByInventory[event.view.topInventory] ?: return
        event.isCancelled = true
        if (event.clickedInventory !== event.view.topInventory) return
        val player = event.whoClicked as Player
        val active = inventories[session] ?: return
        if (runtime.session(player) !== session || session.current !== active.spec || active.view !== event.view) return
        val button = when (event.click) {
            ClickType.LEFT -> MenuButton.LEFT
            ClickType.RIGHT -> MenuButton.RIGHT
            ClickType.SHIFT_LEFT -> MenuButton.SHIFT_LEFT
            ClickType.SHIFT_RIGHT -> MenuButton.SHIFT_RIGHT
            ClickType.MIDDLE -> MenuButton.MIDDLE
            ClickType.DOUBLE_CLICK -> MenuButton.DOUBLE
            ClickType.DROP -> MenuButton.DROP
            ClickType.CONTROL_DROP -> MenuButton.CONTROL_DROP
            ClickType.NUMBER_KEY -> MenuButton.HOTBAR_SWAP
            ClickType.SWAP_OFFHAND -> MenuButton.OFFHAND_SWAP
            else -> MenuButton.OTHER
        }
        val hotbarSlot = event.hotbarButton.takeIf { event.click == ClickType.NUMBER_KEY }
        runtime.click(player, event.slot, button, hotbarSlot)
    }

    @EventHandler
    public fun onDrag(event: InventoryDragEvent) {
        val top = event.view.topInventory
        val isManaged = sessionsByInventory.containsKey(top) ||
            pendingAnvilInputs[event.whoClicked.uniqueId]?.view === event.view
        if (isManaged && event.rawSlots.any { it < top.size }) {
            event.isCancelled = true
        }
    }

    @EventHandler
    public fun onClose(event: InventoryCloseEvent) {
        val pendingInput = pendingAnvilInputs[event.player.uniqueId]
        if (pendingInput?.previousView?.topInventory === event.inventory) return
        if (pendingInput?.view?.topInventory === event.inventory) {
            closeAnvilInput(event, pendingInput)
            return
        }
        val session = sessionsByInventory[event.inventory] ?: return
        release(event.player as Player, session)
    }

    private fun closeAnvilInput(event: InventoryCloseEvent, input: PaperAnvilInput) {
        if (!pendingAnvilInputs.remove(event.player.uniqueId, input)) return
        val player = event.player as Player
        event.inventory.clear(0)
        try {
            input.cancel()
        } finally {
            if (event.reason == InventoryCloseEvent.Reason.PLAYER) {
                restoreMenu(player, input)
            } else {
                input.session?.let { release(player, it) }
            }
        }
    }

    @EventHandler
    public fun onQuit(event: PlayerQuitEvent) {
        chatInput.cancel(event.player)
        pendingAnvilInputs.remove(event.player.uniqueId)?.let { input ->
            input.view?.topInventory?.clear(0)
            input.cancel()
            input.session?.let { release(event.player, it) }
        }
        sessionsByInventory[event.player.openInventory.topInventory]?.let { release(event.player, it) }
        runtime.close(event.player)
    }

    override fun close() {
        inventories.forEach { (session, active) ->
            host.execute(
                session.player,
                Runnable {
                    if (session.player.openInventory === active.view) session.player.closeInventory()
                },
            )
        }
        pendingAnvilInputs.values.forEach { input ->
            input.view?.let { view ->
                val player = view.player as Player
                host.execute(
                    player,
                    Runnable {
                        view.topInventory.clear(0)
                        if (player.openInventory === view) player.closeInventory()
                    },
                )
            }
        }
        runtime.close()
        chatInput.close()
        pendingAnvilInputs.values.forEach(PaperAnvilInput::cancel)
        pendingAnvilInputs.clear()
        inventories.clear()
        sessionsByInventory.clear()
        renderedItems.clear()
        org.bukkit.event.HandlerList.unregisterAll(this)
    }

    private fun restoreMenu(player: Player, input: PaperAnvilInput) {
        val anvil = input.view ?: return
        player.scheduler.run(
            plugin,
            {
                anvil.topInventory.clear(0)
                if (pendingAnvilInputs.containsKey(player.uniqueId)) return@run
                val session = runtime.session(player)
                if (session != null) {
                    if (session === input.session) {
                        val active = inventories[session]
                        if (active != null && active.spec === session.current) player.openInventory(active.view)
                        runtime.refresh(player)
                    }
                } else if (player.openInventory === anvil) {
                    player.closeInventory()
                }
            },
            null,
        )
    }

    private fun release(player: Player, session: MenuSession<Player, ItemStack>) {
        if (runtime.session(player) === session) chatInput.cancel(player)
        inventories.remove(session)?.let { active -> sessionsByInventory.remove(active.view.topInventory, session) }
        renderedItems.remove(session)
        runtime.closedByPlayer(player, session)
    }
}

private class PaperAnvilInput(
    private val completeCallback: (String) -> Unit,
    private val cancelCallback: () -> Unit,
) {
    private val completed: java.util.concurrent.atomic.AtomicBoolean = java.util.concurrent.atomic.AtomicBoolean(false)

    @Volatile
    var view: InventoryView? = null
        private set

    @Volatile
    var session: MenuSession<Player, ItemStack>? = null
        private set

    @Volatile
    var previousView: InventoryView? = null
        private set

    val isFinished: Boolean get() = completed.get()

    fun activate(view: InventoryView, session: MenuSession<Player, ItemStack>?, previousView: InventoryView?) {
        this.view = view
        this.session = session
        this.previousView = previousView
    }

    fun complete(value: String) {
        if (completed.compareAndSet(false, true)) completeCallback(value)
    }

    fun cancel() {
        if (completed.compareAndSet(false, true)) cancelCallback()
    }
}

private class PaperMenuHost(
    private val plugin: Plugin,
    private val inventories: MutableMap<MenuSession<Player, ItemStack>, PaperMenuView>,
    private val sessionsByInventory: MutableMap<Inventory, MenuSession<Player, ItemStack>>,
    private val renderedItems: MutableMap<MenuSession<Player, ItemStack>, Map<Int, ItemStack>>,
    private val pendingAnvilInputs: Map<UUID, PaperAnvilInput>,
    private val viewFactory: (Player, MenuSpec<Player, ItemStack>) -> InventoryView,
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
        val input = pendingAnvilInputs[player.uniqueId]
        if (input?.view != null && input.session === session) return
        val active = inventories[session]?.takeIf { it.spec === spec }
            ?: viewFactory(player, spec).let { created ->
                renderedItems.remove(session)
                inventories.remove(session)?.let { previous ->
                    sessionsByInventory.remove(previous.view.topInventory, session)
                }
                PaperMenuView(spec, created).also { next ->
                    inventories[session] = next
                    sessionsByInventory[created.topInventory] = session
                }
            }
        val view = active.view
        val previousItems = renderedItems[session]
        val nextItems = mutableMapOf<Int, ItemStack>()
        for (slot in 0 until spec.size) {
            val item = items[slot]
            if (previousItems == null || previousItems[slot] != item) view.setItem(slot, item?.clone())
            item?.let { nextItems[slot] = it.clone() }
        }
        renderedItems[session] = nextItems
        if (player.openInventory !== view) player.openInventory(view)
    }

    override fun close(player: Player) {
        val view = player.openInventory
        if (sessionsByInventory.containsKey(view.topInventory) || pendingAnvilInputs[player.uniqueId]?.view === view) {
            player.closeInventory()
        }
    }

    override fun repeat(player: Player, ticks: Long, action: Runnable): AutoCloseable {
        val task = player.scheduler.runAtFixedRate(plugin, { action.run() }, null, ticks, ticks)
        return AutoCloseable { task?.cancel() }
    }
}

private data class PaperMenuView(val spec: MenuSpec<Player, ItemStack>, val view: InventoryView)

private fun createPaperMenuView(player: Player, spec: MenuSpec<Player, ItemStack>): InventoryView {
    if (spec.kind == MenuKind.HOPPER) return MenuType.HOPPER.create(player, spec.titleFor(player))
    val type = when (spec.rows) {
        1 -> MenuType.GENERIC_9X1
        2 -> MenuType.GENERIC_9X2
        3 -> MenuType.GENERIC_9X3
        4 -> MenuType.GENERIC_9X4
        5 -> MenuType.GENERIC_9X5
        6 -> MenuType.GENERIC_9X6
        else -> error("A chest menu must have one to six rows")
    }
    return type.builder().title(spec.titleFor(player)).build(player)
}

private fun createPaperAnvilView(player: Player, title: Component): InventoryView = MenuType.ANVIL.create(player, title)

private fun createAnvilInputItem(initialText: String): ItemStack = ItemStack(Material.PAPER).apply {
    editMeta { meta -> meta.customName(Component.text(initialText)) }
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
