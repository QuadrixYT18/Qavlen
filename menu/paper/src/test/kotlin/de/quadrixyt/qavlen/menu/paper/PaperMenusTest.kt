package de.quadrixyt.qavlen.menu.paper

import de.quadrixyt.qavlen.menu.MenuCapability
import de.quadrixyt.qavlen.menu.MenuSession
import io.papermc.paper.threadedregions.scheduler.EntityScheduler
import io.papermc.paper.threadedregions.scheduler.ScheduledTask
import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.Server
import org.bukkit.entity.Player
import org.bukkit.event.inventory.ClickType
import org.bukkit.event.inventory.InventoryAction
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.inventory.InventoryType
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder
import org.bukkit.inventory.InventoryView
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.view.AnvilView
import org.bukkit.plugin.Plugin
import org.bukkit.plugin.PluginManager
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.lang.reflect.Method
import java.lang.reflect.Proxy
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import java.util.function.Consumer
import java.util.logging.Logger

class PaperMenusTest {
    @Test
    fun `inventory protection and session replacement release platform resources`() {
        val clicks = AtomicInteger()
        val closes = AtomicInteger()
        var anvilResult: String? = null

        TestPaperPlatform().use { platform ->
            val oldSession = platform.menus.open(platform.player, platform.menu("old", clicks, closes))
            val oldView = platform.openView()
            assertTrue(
                platform.menus.requestAnvil(
                    platform.player,
                    Component.text("Search"),
                    "initial",
                    { value -> anvilResult = value },
                ),
            )
            val anvilView = platform.openView()
            platform.menus.onClose(InventoryCloseEvent(oldView, InventoryCloseEvent.Reason.OPEN_NEW))
            assertSame(oldSession, platform.menus.runtime.session(platform.player))
            platform.menus.runtime.refresh(platform.player)
            assertSame(anvilView, platform.openView())
            val submit = InventoryClickEvent(
                anvilView,
                InventoryType.SlotType.RESULT,
                2,
                ClickType.LEFT,
                InventoryAction.PICKUP_ALL,
            )
            platform.menus.onClick(submit)
            assertTrue(submit.isCancelled)
            assertEquals("typed input", anvilResult)
            assertSame(oldView, platform.openView())
            assertSame(oldSession, platform.menus.runtime.session(platform.player))
            platform.menus.onClose(InventoryCloseEvent(anvilView, InventoryCloseEvent.Reason.OPEN_NEW))
            assertEquals("typed input", anvilResult)

            assertTrue(MenuCapability.CHEST_MENUS in platform.menus.supportedCapabilities)
            assertTrue(MenuCapability.HOPPER_MENUS in platform.menus.supportedCapabilities)
            assertTrue(MenuCapability.NATIVE_INVENTORY_TYPES in platform.menus.supportedCapabilities)
            assertTrue(MenuCapability.NATIVE_ANVIL_INPUT in platform.menus.supportedCapabilities)
            assertTrue(MenuCapability.NATIVE_DIALOGS in platform.menus.supportedCapabilities)
            assertTrue(MenuCapability.NATIVE_CRAFTING in platform.menus.supportedCapabilities)
            assertTrue(MenuCapability.NATIVE_MERCHANT in platform.menus.supportedCapabilities)
            platform.assertClicksAreProtected(clicks)

            val newClicks = AtomicInteger()
            val newSession = platform.menus.open(platform.player, platform.menu("new", newClicks, closes))

            assertTrue(oldSession.isClosed)
            assertTrue(platform.firstRefreshTaskCancelled())
            val staleClick = click(oldView)
            platform.menus.onClick(staleClick)
            assertTrue(staleClick.isCancelled)
            assertEquals(0, newClicks.get())
            platform.menus.onClose(InventoryCloseEvent(oldView, InventoryCloseEvent.Reason.OPEN_NEW))
            assertSame(newSession, platform.menus.runtime.session(platform.player))
            assertFalse(newSession.isClosed)

            assertViewChangesAndCloses(platform, newSession)

            platform.menus.close()

            assertEquals(2, closes.get())
            assertTrue(platform.allRefreshTasksCancelled())
        }
    }

    private fun assertViewChangesAndCloses(platform: TestPaperPlatform, session: MenuSession<Player, ItemStack>) {
        val newView = platform.openView()
        session.open(PaperMenus.menu("new", Component.text("Same ID, different shape"), 2) {})
        assertEquals(18, platform.openView().topInventory.size)
        platform.menus.onClose(InventoryCloseEvent(newView, InventoryCloseEvent.Reason.OPEN_NEW))
        assertFalse(session.isClosed)
        assertTrue(session.back())
        platform.menus.onClose(InventoryCloseEvent(platform.openView(), InventoryCloseEvent.Reason.PLAYER))
        assertTrue(session.isClosed)
    }

