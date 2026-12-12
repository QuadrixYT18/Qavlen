package de.quadrixyt.qavlen.menu

import java.util.concurrent.CompletionStage
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/** Owns per-player sessions, async renders, refresh jobs and navigation. */
public class MenuRuntime<P : Any, I>(
    private val host: MenuHost<P, I>,
    private val onFailure: java.util.function.Consumer<Throwable> = java.util.function.Consumer { _ -> },
) : AutoCloseable {
    private val sessions: MutableMap<P, MenuSessionImpl<P, I>> = ConcurrentHashMap()
    private val refreshJobs: MutableMap<MenuSessionImpl<P, I>, AutoCloseable> = ConcurrentHashMap()
    private val closed: AtomicBoolean = AtomicBoolean(false)

    /** Opens a fresh session for the player, closing and cleaning up any previous session. */
    public fun open(player: P, spec: MenuSpec<P, I>): MenuSession<P, I> {
        check(!closed.get()) { "Menu runtime is closed" }
        val session = MenuSessionImpl(player, spec)
        val previous = sessions.put(player, session)
        if (previous != null) dispose(previous, invokeClose = true)
        if (closed.get()) {
            if (sessions.remove(player, session)) dispose(session, invokeClose = true)
            error("Menu runtime is closed")
        }
        host.execute(
            player,
            Runnable {
                if (sessions[player] !== session || session.isClosed) return@Runnable
                render(session)
                scheduleRefresh(session)
            },
        )
        return session
    }

    /** Re-renders current data; late results from an old screen are discarded. */
    public fun refresh(player: P): Unit = sessions[player]?.let { session ->
        host.execute(player, Runnable { render(session) })
    } ?: Unit

    /** Routes a normalized click, rejecting stale sessions, out-of-range slots and disabled actions. */
    public fun click(player: P, slot: Int, button: MenuButton) {
        val session = sessions[player] ?: return
        val spec = session.current
        if (session.isClosed || slot !in 0 until spec.size) return
        val definition = spec.slots[slot] ?: return
        val clicked = runCatching {
            if (!definition.enabled(player)) return
            requireNotNull(definition.action.click(MenuClickContext(player, slot, button, session))) {
                "A menu action returned a null CompletionStage"
            }
        }
            .onFailure(onFailure::accept)
            .getOrNull() ?: return
        clicked.whenComplete { _, failure ->
            if (failure != null) onFailure.accept(failure)
            if (!session.isClosed && sessions[player] === session) refresh(player)
        }
    }

    /** Pushes a submenu onto this player's navigation stack. */
    public fun push(player: P, submenu: MenuSpec<P, I>): Unit = sessions[player]?.let { session ->
        if (!session.isClosed) {
            session.push(submenu)
            host.execute(
                player,
                Runnable {
                    if (sessions[player] === session && !session.isClosed) {
                        scheduleRefresh(session)
                        render(session)
                    }
                },
            )
        }
    } ?: Unit

    /** Returns to the previous menu. Returns false at the root menu. */
    public fun back(player: P): Boolean {
        val session = sessions[player] ?: return false
        if (!session.back()) return false
        host.execute(
            player,
            Runnable {
                if (sessions[player] === session && !session.isClosed) {
                    scheduleRefresh(session)
                    render(session)
                }
            },
        )
        return true
    }

    /** Releases one player's session, including periodic tasks. */
    public fun close(player: P, closeInventory: Boolean = false) {
        val session = sessions.remove(player) ?: return
        dispose(session, invokeClose = true)
        if (closeInventory) host.execute(player, Runnable { host.close(player) })
    }

    /** Removes a session after a platform close event without reopening or closing the native inventory. */
    public fun closedByPlayer(player: P): Unit = close(player)

    /** Closes only the expected session, so closing an old screen cannot dispose a newly opened one. */
    public fun closedByPlayer(player: P, expected: MenuSession<P, I>) {
        val current = sessions[player] ?: return
        if (current === expected && sessions.remove(player, current)) dispose(current, invokeClose = true)
    }

    /** Returns the current session when platform code needs to associate native inventory state. */
    public fun session(player: P): MenuSession<P, I>? = sessions[player]

    private fun render(session: MenuSessionImpl<P, I>) {
        if (session.isClosed || sessions[session.player] !== session) return
        val spec = session.current
        val generation = session.generation.incrementAndGet()
        val slots = spec.slots.toList()
        val state = session.state
        if (slots.isEmpty()) {
            if (
                !session.isClosed &&
                sessions[session.player] === session &&
                session.generation.get() == generation
            ) {
                runCatching { host.render(session.player, spec, session, emptyMap()) }.onFailure(onFailure::accept)
            }
            return
        }
        val rendered = ConcurrentHashMap<Int, I?>()
        val remaining = java.util.concurrent.atomic.AtomicInteger(slots.size)
        for ((slot, definition) in slots) {
            val result: CompletionStage<I?> = try {
                if (definition.enabled(session.player)) {
                    requireNotNull(definition.item.item(session.player, state)) {
                        "A menu item provider returned a null CompletionStage"
                    }
                } else {
                    java.util.concurrent.CompletableFuture.completedFuture(null)
                }
            } catch (failure: Throwable) {
                java.util.concurrent.CompletableFuture.failedFuture(failure)
            }
            result.whenComplete { item, failure ->
                if (failure != null) onFailure.accept(failure)
                if (item != null) rendered[slot] = item
                if (remaining.decrementAndGet() == 0) {
                    host.execute(
                        session.player,
                        Runnable {
                            if (
                                !session.isClosed &&
                                sessions[session.player] === session &&
                                session.generation.get() == generation
                            ) {
                                runCatching {
                                    host.render(session.player, spec, session, rendered.toMap())
                                }.onFailure(onFailure::accept)
                            }
                        },
                    )
                }
            }
        }
    }

    private fun scheduleRefresh(session: MenuSessionImpl<P, I>) {
        refreshJobs.remove(session)?.let { runCatching { it.close() } }
        val ticks = session.current.refreshTicks ?: return
        if (session.isClosed || sessions[session.player] !== session) return
        runCatching {
            host.repeat(
                session.player,
                ticks,
                Runnable {
                    if (!session.isClosed && sessions[session.player] === session) refresh(session.player)
                },
            )
        }
            .onSuccess { job ->
                val previous = refreshJobs.put(session, job)
                if (previous != null) runCatching { previous.close() }
                if (session.isClosed || sessions[session.player] !== session) {
                    refreshJobs.remove(session, job)
                    runCatching { job.close() }
                }
            }
            .onFailure(onFailure::accept)
    }

    private fun dispose(session: MenuSessionImpl<P, I>, invokeClose: Boolean) {
        val onClose = session.current.onClose
        if (!session.dispose()) return
        refreshJobs.remove(session)?.let { runCatching { it.close() } }
        if (invokeClose && onClose != null) {
            runCatching {
                host.execute(
                    session.player,
                    Runnable { runCatching { onClose.invoke(session.player) }.onFailure(onFailure::accept) },
                )
            }.onFailure(onFailure::accept)
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        sessions.values.toList().forEach { session ->
            sessions.remove(session.player, session)
            dispose(session, invokeClose = true)
        }
        refreshJobs.values.toList().forEach { runCatching { it.close() } }
        refreshJobs.clear()
    }
}

/** Filterable, sortable page model independent of inventory implementation. */
public class MenuPages<T>(items: Collection<T>, private val pageSize: Int) {
    private val source: List<T> = items.toList()

    @Volatile
    private var predicate: (T) -> Boolean = { true }

    @Volatile
    private var comparator: Comparator<T>? = null

    init {
        require(pageSize > 0) { "Page size must be positive" }
    }

    /** Keeps only items matching the predicate. */
    public fun filter(predicate: (T) -> Boolean): MenuPages<T> = apply { this.predicate = predicate }

    /** Java-friendly filter overload. */
    public fun filterJava(predicate: java.util.function.Predicate<T>): MenuPages<T> = filter(predicate::test)

    /** Orders the filtered items before slicing them into pages. */
    public fun sort(comparator: Comparator<T>): MenuPages<T> = apply { this.comparator = comparator }

    /** Filtered and sorted item snapshot. */
    public val items: List<T>
        get() {
            val currentPredicate = predicate
            val currentComparator = comparator
            val filtered = source.filter(currentPredicate)
            return currentComparator?.let(filtered::sortedWith) ?: filtered
        }

    /** Number of pages, with one empty page when there are no matching items. */
    public val pageCount: Int get() = maxOf(1, (items.size + pageSize - 1) / pageSize)

    /** Returns the requested page, clamping indices to the available range. */
    public fun page(index: Int): List<T> = items.drop(index.coerceIn(0, pageCount - 1) * pageSize).take(pageSize)
}

/** Small template helper for shared layouts. */
/** Shared layout and slot configuration that can seed multiple menu definitions. */
public data class MenuTemplate<P, I>(public val layout: MenuLayout, public val configure: MenuBuilder<P, I>.() -> Unit)

/** Creates a menu from a reusable template and then applies per-menu slots. */
public fun <P, I> menu(
    id: String,
    title: net.kyori.adventure.text.Component,
    template: MenuTemplate<P, I>,
    configure: MenuBuilder<P, I>.() -> Unit = {},
): MenuSpec<P, I> = MenuBuilder<P, I>(id, title, template.layout.rows)
    .layout(template.layout)
    .apply(template.configure)
    .apply(configure)
    .build()

/** Builds a reusable yes/no confirmation menu. */
public fun <P, I> confirmationMenu(
    id: String,
    title: net.kyori.adventure.text.Component,
    rows: Int,
    yesSlot: Int,
    yesItem: I,
    noSlot: Int,
    noItem: I,
    onConfirm: (P) -> Unit,
    onCancel: (P) -> Unit,
): MenuSpec<P, I> {
    require(yesSlot != noSlot) { "Confirmation and cancel actions must use different slots" }
    return menu(id, title, rows) {
        item(yesSlot, yesItem) { context -> onConfirm(context.player) }
        item(noSlot, noItem) { context -> onCancel(context.player) }
    }
}
