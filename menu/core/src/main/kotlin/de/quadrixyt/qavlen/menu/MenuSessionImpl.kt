package de.quadrixyt.qavlen.menu

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/** Runtime-owned implementation of the public session contract. */
internal class MenuSessionImpl<P, I>(
    override val player: P,
    initial: MenuSpec<P, I>,
    private val onChange: (MenuSessionImpl<P, I>) -> Unit,
    private val onCloseRequest: (MenuSessionImpl<P, I>) -> Unit,
) : MenuSession<P, I> {
    private val navigation: MutableList<NavigationEntry<P, I>> =
        mutableListOf(NavigationEntry(initial, 0, initial.initialPageCount))
    private val stateLock: Any = Any()
    private val values: MutableMap<String, Any> = mutableMapOf()
    private val disposed: AtomicBoolean = AtomicBoolean(false)

    internal val generation: AtomicLong = AtomicLong()

    override val current: MenuSpec<P, I>
        get() = currentEntry().menu

    override val isClosed: Boolean
        get() = disposed.get()

    override val depth: Int
        get() = synchronized(stateLock) { navigation.size }

    override val state: MenuState
        get() = synchronized(stateLock) {
            val entry = navigation.last()
            MenuState(entry.page, entry.pageCount, values.toMap())
        }

    override fun put(key: String, value: Any) {
        synchronized(stateLock) {
            check(!isClosed) { "Menu session is closed" }
            values[key] = value
            generation.incrementAndGet()
        }
        onChange(this)
    }

    override fun <T : Any> get(key: MenuKey<T>): T? = synchronized(stateLock) {
        values[key.name]?.let(key.type::cast)
    }

    override fun <T : Any> put(key: MenuKey<T>, value: T) {
        require(key.type.isInstance(value)) { "Value does not match the type of menu key '${key.name}'" }
        put(key.name, value)
    }

    override fun remove(key: String): Any? {
        val removed = synchronized(stateLock) {
            values.remove(key)?.also { generation.incrementAndGet() }
        }
        if (removed != null) onChange(this)
        return removed
    }

    override fun page(page: Int, pageCount: Int) {
        require(pageCount > 0) { "Page count must be positive" }
        synchronized(stateLock) {
            check(!isClosed) { "Menu session is closed" }
            updatePage(page, pageCount)
        }
        onChange(this)
    }

    internal fun pageIfCurrent(expectedGeneration: Long, page: Int, pageCount: Int) {
        synchronized(stateLock) {
            if (isClosed || generation.get() != expectedGeneration) return
            updatePage(page, pageCount)
        }
        onChange(this)
    }

    private fun updatePage(page: Int, pageCount: Int) {
        val entry = navigation.last()
        entry.pageCount = pageCount
        entry.page = page.coerceIn(0, pageCount - 1)
        generation.incrementAndGet()
    }

    override fun open(menu: MenuSpec<P, I>) {
        push(menu)
        onChange(this)
    }

    override fun back(): Boolean {
        val moved = synchronized(stateLock) {
            if (isClosed || navigation.size <= 1) {
                false
            } else {
                navigation.removeAt(navigation.lastIndex)
                generation.incrementAndGet()
                true
            }
        }
        if (moved) onChange(this)
        return moved
    }

    override fun close(): Unit = onCloseRequest(this)

    internal fun push(spec: MenuSpec<P, I>) {
        synchronized(stateLock) {
            check(!isClosed) { "Menu session is closed" }
            navigation.add(NavigationEntry(spec, 0, spec.initialPageCount))
            generation.incrementAndGet()
        }
    }

    internal fun dispose(): Boolean {
        synchronized(stateLock) {
            if (!disposed.compareAndSet(false, true)) return false
            generation.incrementAndGet()
            values.clear()
            navigation.lastOrNull()?.let { current ->
                navigation.clear()
                navigation.add(current)
            }
        }
        return true
    }

    private fun currentEntry(): NavigationEntry<P, I> = synchronized(stateLock) { navigation.last() }

    private data class NavigationEntry<P, I>(
        val menu: MenuSpec<P, I>,
        var page: Int,
        var pageCount: Int,
    )
}