    private fun click(view: InventoryView): InventoryClickEvent = InventoryClickEvent(
        view,
        InventoryType.SlotType.CONTAINER,
        0,
        ClickType.LEFT,
        InventoryAction.PICKUP_ALL,
    )
}

private class TestPaperPlatform : AutoCloseable {
    private val scheduler: TestEntityScheduler = TestEntityScheduler()
    private val bottomInventory: Inventory = inventoryProxy(null, 36)
    private val inventoryWrites: AtomicInteger = AtomicInteger()
    val inventoryWriteCount: Int get() = inventoryWrites.get()
    var topInventory: Inventory? = null
        private set
    val player: Player = createPlayer()
    private var currentView: InventoryView = viewProxy(player, bottomInventory, bottomInventory)
    private val server: Server = createServer()
    private val plugin: Plugin = createPlugin()
    val menus: PaperMenus

    init {
        Bukkit.setServer(server)
        menus = PaperMenus(plugin, ::createMenuView, ::createAnvilView) { TestItemStack() }
    }

    fun menu(id: String, clicks: AtomicInteger?, closes: AtomicInteger) =
        PaperMenus.menu(id, Component.text(id), 1) {
            if (clicks != null) item(0, TestItemStack()) { clicks.incrementAndGet() }
            refreshEvery(5)
            onClose { closes.incrementAndGet() }
        }

    fun openView(): InventoryView = currentView

    private fun createMenuView(player: Player, spec: de.quadrixyt.qavlen.menu.MenuSpec<Player, ItemStack>): InventoryView {
        val inventory = inventoryProxy(null, spec.size) { inventoryWrites.incrementAndGet() }
            .also { topInventory = it }
        return viewProxy(player, inventory, bottomInventory).also { currentView = it }
    }

    private fun createAnvilView(player: Player, title: Component): InventoryView {
        val inventory = inventoryProxy(null, 3)
        return proxy(AnvilView::class.java) { method, arguments ->
            when (method.name) {
                "getTopInventory" -> inventory
                "getBottomInventory" -> bottomInventory
                "getPlayer" -> player
                "getRenameText" -> "typed input"
                "getType" -> InventoryType.ANVIL
                "getInventory" -> if ((arguments!![0] as Int) < inventory.size) inventory else bottomInventory
                "getTitle", "getOriginalTitle" -> title.toString()
                else -> defaultValue(method.returnType)
            }
        }
    }

    fun firstRefreshTaskCancelled(): Boolean = scheduler.firstRefreshTaskCancelled()

    fun allRefreshTasksCancelled(): Boolean = scheduler.allRefreshTasksCancelled()

    fun assertClicksAreProtected(clicks: AtomicInteger) {
        val writesBeforeClick = inventoryWriteCount
        val topClick = InventoryClickEvent(
            currentView,
            InventoryType.SlotType.CONTAINER,
            0,
            ClickType.LEFT,
            InventoryAction.PICKUP_ALL,
        )
        menus.onClick(topClick)
        assertTrue(topClick.isCancelled)
        assertEquals(1, clicks.get())
        assertEquals(writesBeforeClick, inventoryWriteCount)

        val playerInventoryClick = InventoryClickEvent(
            currentView,
            InventoryType.SlotType.CONTAINER,
            9,
            ClickType.SHIFT_LEFT,
            InventoryAction.MOVE_TO_OTHER_INVENTORY,
        )
        menus.onClick(playerInventoryClick)
        assertTrue(playerInventoryClick.isCancelled)
        assertEquals(1, clicks.get())

        val drag = InventoryDragEvent(
            currentView,
            TestItemStack(),
            TestItemStack(),
            false,
            mapOf(0 to TestItemStack()),
        )
        menus.onDrag(drag)
        assertTrue(drag.isCancelled)
    }

    override fun close() {
        menus.close()
    }

    private fun createServer(): Server = proxy(Server::class.java) { method, arguments ->
        when (method.name) {
            "getPluginManager" -> proxy(PluginManager::class.java) { _, _ -> null }
            "createInventory" -> inventoryProxy(arguments!![0] as InventoryHolder, arguments[1] as Int)
                .also { topInventory = it }
            "getName" -> "Paper test server"
            "getLogger" -> Logger.getLogger("PaperMenusTest")
            else -> defaultValue(method.returnType)
        }
    }

    private fun createPlugin(): Plugin = proxy(Plugin::class.java) { method, _ ->
        when (method.name) {
            "getServer" -> server
            "getLogger" -> Logger.getLogger("PaperMenusTest")
            "getName" -> "PaperMenusTest"
            else -> defaultValue(method.returnType)
        }
    }

