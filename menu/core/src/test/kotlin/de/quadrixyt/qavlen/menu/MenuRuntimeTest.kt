package de.quadrixyt.qavlen.menu

import net.kyori.adventure.text.Component
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.concurrent.CompletableFuture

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
        runtime.push("one", child)

        assertEquals(2, first.depth)
        assertEquals(1, second.depth)
        assertEquals("red", first.state.values["selected"])
        assertTrue(second.state.values.isEmpty())
        assertTrue(runtime.back("one"))
        assertEquals("root", first.current.id)
        runtime.close()
    }

    @Test
    fun `asynchronous item source renders on host and stale renders are discarded`() {
        val host = RecordingHost()
        val runtime = MenuRuntime<String, String>(host)
        val pending = CompletableFuture<String?>()
        val spec = menu<String, String>("async", Component.text("Async"), 1) {
            slot(0, MenuItemProvider { _, _ -> pending })
        }
        val session = runtime.open("player", spec)
        assertTrue(host.renders.isEmpty())
        runtime.close("player")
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
    fun `disabled slots do not invoke actions and enabled actions refresh the session`() {
        val host = RecordingHost()
        val runtime = MenuRuntime<String, String>(host)
        var invocations = 0
        val spec = menu<String, String>("actions", Component.text("Actions"), 1) {
            slot(
                index = 0,
                item = MenuItemProvider { _, _ -> CompletableFuture.completedFuture("button") },
                enabled = { it == "allowed" },
            ) { invocations++ }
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
        val refreshIntervals: MutableList<Long> = mutableListOf()
        var activeRefreshes: Int = 0
        override fun execute(player: String, action: Runnable) {
            action.run()
        }
        override fun render(player: String, spec: MenuSpec<String, String>, session: MenuSession<String, String>, items: Map<Int, String?>) {
            renders.add(items)
        }
        override fun close(player: String) = Unit
        override fun repeat(player: String, ticks: Long, action: Runnable): AutoCloseable {
            activeRefreshes++
            refreshIntervals.add(ticks)
            return AutoCloseable { activeRefreshes-- }
        }
    }
}
