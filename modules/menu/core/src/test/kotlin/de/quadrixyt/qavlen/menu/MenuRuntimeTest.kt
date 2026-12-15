package de.quadrixyt.qavlen.menu

import net.kyori.adventure.text.Component
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.CompletableFuture
import java.util.concurrent.atomic.AtomicInteger

class MenuRuntimeTest {
    @Test
    fun `sessions keep values and navigation isolated per player`() {
        val host = RecordingHost()
        val runtime = MenuRuntime<String, String>(host)
        val root = menu<String, String>("root", Component.text("Root"), 1) {}
        val child = menu<String, String>("child", Component.text("Child"), 1) {}
        val first = runtime.open("one", root)
        val second = runtime.open("two", root)
        first.put("selected", "red")
        first.open(child)

        assertEquals(2, first.depth)
        assertEquals(1, second.depth)
        assertEquals("red", first.state.values["selected"])
        assertTrue(second.state.values.isEmpty())
        assertTrue(first.back())
        assertEquals("root", first.current.id)
        runtime.close()
    }

    @Test
    fun `navigation restores the previous menu page and count`() {
        val host = RecordingHost()
        val runtime = MenuRuntime<String, String>(host)
        val root = menu<String, String>("paged-root", Component.text("Root"), 1) {}
        val child = menu<String, String>("paged-child", Component.text("Child"), 1) {}
        val session = runtime.open("one", root)
        session.page(3, 5)
        session.open(child)

        assertEquals(0, session.state.page)
        assertEquals(1, session.state.pageCount)
        session.back()

        assertEquals(3, session.state.page)
        assertEquals(5, session.state.pageCount)
        runtime.close()
    }

    @Test
    fun `typed session keys preserve type and viewer isolation`() {
        val host = RecordingHost()
        val runtime = MenuRuntime<String, String>(host)
        val selected = menuKey<String>("selected")
        val definition = menu<String, String>("typed-state", Component.text("Typed state"), 1) {}
        val first = runtime.open("one", definition)
        val second = runtime.open("two", definition)
        first.put(selected, "blue")

        assertEquals("blue", first.get(selected))
        assertEquals(null, second.get(selected))
        runtime.close()
    }

    @Test
    fun `session close releases its player resources`() {
        val host = RecordingHost()
        val runtime = MenuRuntime<String, String>(host)
        val root = menu<String, String>("root-close", Component.text("Root"), 1) { refreshEvery(5) }
        val session = runtime.open("one", root)

        session.close()

        assertTrue(session.isClosed)
        assertEquals(0, host.activeRefreshes)
        assertEquals(1, host.inventoryCloses)
        assertEquals(null, runtime.session("one"))
        runtime.close()
    }

    @Test
    fun `session state changes rerender dynamic items`() {
        val host = RecordingHost()
        val runtime = MenuRuntime<String, String>(host)
        val definition = menu<String, String>("state", Component.text("State"), 1) {
            slot(
                0,
                MenuItemProvider { _, state ->
                    CompletableFuture.completedFuture(state.values["label"] as String?)
                },
            )
        }
        val session = runtime.open("one", definition)

        session.put("label", "Ready")

        assertEquals("Ready", host.renders.last()[0])
        runtime.close()
    }

    @Test
    fun `page sources filter sort and render the selected page`() {
        val host = RecordingHost()
        val runtime = MenuRuntime<String, String>(host)
        val pages = MenuPages(listOf("pear", "apple", "plum", "peach", "banana"), 2)
            .filter { it.startsWith("p") }
            .sort(compareBy(String::lowercase))
        val definition = menu<String, String>("page-source", Component.text("Items"), 1) {
            pageItems(listOf(0, 1), pages) { _, value -> value }
        }

        val session = runtime.open("one", definition)
        assertEquals(2, session.state.pageCount)
        assertEquals(mapOf(0 to "peach", 1 to "pear"), host.latestByPlayer["one"])

        session.page(1, pages.pageCount)

        assertEquals(mapOf(0 to "plum"), host.latestByPlayer["one"])
        runtime.close()
    }

    @Test
    fun `asynchronous page providers load only the active page and update page count`() {
        val host = RecordingHost()
        val runtime = MenuRuntime<String, String>(host)
        val source = MenuPageSource<String, String> { _, page, _, _ ->
            CompletableFuture.completedFuture(
                MenuPage(if (page == 0) listOf("first", "second") else listOf("third"), 2),
            )
        }
        val definition = menu<String, String>("async-pages", Component.text("Items"), 1) {
            pagination(listOf(0, 1), 2, source) { _, value -> value }
        }

        val session = runtime.open("one", definition)
        assertEquals(2, session.state.pageCount)
        assertEquals(mapOf(0 to "first", 1 to "second"), host.latestByPlayer["one"])

        session.page(1, session.state.pageCount)

        assertEquals(mapOf(0 to "third"), host.latestByPlayer["one"])
        runtime.close()
    }