    private fun createPlayer(): Player {
        val playerReference = AtomicReference<Player>()
        val testPlayer = proxy(Player::class.java) { method, arguments ->
            when (method.name) {
                "getUniqueId" -> UUID(0, 1)
                "getName" -> "viewer"
                "getScheduler" -> scheduler.proxy
                "getOpenInventory" -> currentView
                "openInventory" -> null.also { currentView = arguments!![0] as InventoryView }
                "closeInventory" -> null.also {
                    currentView = viewProxy(checkNotNull(playerReference.get()), bottomInventory, bottomInventory)
                }
                else -> defaultValue(method.returnType)
            }
        }
        playerReference.set(testPlayer)
        return testPlayer
    }

    private class TestEntityScheduler {
        private val repeatingTasks: MutableList<TestScheduledTask> = mutableListOf()
        val proxy: EntityScheduler = object : EntityScheduler {
            override fun execute(plugin: Plugin, run: Runnable, retired: Runnable?, delay: Long): Boolean {
                run.run()
                return true
            }

            override fun run(
                plugin: Plugin,
                task: Consumer<ScheduledTask>,
                retired: Runnable?,
            ): ScheduledTask = newTask().also { task.accept(it.proxy) }.proxy

            override fun runDelayed(
                plugin: Plugin,
                task: Consumer<ScheduledTask>,
                retired: Runnable?,
                delay: Long,
            ): ScheduledTask = run(plugin, task, retired)

            override fun runAtFixedRate(
                plugin: Plugin,
                task: Consumer<ScheduledTask>,
                retired: Runnable?,
                initialDelay: Long,
                period: Long,
            ): ScheduledTask = newTask().also(repeatingTasks::add).proxy
        }

        fun firstRefreshTaskCancelled(): Boolean = repeatingTasks.first().cancelled

        fun allRefreshTasksCancelled(): Boolean = repeatingTasks.all { it.cancelled }

        private fun newTask(): TestScheduledTask = TestScheduledTask()
    }

    private class TestScheduledTask {
        var cancelled: Boolean = false
        val proxy: ScheduledTask = proxy(ScheduledTask::class.java) { method, _ ->
            when (method.name) {
                "cancel" -> null.also { cancelled = true }
                "isCancelled" -> cancelled
                else -> defaultValue(method.returnType)
            }
        }
    }
}

private class TestItemStack : ItemStack()

private fun inventoryProxy(holder: InventoryHolder?, size: Int, onSet: () -> Unit = {}): Inventory {
    val items = mutableMapOf<Int, ItemStack?>()
    return proxy(Inventory::class.java) { method, arguments ->
        when (method.name) {
            "getHolder" -> holder
            "getSize" -> size
            "getType" -> InventoryType.CHEST
            "setItem" -> null.also {
                onSet()
                items[arguments!![0] as Int] = arguments[1] as ItemStack?
            }
            "getItem" -> items[arguments!![0] as Int]
            else -> defaultValue(method.returnType)
        }
    }
}

private fun viewProxy(player: Player, top: Inventory, bottom: Inventory): InventoryView =
    proxy(InventoryView::class.java) { method, arguments ->
        when (method.name) {
            "getTopInventory" -> top
            "getBottomInventory" -> bottom
            "getPlayer" -> player
            "getType" -> InventoryType.CHEST
            "getInventory" -> if ((arguments!![0] as Int) < top.size) top else bottom
            "convertSlot" -> (arguments!![0] as Int).let { if (it < top.size) it else it - top.size }
            "getTitle", "getOriginalTitle" -> "Test menu"
            else -> defaultValue(method.returnType)
        }
    }

private fun <T> proxy(type: Class<T>, handler: (Method, Array<out Any?>?) -> Any?): T =
    type.cast(
        Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { instance, method, arguments ->
            when (method.name) {
                "equals" -> instance === arguments?.firstOrNull()
                "hashCode" -> System.identityHashCode(instance)
                "toString" -> "Test ${type.simpleName}"
                else -> handler(method, arguments)
            }
        },
    )

private fun defaultValue(type: Class<*>): Any? = when (type) {
    java.lang.Boolean.TYPE -> false
    java.lang.Byte.TYPE -> 0.toByte()
    java.lang.Short.TYPE -> 0.toShort()
    java.lang.Integer.TYPE -> 0
    java.lang.Long.TYPE -> 0L
    java.lang.Float.TYPE -> 0f
    java.lang.Double.TYPE -> 0.0
    java.lang.Character.TYPE -> '\u0000'
    else -> null
}
