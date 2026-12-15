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
    private val pendingRenders: MutableMap<MenuSessionImpl<P, I>, MutableSet<PendingRender>> = ConcurrentHashMap()
    private val closed: AtomicBoolean = AtomicBoolean(false)

    /** Opens a fresh session for the player, closing and cleaning up any previous session. */
    public fun open(player: P, spec: MenuSpec<P, I>): MenuSession<P, I> {
        check(!closed.get()) { "Menu runtime is closed" }
        val session = MenuSessionImpl(player, spec, ::navigationChanged, ::closeSession)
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
    public fun click(player: P, slot: Int, button: MenuButton, hotbarSlot: Int? = null) {
        val session = sessions[player] ?: return
        val spec = session.current
        if (session.isClosed || slot !in 0 until spec.size) return
        val definition = spec.slots[slot] ?: return
        val clicked = runCatching {
            if (!definition.enabled(player)) return
            requireNotNull(definition.action.click(MenuClickContext(player, slot, button, hotbarSlot, session))) {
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
        if (!session.isClosed) session.open(submenu)
    } ?: Unit

    /** Returns to the previous menu. Returns false at the root menu. */
    public fun back(player: P): Boolean {
        val session = sessions[player] ?: return false
        if (!session.back()) return false
        return true
    }

    private fun navigationChanged(session: MenuSessionImpl<P, I>) {
        val player = session.player
        if (sessions[player] !== session || session.isClosed) return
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

    private fun closeSession(session: MenuSessionImpl<P, I>) {
        if (sessions.remove(session.player, session)) {
            dispose(session, invokeClose = true)
            closeInventoryIfUnused(session.player)
        }
    }

    /** Releases one player's session, including periodic tasks. */
    public fun close(player: P, closeInventory: Boolean = false) {
        val session = sessions.remove(player) ?: return
        dispose(session, invokeClose = true)
        if (closeInventory) closeInventoryIfUnused(player)
    }

    private fun closeInventoryIfUnused(player: P) {
        host.execute(player, Runnable { if (sessions[player] == null) host.close(player) })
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
        val generation = session.generation.incrementAndGet()
        cancelPendingRender(session)
        val spec = session.current
        val rendered = ConcurrentHashMap<Int, I?>()
        val pageSource = spec.pageSource
        val remaining = java.util.concurrent.atomic.AtomicInteger(spec.slots.size + if (pageSource == null) 0 else 1)
        if (remaining.get() == 0) {
            commitRender(session, spec, generation, rendered)
            return
        }
        val state = session.state
        spec.slots.forEach { (slot, definition) ->
            renderSlot(session, slot, definition, state, generation, spec, rendered, remaining)
        }
        if (pageSource != null) renderPage(session, pageSource, state, spec, generation, rendered, remaining)
    }

    private fun renderSlot(
        session: MenuSessionImpl<P, I>,
        slot: Int,
        definition: MenuSlot<P, I>,
        state: MenuState,
        generation: Long,
        spec: MenuSpec<P, I>,
        rendered: ConcurrentHashMap<Int, I?>,
        remaining: java.util.concurrent.atomic.AtomicInteger,
    ) {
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
        val pending = PendingRender { definition.item.cancel(session.player, result) }
        trackPending(session, generation, pending)
        result.whenComplete { item, failure ->
            removePending(session, pending)
            reportFailure(failure)
            if (item != null) rendered[slot] = item
            finishRender(session, spec, generation, rendered, remaining)
        }
    }

    private fun renderPage(
        session: MenuSessionImpl<P, I>,
        pageSource: MenuPageProvider<P, I>,
        state: MenuState,
        spec: MenuSpec<P, I>,
        generation: Long,
        rendered: ConcurrentHashMap<Int, I?>,
        remaining: java.util.concurrent.atomic.AtomicInteger,
    ) {
        val result = try {
            requireNotNull(pageSource.load(session.player, state)) {
                "A menu page provider returned a null CompletionStage"
            }
        } catch (failure: Throwable) {
            java.util.concurrent.CompletableFuture.failedFuture(failure)
        }
        val pending = PendingRender { pageSource.cancel(session.player, result) }
        trackPending(session, generation, pending)
        result.whenComplete { page, failure ->
            removePending(session, pending)
            reportFailure(failure)
            if (page != null && isCurrent(session, generation)) {
                if (page.pageCount != state.pageCount || state.page >= page.pageCount) {
                    host.execute(
                        session.player,
                        Runnable {
                            if (isCurrent(session, generation)) {
                                session.pageIfCurrent(generation, state.page.coerceAtMost(page.pageCount - 1), page.pageCount)
                            }
                        },
                    )
                    return@whenComplete
                }
                spec.pageSlots.forEachIndexed { index, slot ->
                    page.items.getOrNull(index)?.let { rendered[slot] = it }
                }
            }
            finishRender(session, spec, generation, rendered, remaining)
        }
    }

    private fun finishRender(
        session: MenuSessionImpl<P, I>,
        spec: MenuSpec<P, I>,
        generation: Long,
        rendered: ConcurrentHashMap<Int, I?>,
        remaining: java.util.concurrent.atomic.AtomicInteger,
    ) {
        if (remaining.decrementAndGet() == 0) commitRender(session, spec, generation, rendered)
    }

    private fun commitRender(
        session: MenuSessionImpl<P, I>,
        spec: MenuSpec<P, I>,
        generation: Long,
        rendered: ConcurrentHashMap<Int, I?>,
    ) {
        host.execute(
            session.player,
            Runnable {
                if (isCurrent(session, generation)) {
                    runCatching { host.render(session.player, spec, session, rendered.toMap()) }
                        .onFailure(onFailure::accept)
                }
            },
        )
    }

    private fun isCurrent(session: MenuSessionImpl<P, I>, generation: Long): Boolean =
        !session.isClosed && sessions[session.player] === session && session.generation.get() == generation

    private fun reportFailure(failure: Throwable?) {
        if (failure != null && failure !is java.util.concurrent.CancellationException) onFailure.accept(failure)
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
                    if (pendingRenders[session].isNullOrEmpty()) render(session)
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
        cancelPendingRender(session)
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

    private fun cancelPendingRender(session: MenuSessionImpl<P, I>) {
        pendingRenders.remove(session)?.forEach { pending -> runCatching(pending.cancel).onFailure(onFailure::accept) }
    }

    private fun trackPending(session: MenuSessionImpl<P, I>, generation: Long, pending: PendingRender) {
        var tracked = false
        pendingRenders.compute(session) { _, operations ->
            if (isCurrent(session, generation)) {
                (operations ?: ConcurrentHashMap.newKeySet()).also {
                    it.add(pending)
                    tracked = true
                }
            } else {
                operations
            }
        }
        if (!tracked) runCatching(pending.cancel).onFailure(onFailure::accept)
    }

    private fun removePending(session: MenuSessionImpl<P, I>, pending: PendingRender) {
        pendingRenders.computeIfPresent(session) { _, operations ->
            operations.remove(pending)
            operations.takeUnless { it.isEmpty() }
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
        sessions.values.forEach(::cancelPendingRender)
        pendingRenders.clear()
    }

    private class PendingRender(val cancel: () -> Unit)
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
    public val pageCount: Int get() = pagesFor(items.size)

    /** Returns the requested page, clamping indices to the available range. */
    public fun page(index: Int): List<T> {
        val snapshot = items
        val start = index.coerceIn(0, pagesFor(snapshot.size) - 1) * pageSize
        return snapshot.drop(start).take(pageSize)
    }

    private fun pagesFor(itemCount: Int): Int = if (itemCount == 0) 1 else 1 + (itemCount - 1) / pageSize
}

/** Frames for a player-scoped animated menu slot. */
public class MenuAnimation<I>(frames: List<I>, public val intervalTicks: Long, public val loop: Boolean = true) {
    public val frames: List<I> = frames.toList()

    init {
        require(this.frames.isNotEmpty()) { "An animation needs at least one frame" }
        require(intervalTicks > 0) { "Animation interval must be positive" }
    }

    /** Returns the frame for the given elapsed server ticks. */
    public fun frameAt(elapsedTicks: Long): I {
        val index = (elapsedTicks.coerceAtLeast(0) / intervalTicks).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        return if (loop) frames[index % frames.size] else frames[index.coerceAtMost(frames.lastIndex)]
    }
}

/** Populates the given slots from a filtered and sorted page source. */
public fun <P, I, T> MenuBuilder<P, I>.pageItems(
    slots: List<Int>,
    pages: MenuPages<T>,
    item: (P, T) -> I,
): MenuBuilder<P, I> {
    require(slots.isNotEmpty()) { "At least one content slot is required" }
    require(slots.distinct().size == slots.size) { "Content slots must be unique" }
    pageCount(pages.pageCount)
    slots.forEachIndexed { index, slot ->
        slotAsync(
            slot,
            MenuItemProvider { player, state ->
                java.util.concurrent.CompletableFuture.completedFuture(
                    pages.page(state.page).getOrNull(index)?.let { item(player, it) },
                )
            },
            action = MenuAction { java.util.concurrent.CompletableFuture.completedFuture(Unit) },
        )
    }
    return this
}

/** Animates one slot with independent start time and cleanup for every viewer. */
public fun <P, I> MenuBuilder<P, I>.animate(
    slot: Int,
    animation: MenuAnimation<I>,
    key: String = "slot-$slot",
): MenuBuilder<P, I> {
    require(key.isNotBlank()) { "Animation key must not be blank" }
    val startedAt = ConcurrentHashMap<P, Long>()
    val statePrefix = "qavlen.animation.$key."
    slotAsync(
        slot,
        MenuItemProvider { player, state ->
            val now = System.nanoTime()
            val start = state.values["${statePrefix}start"] as? Long ?: startedAt.computeIfAbsent(player) { now }
            val pausedAt = state.values["${statePrefix}pausedAt"] as? Long
            val pausedDuration = state.values["${statePrefix}pausedDuration"] as? Long ?: 0L
            val effectiveNow = pausedAt ?: now
            val elapsedTicks = ((effectiveNow - start - pausedDuration).coerceAtLeast(0) / 50_000_000L)
            val frame = if (state.values["${statePrefix}stopped"] == true) {
                animation.frames.last()
            } else {
                animation.frameAt(elapsedTicks)
            }
            java.util.concurrent.CompletableFuture.completedFuture(frame)
        },
        action = MenuAction { java.util.concurrent.CompletableFuture.completedFuture(Unit) },
    )
    refreshEvery(animation.intervalTicks)
    onClose { player -> startedAt.remove(player) }
    return this
}

/** Pauses an animation started by [MenuBuilder.animate] using its explicit key. */
public fun <P, I> MenuSession<P, I>.pauseAnimation(key: String) {
    val prefix = animationStatePrefix(key)
    if (state.values["${prefix}pausedAt"] == null) put("${prefix}pausedAt", System.nanoTime())
}

/** Resumes a paused animation without advancing its frame while it was paused. */
public fun <P, I> MenuSession<P, I>.resumeAnimation(key: String) {
    val prefix = animationStatePrefix(key)
    val pausedAt = state.values["${prefix}pausedAt"] as? Long ?: return
    val previousPause = state.values["${prefix}pausedDuration"] as? Long ?: 0L
    put("${prefix}pausedDuration", previousPause + (System.nanoTime() - pausedAt).coerceAtLeast(0))
    remove("${prefix}pausedAt")
}

/** Stops an animation on its final frame. Call [startAnimation] to restart it. */
public fun <P, I> MenuSession<P, I>.stopAnimation(key: String) {
    val prefix = animationStatePrefix(key)
    put("${prefix}stopped", true)
    remove("${prefix}pausedAt")
}

/** Restarts an animation from its first frame and clears its pause state. */
public fun <P, I> MenuSession<P, I>.startAnimation(key: String) {
    val prefix = animationStatePrefix(key)
    put("${prefix}start", System.nanoTime())
    put("${prefix}pausedDuration", 0L)
    remove("${prefix}pausedAt")
    remove("${prefix}stopped")
}

private fun animationStatePrefix(key: String): String {
    require(key.isNotBlank()) { "Animation key must not be blank" }
    return "qavlen.animation.$key."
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

/** Adds a per-viewer boolean toggle whose item updates from that viewer's session state. */
public fun <P, I> MenuBuilder<P, I>.toggle(
    index: Int,
    key: String,
    enabledItem: I,
    disabledItem: I,
    initial: Boolean = false,
    onToggle: (MenuClickContext<P, I>, Boolean) -> Unit = { _, _ -> },
): MenuBuilder<P, I> {
    require(key.isNotBlank()) { "Toggle state key must not be blank" }
    slot(index) {
        itemFrom(
            MenuItemProvider { _, state ->
                val enabled = state.values[key] as? Boolean ?: initial
                java.util.concurrent.CompletableFuture.completedFuture(if (enabled) enabledItem else disabledItem)
            },
        )
        onClick { context ->
            val enabled = context.session.state.values[key] as? Boolean ?: initial
            val next = !enabled
            context.session.put(key, next)
            onToggle(context, next)
        }
    }
    return this
}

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