    @Test
    fun `stale asynchronous page result cannot overwrite a newer session state`() {
        val host = RecordingHost()
        val runtime = MenuRuntime<String, String>(host)
        val requests = mutableListOf<CompletableFuture<MenuPage<String>>>()
        val source = MenuPageSource<String, String> { _, _, _, _ ->
            CompletableFuture<MenuPage<String>>().also(requests::add)
        }
        val definition = menu<String, String>("stale-pages", Component.text("Items"), 1) {
            pagination(listOf(0), 1, source) { _, value -> value }
        }
        val session = runtime.open("one", definition)

        session.page(3, 4)
        requests.first().complete(MenuPage(listOf("stale"), 2))

        assertEquals(4, session.state.pageCount)
        assertEquals(3, session.state.page)
        assertEquals(null, host.latestByPlayer["one"]?.get(0))
        runtime.close()
    }

    @Test
    fun `page source cancellation is forwarded when session state changes`() {
        val host = RecordingHost()
        val runtime = MenuRuntime<String, String>(host)
        val cancellations = AtomicInteger()
        val requests = mutableListOf<CompletableFuture<MenuPage<String>>>()
        val source = object : MenuPageSource<String, String> {
            override fun load(
                player: String,
                page: Int,
                pageSize: Int,
                state: MenuState,
            ): CompletableFuture<MenuPage<String>> = CompletableFuture<MenuPage<String>>().also(requests::add)

            override fun cancel(player: String, pending: java.util.concurrent.CompletionStage<MenuPage<String>>) {
                cancellations.incrementAndGet()
            }
        }
        val definition = menu<String, String>("cancel-pages", Component.text("Items"), 1) {
            pagination(listOf(0), 1, source) { _, value -> value }
        }
        val session = runtime.open("one", definition)

        session.put("filter", "updated")

        assertEquals(1, cancellations.get())
        requests.last().complete(MenuPage(listOf("current"), 1))
        assertEquals("current", host.latestByPlayer["one"]?.get(0))
        runtime.close()
    }

    @Test
    fun `periodic refresh waits for a pending page before loading again`() {
        val host = RecordingHost()
        val runtime = MenuRuntime<String, String>(host)
        val requests = mutableListOf<CompletableFuture<MenuPage<String>>>()
        val source = MenuPageSource<String, String> { _, _, _, _ ->
            CompletableFuture<MenuPage<String>>().also(requests::add)
        }
        val spec = menu<String, String>("timed-pages", Component.text("Items"), 1) {
            pagination(listOf(0), 1, source) { _, value -> value }
            refreshEvery(5)
        }
        runtime.open("one", spec)

        host.tickRefresh()
        host.tickRefresh()
        assertEquals(1, requests.size)
        requests.single().complete(MenuPage(listOf("loaded"), 1))
        assertEquals("loaded", host.latestByPlayer["one"]?.get(0))

        host.tickRefresh()
        assertEquals(2, requests.size)
        runtime.close()
    }

    @Test
    fun `animation frames advance and stop or loop according to configuration`() {
        val looping = MenuAnimation(listOf("one", "two"), intervalTicks = 3)
        val ending = MenuAnimation(listOf("one", "two"), intervalTicks = 3, loop = false)

        assertEquals("one", looping.frameAt(2))
        assertEquals("two", looping.frameAt(3))
        assertEquals("one", looping.frameAt(6))
        assertEquals("two", ending.frameAt(30))
    }

    @Test
    fun `multiple animations share the fastest required refresh interval`() {
        val definition = menu<String, String>("multiple-animations", Component.text("Animation"), 1) {
            animate(0, MenuAnimation(listOf("a", "b"), intervalTicks = 8), "slow")
            animate(1, MenuAnimation(listOf("c", "d"), intervalTicks = 3), "fast")
        }

        assertEquals(3L, definition.refreshTicks)
    }

    @Test
    fun `session controls pause resume stop and restart animations`() {
        val host = RecordingHost()
        val runtime = MenuRuntime<String, String>(host)
        val animation = MenuAnimation(listOf("first", "last"), intervalTicks = 10_000)
        val definition = menu<String, String>("controlled-animation", Component.text("Animation"), 1) {
            animate(0, animation, "spinner")
        }
        val session = runtime.open("one", definition)

        session.pauseAnimation("spinner")
        assertTrue("qavlen.animation.spinner.pausedAt" in session.state.values)
        session.resumeAnimation("spinner")
        assertFalse("qavlen.animation.spinner.pausedAt" in session.state.values)
        session.stopAnimation("spinner")
        assertEquals("last", host.latestByPlayer["one"]?.get(0))
        session.startAnimation("spinner")
        assertEquals("first", host.latestByPlayer["one"]?.get(0))
        runtime.close()
    }

