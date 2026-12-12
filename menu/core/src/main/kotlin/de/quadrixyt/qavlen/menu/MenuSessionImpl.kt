package de.quadrixyt.qavlen.menu

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/** Runtime-owned implementation of the public session contract. */
internal class MenuSessionImpl<P, I>(
    override val player: P,
    initial: MenuSpec<P, I>,
) : MenuSession<P, I> {
    private val navigation: MutableList<MenuSpec<P, I>> = mutableListOf(initial)
    private val stateLock: Any = Any()
    private val values: MutableMap<String, Any> = mutableMapOf()
    private val disposed: AtomicBoolean = AtomicBoolean(false)
    private var currentPage: Int = 0
    private var currentPageCount: Int = 1

    internal val generation: AtomicLong = AtomicLong()

    override val current: MenuSpec<P, I>
        get() = synchronized(navigation) { navigation.last() }

    override val isClosed: Boolean
        get() = disposed.get()

    override val depth: Int
        get() = synchronized(navigation) { navigation.size }

    override val state: MenuState
        get() = synchronized(stateLock) {
            MenuState(currentPage, currentPageCount, values.toMap())
        }

    override fun put(key: String, value: Any) {
        synchronized(stateLock) {
            check(!isClosed) { "Menu session is closed" }
            values[key] = value
        }
    }

    override fun remove(key: String): Any? = synchronized(stateLock) { values.remove(key) }

    override fun page(page: Int, pageCount: Int) {
        require(pageCount > 0) { "Page count must be positive" }
        synchronized(stateLock) {
            check(!isClosed) { "Menu session is closed" }
            currentPageCount = pageCount
            currentPage = page.coerceIn(0, pageCount - 1)
        }
    }

    internal fun push(spec: MenuSpec<P, I>) {
        synchronized(navigation) {
            check(!isClosed) { "Menu session is closed" }
            navigation.add(spec)
            generation.incrementAndGet()
        }
    }

    internal fun back(): Boolean {
        val moved = synchronized(navigation) {
            if (isClosed || navigation.size <= 1) {
                false
            } else {
                navigation.removeAt(navigation.lastIndex)
                true
            }
        }
        if (moved) generation.incrementAndGet()
        return moved
    }

    internal fun dispose(): Boolean {
        if (!disposed.compareAndSet(false, true)) return false
        generation.incrementAndGet()
        synchronized(stateLock) { values.clear() }
        synchronized(navigation) {
            navigation.lastOrNull()?.let { current ->
                navigation.clear()
                navigation.add(current)
            }
        }
        return true
    }
}