    @Test
    fun `hopper menus expose exactly five configurable slots`() {
        val definition = menu<String, String>("hopper", Component.text("Hopper"), 1) {
            kind(MenuKind.HOPPER)
            item(4, "last")
        }

        assertEquals(MenuKind.HOPPER, definition.kind)
        assertEquals(5, definition.size)
        assertThrows(IllegalArgumentException::class.java) {
            MenuLayout(1, listOf(5), size = 5)
        }
    }

    @Test
    fun `toggle state and items are isolated per viewer`() {
        val host = RecordingHost()
        val runtime = MenuRuntime<String, String>(host)
        val definition = menu<String, String>("toggle", Component.text("Toggle"), 1) {
            toggle(0, "enabled", "Enabled", "Disabled")
        }
        val first = runtime.open("one", definition)
        runtime.open("two", definition)

        runtime.click("one", 0, MenuButton.LEFT)

        assertEquals("Enabled", host.latestByPlayer["one"]?.get(0))
        assertEquals("Disabled", host.latestByPlayer["two"]?.get(0))
        assertEquals(true, first.state.values["enabled"])
        runtime.close()
    }

    @Test
    fun `asynchronous item source renders on host and stale renders are discarded`() {
        val host = RecordingHost()
        val runtime = MenuRuntime<String, String>(host)
        val pending = CompletableFuture<String?>()
        val spec = menu<String, String>("async", Component.text("Async"), 1) {
            slot(
                0,
                object : MenuItemProvider<String, String> {
                    override fun item(
                        player: String,
                        state: MenuState,
                    ): java.util.concurrent.CompletionStage<String?> = pending

                    override fun cancel(player: String, pending: java.util.concurrent.CompletionStage<String?>) {
                        pending.toCompletableFuture().cancel(true)
                    }
                },
            )
        }
        val session = runtime.open("player", spec)
        assertTrue(host.renders.isEmpty())
        runtime.close("player")
        assertTrue(pending.isCancelled)
        pending.complete("late")
        assertTrue(host.renders.isEmpty())
        assertTrue(session.isClosed)
    }

    @Test
    fun `pagination filters and sorts without modifying source items`() {
        val pages = MenuPages(listOf(5, 1, 4, 2, 3), pageSize = 2)
            .filter { it % 2 == 1 }
            .sort(compareBy { it })

        assertEquals(listOf(1, 3, 5), pages.items)
        assertEquals(2, pages.pageCount)
        assertEquals(listOf(5), pages.page(99))
        assertFalse(pages.page(-1).isEmpty())
    }

    @Test
    fun `layout templates retain declared content and decoration slots`() {
        val layout = MenuLayout(rows = 2, contentSlots = listOf(10, 11), decorationSlots = setOf(0, 8))
        val template = MenuTemplate<String, String>(layout) {
            item(0, "frame")
        }
        val spec = menu("template", Component.text("Template"), template) {
            item(10, "first")
        }

        assertEquals(listOf(10, 11), spec.layout.contentSlots)
        assertEquals(setOf(0, 8), spec.layout.decorationSlots)
        assertEquals(setOf(0, 10), spec.slots.keys)
    }

    @Test
    fun `components can be reused across immutable menu definitions`() {
        val component = MenuComponent<String, String> { builder -> builder.item(0, "shared component") }
        val first = menu<String, String>("component-one", Component.text("One"), 1) {
            component(component)
        }
        val second = menu<String, String>("component-two", Component.text("Two"), 1) {
            component(component)
        }

        assertEquals("shared component", first.slots.getValue(0).item.item("viewer", MenuState()).toCompletableFuture().get())
        assertEquals("shared component", second.slots.getValue(0).item.item("viewer", MenuState()).toCompletableFuture().get())
    }

    @Test
    fun `layout patterns map content decoration and unavailable slots`() {
        val layout = MenuLayout.fromPattern("#########", "#.......#", "##-..-###")

        assertEquals(27, layout.size)
        assertEquals((10..16).toList() + listOf(21, 22), layout.contentSlots)
        assertEquals((0..8).toSet() + setOf(9, 17, 18, 19, 24, 25, 26), layout.decorationSlots)
        assertThrows(IllegalArgumentException::class.java) {
            MenuLayout.fromPattern("########", "#.......#")
        }
    }

    @Test
    fun `disabled slots do not invoke actions and enabled actions refresh the session`() {
        val host = RecordingHost()
        val runtime = MenuRuntime<String, String>(host)
        var invocations = 0
        val spec = menu<String, String>("actions", Component.text("Actions"), 1) {
            slot(0) {
                itemFrom(MenuItemProvider { _, _ -> CompletableFuture.completedFuture("button") })
                enabledIf { it == "allowed" }
                onClick { invocations++ }
            }
        }
        runtime.open("blocked", spec)
        runtime.open("allowed", spec)
        val rendersBeforeClick = host.renders.size

        runtime.click("blocked", 0, MenuButton.LEFT)
        runtime.click("allowed", 0, MenuButton.LEFT)

        assertEquals(1, invocations)
        assertTrue(host.renders.size > rendersBeforeClick)
        runtime.close()
    }

    @Test
    fun `asynchronous click action refreshes only after it completes`() {
        val host = RecordingHost()
        val runtime = MenuRuntime<String, String>(host)
        val action = CompletableFuture<Unit>()
        val spec = menu<String, String>("async-action", Component.text("Async action"), 1) {
            slotAsync(
                0,
                MenuItemProvider { _, _ -> CompletableFuture.completedFuture("button") },
                action = MenuAction { action },
            )
        }
        runtime.open("player", spec)
        val rendersBeforeClick = host.renders.size

        runtime.click("player", 0, MenuButton.LEFT)
        assertEquals(rendersBeforeClick, host.renders.size)

        action.complete(Unit)
        assertTrue(host.renders.size > rendersBeforeClick)
        runtime.close()
    }

    @Test
    fun `late click completion does not refresh a replacement session`() {
        val host = RecordingHost()
        val runtime = MenuRuntime<String, String>(host)
        val action = CompletableFuture<Unit>()
        val oldMenu = menu<String, String>("old", Component.text("Old"), 1) {
            slotAsync(
                0,
                MenuItemProvider { _, _ -> CompletableFuture.completedFuture("old-button") },
                action = MenuAction { action },
            )
        }
        val replacement = menu<String, String>("replacement", Component.text("Replacement"), 1) {}

        runtime.open("player", oldMenu)
        runtime.click("player", 0, MenuButton.LEFT)
        runtime.open("player", replacement)
        val rendersAfterReplacement = host.renders.size

        action.complete(Unit)

        assertEquals(rendersAfterReplacement, host.renders.size)
        runtime.close()
    }

    @Test
    fun `replacing and closing a session releases its refresh task and calls close once`() {
        val host = RecordingHost()
        val runtime = MenuRuntime<String, String>(host)
        var closed = 0
        val spec = menu<String, String>("refresh", Component.text("Refresh"), 1) {
            refreshEvery(5)
            onClose { closed++ }
        }

        runtime.open("player", spec)
        assertEquals(1, host.activeRefreshes)
        runtime.open("player", spec)
        assertEquals(1, host.activeRefreshes)
        runtime.close("player")

        assertEquals(0, host.activeRefreshes)
        assertEquals(2, closed)
    }

    @Test
    fun `navigation replaces periodic refresh with the current menu interval`() {
        val host = RecordingHost()
        val runtime = MenuRuntime<String, String>(host)
        val root = menu<String, String>("root-refresh", Component.text("Root"), 1) { refreshEvery(5) }
        val child = menu<String, String>("child-refresh", Component.text("Child"), 1) { refreshEvery(2) }
        runtime.open("player", root)

        runtime.push("player", child)
        assertEquals(2L, host.refreshIntervals.last())
        assertEquals(1, host.activeRefreshes)

        runtime.back("player")
        assertEquals(5L, host.refreshIntervals.last())
        assertEquals(1, host.activeRefreshes)
        runtime.close()
    }

    private class RecordingHost : MenuHost<String, String> {
        val renders: MutableList<Map<Int, String?>> = mutableListOf()
        val latestByPlayer: MutableMap<String, Map<Int, String?>> = mutableMapOf()
        val refreshIntervals: MutableList<Long> = mutableListOf()
        private val refreshActions: MutableList<Runnable> = mutableListOf()
        var activeRefreshes: Int = 0
        var inventoryCloses: Int = 0
        override fun execute(player: String, action: Runnable) {
            action.run()
        }
        override fun render(player: String, spec: MenuSpec<String, String>, session: MenuSession<String, String>, items: Map<Int, String?>) {
            renders.add(items)
            latestByPlayer[player] = items
        }
        override fun close(player: String) {
            inventoryCloses++
        }
        override fun repeat(player: String, ticks: Long, action: Runnable): AutoCloseable {
            activeRefreshes++
            refreshIntervals.add(ticks)
            refreshActions.add(action)
            return AutoCloseable {
                activeRefreshes--
                refreshActions.remove(action)
            }
        }

        fun tickRefresh() = refreshActions.toList().forEach(Runnable::run)
    }
}
