package de.quadrixyt.qavlen.menu

import net.kyori.adventure.text.Component
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionStage

/** A rendered item is deliberately supplied by the platform adapter. */
public fun interface MenuItemProvider<P, I> {
    public fun item(player: P, state: MenuState): CompletionStage<I?>
}

/** An asynchronous click handler. Re-renders are scheduled through the platform host after completion. */
public fun interface MenuAction<P, I> {
    public fun click(context: MenuClickContext<P, I>): CompletionStage<Unit>
}

/**
 * Immutable state supplied to item providers and click handlers.
 *
 * @property page zero-based current page
 * @property pageCount number of available pages, always at least one
 * @property values immutable snapshot of the session's custom values
 */
public data class MenuState(
    public val page: Int = 0,
    public val pageCount: Int = 1,
    public val values: Map<String, Any> = emptyMap(),
)

/** A reusable chest layout that separates data slots from fixed decoration slots. */
public class MenuLayout(rows: Int, contentSlots: List<Int>, decorationSlots: Set<Int> = emptySet()) {
    /** Number of rows, from one to six. */
    public val rows: Int = rows

    /** Slots intended for paginated or otherwise changing content. */
    public val contentSlots: List<Int> = contentSlots.toList()

    /** Slots reserved for fixed controls or decoration. */
    public val decorationSlots: Set<Int> = decorationSlots.toSet()

    init {
        require(rows in 1..6)
        require(
            this.contentSlots.distinct().size == this.contentSlots.size &&
                this.decorationSlots.intersect(this.contentSlots.toSet()).isEmpty(),
        )
        require((this.contentSlots + this.decorationSlots).all { it in 0 until rows * 9 })
    }

    public val size: Int get() = rows * 9
}

/** Information about a click, independent of the platform's event class. */
public data class MenuClickContext<P, I>(
    /** Player who made the click. */
    public val player: P,
    /** Slot index within the menu. */
    public val slot: Int,
    /** Normalized click button. */
    public val button: MenuButton,
    /** Player-specific menu session. */
    public val session: MenuSession<P, I>,
)

/** Normalized interaction types understood by the common menu runtime. */
public enum class MenuButton { LEFT, RIGHT, SHIFT_LEFT, SHIFT_RIGHT, MIDDLE, DROP, SWAP, OTHER }

/** A slot definition. The platform adapter remains responsible for blocking inventory movement. */
public data class MenuSlot<P, I>(
    public val item: MenuItemProvider<P, I>,
    public val action: MenuAction<P, I> = MenuAction { CompletableFuture.completedFuture(Unit) },
    public val enabled: (P) -> Boolean = { true },
)

/** Immutable description of a menu; instances can be reused by many players. */
public class MenuSpec<P, I> internal constructor(
    /** Stable identifier used by adapters and diagnostics. */
    public val id: String,
    /** Adventure title shown in the native inventory. */
    public val title: Component,
    /** Reusable slot layout. */
    public val layout: MenuLayout,
    /** Configured dynamic or static slots. */
    public val slots: Map<Int, MenuSlot<P, I>>,
    /** Optional automatic refresh interval in ticks. */
    public val refreshTicks: Long?,
    /** Cleanup callback invoked when the player's session ends. */
    public val onClose: ((P) -> Unit)?,
) {
    /** Number of rows in this menu. */
    public val rows: Int get() = layout.rows

    /** Total number of slots in this menu. */
    public val size: Int get() = layout.size
}

/** Kotlin DSL builder. Each opened player receives independent session state. */
public class MenuBuilder<P, I>(private val id: String, private val title: Component, private val rows: Int) {
    private val slots: MutableMap<Int, MenuSlot<P, I>> = linkedMapOf()
    private var layout: MenuLayout = MenuLayout(rows, (0 until rows * 9).toList())
    private var refreshTicks: Long? = null
    private var onClose: ((P) -> Unit)? = null

    init {
        require(id.isNotBlank()) { "Menu id must not be blank" }
        require(rows in 1..6) { "A chest menu has 1 to 6 rows" }
    }

    /** Adds a slot with an item that is calculated for the viewing player. */
    public fun slot(
        index: Int,
        item: MenuItemProvider<P, I>,
        enabled: (P) -> Boolean = { true },
        onClick: (MenuClickContext<P, I>) -> Unit = {},
    ): MenuBuilder<P, I> = apply {
        require(index in 0 until rows * 9) { "Slot $index is outside this menu" }
        require(index in layout.contentSlots || index in layout.decorationSlots) {
            "Slot $index is not declared by this menu layout"
        }
        slots[index] = MenuSlot(
            item,
            MenuAction { context ->
                onClick(context)
                CompletableFuture.completedFuture(Unit)
            },
            enabled,
        )
    }

    /** Adds a dynamic slot whose click handler completes asynchronously. */
    public fun slotAsync(
        index: Int,
        item: MenuItemProvider<P, I>,
        enabled: (P) -> Boolean = { true },
        action: MenuAction<P, I>,
    ): MenuBuilder<P, I> = apply {
        require(index in 0 until rows * 9) { "Slot $index is outside this menu" }
        require(index in layout.contentSlots || index in layout.decorationSlots) {
            "Slot $index is not declared by this menu layout"
        }
        slots[index] = MenuSlot(item, action, enabled)
    }

    /** Applies a reusable layout and restricts slot definitions to its declared positions. */
    public fun layout(layout: MenuLayout): MenuBuilder<P, I> = apply {
        require(layout.rows == rows) { "Layout has ${layout.rows} rows, expected $rows" }
        require(slots.keys.all { it in layout.contentSlots || it in layout.decorationSlots }) {
            "The layout cannot exclude slots that are already configured"
        }
        this.layout = layout
    }

    /** Adds a static item. The provider still returns a fresh value for each render. */
    public fun item(
        index: Int,
        item: I,
        onClick: (MenuClickContext<P, I>) -> Unit = {},
    ): MenuBuilder<P, I> = slot(
        index,
        MenuItemProvider { _, _ -> CompletableFuture.completedFuture(item) },
        onClick = onClick,
    )

    /** Adds a static item with an asynchronous click handler. */
    public fun itemAsync(index: Int, item: I, action: MenuAction<P, I>): MenuBuilder<P, I> =
        slotAsync(index, MenuItemProvider { _, _ -> CompletableFuture.completedFuture(item) }, action = action)

    /** Re-renders the menu at a minimum interval of one server tick. */
    public fun refreshEvery(ticks: Long): MenuBuilder<P, I> = apply {
        require(ticks > 0) { "Refresh interval must be positive" }
        refreshTicks = ticks
    }

    /** Runs after a session closes. */
    public fun onClose(action: (P) -> Unit): MenuBuilder<P, I> = apply { onClose = action }

    public fun build(): MenuSpec<P, I> = MenuSpec(id, title, layout, slots.toMap(), refreshTicks, onClose)
}

/** Creates a menu using the Kotlin DSL. */
public fun <P, I> menu(
    id: String,
    title: Component,
    rows: Int,
    configure: MenuBuilder<P, I>.() -> Unit,
): MenuSpec<P, I> = MenuBuilder<P, I>(id, title, rows).apply(configure).build()

/** Java-friendly builder with explicit callbacks and no Kotlin function types in its API. */
public class JavaMenuBuilder<P, I>(id: String, title: Component, rows: Int) {
    private val delegate: MenuBuilder<P, I> = MenuBuilder(id, title, rows)

    /** Applies a reusable Java-defined layout and slot template. */
    public fun template(template: JavaMenuTemplate<P, I>): JavaMenuBuilder<P, I> = apply {
        delegate.layout(template.layout)
        template.applyTo(this)
    }

    public fun slot(
        index: Int,
        item: java.util.function.BiFunction<P, MenuState, CompletionStage<I?>>,
        action: java.util.function.Consumer<MenuClickContext<P, I>>,
    ): JavaMenuBuilder<P, I> = apply {
        delegate.slotAsync(
            index,
            MenuItemProvider { player, state -> item.apply(player, state) },
            action = MenuAction { context ->
                action.accept(context)
                CompletableFuture.completedFuture(Unit)
            },
        )
    }

    public fun slot(
        index: Int,
        item: java.util.function.BiFunction<P, MenuState, CompletionStage<I?>>,
        enabled: java.util.function.Predicate<P>,
        action: java.util.function.Consumer<MenuClickContext<P, I>>,
    ): JavaMenuBuilder<P, I> = apply {
        delegate.slotAsync(
            index,
            MenuItemProvider { player, state -> item.apply(player, state) },
            enabled = enabled::test,
            action = MenuAction { context ->
                action.accept(context)
                CompletableFuture.completedFuture(Unit)
            },
        )
    }

    public fun slotAsync(
        index: Int,
        item: java.util.function.BiFunction<P, MenuState, CompletionStage<I?>>,
        action: java.util.function.Function<MenuClickContext<P, I>, CompletionStage<Unit>>,
    ): JavaMenuBuilder<P, I> = apply {
        delegate.slotAsync(
            index,
            MenuItemProvider { player, state -> item.apply(player, state) },
            action = MenuAction { context -> action.apply(context) },
        )
    }

    /** Adds a static item with a synchronous Java click callback. */
    public fun item(
        index: Int,
        item: I,
        action: java.util.function.Consumer<MenuClickContext<P, I>>,
    ): JavaMenuBuilder<P, I> =
        slot(index, java.util.function.BiFunction { _, _ -> CompletableFuture.completedFuture(item) }, action)

    /** Adds a static item with an asynchronous Java click callback. */
    public fun itemAsync(
        index: Int,
        item: I,
        action: java.util.function.Function<MenuClickContext<P, I>, CompletionStage<Unit>>,
    ): JavaMenuBuilder<P, I> = slotAsync(
        index,
        java.util.function.BiFunction { _, _ -> CompletableFuture.completedFuture(item) },
        action,
    )

    /** Sets the minimum refresh interval in server ticks. */
    public fun refreshEvery(ticks: Long): JavaMenuBuilder<P, I> = apply { delegate.refreshEvery(ticks) }

    /** Registers cleanup to run when this player's menu session ends. */
    public fun onClose(action: java.util.function.Consumer<P>): JavaMenuBuilder<P, I> =
        apply { delegate.onClose(action::accept) }

    /** Creates the immutable menu definition. */
    public fun build(): MenuSpec<P, I> = delegate.build()
}

/** Java-friendly reusable slot template. */
public class JavaMenuTemplate<P, I> internal constructor(
    public val layout: MenuLayout,
    private val configure: java.util.function.Consumer<JavaMenuBuilder<P, I>>,
) {
    public fun applyTo(builder: JavaMenuBuilder<P, I>): Unit = configure.accept(builder)
}

/** Entry point for Java callers. */
public object MenusApi {
    @JvmStatic
    public fun <P, I> builder(id: String, title: Component, rows: Int): JavaMenuBuilder<P, I> =
        JavaMenuBuilder(id, title, rows)

    @JvmStatic
    public fun <P, I> template(
        layout: MenuLayout,
        configure: java.util.function.Consumer<JavaMenuBuilder<P, I>>,
    ): JavaMenuTemplate<P, I> = JavaMenuTemplate(layout, configure)

    @JvmStatic
    public fun <P, I> builder(id: String, title: Component, template: JavaMenuTemplate<P, I>): JavaMenuBuilder<P, I> =
        JavaMenuBuilder<P, I>(id, title, template.layout.rows).template(template)
}

/** Public, player-scoped view of an active menu. Navigation and disposal are owned by the runtime. */
public interface MenuSession<P, I> {
    /** Player who owns this session. */
    public val player: P

    /** Definition currently displayed for this player. */
    public val current: MenuSpec<P, I>

    /** Whether this session has been disposed. */
    public val isClosed: Boolean

    /** Number of menu definitions in the navigation stack. */
    public val depth: Int

    /** Immutable snapshot of page and custom session values. */
    public val state: MenuState

    /** Stores a value scoped to this player's session. */
    public fun put(key: String, value: Any)

    /** Removes and returns a custom session value. */
    public fun remove(key: String): Any?

    /** Sets the zero-based current page and total page count. */
    public fun page(page: Int, pageCount: Int)
}

/** Platform operations required by the common runtime. Every inventory operation must be scheduled for its owner. */
public interface MenuHost<P, I> {
    /** Schedules an operation on the player's owning thread or region. */
    public fun execute(player: P, action: Runnable)

    /** Renders resolved items into the native platform inventory. */
    public fun render(player: P, spec: MenuSpec<P, I>, session: MenuSession<P, I>, items: Map<Int, I?>)

    /** Closes the player's native inventory. */
    public fun close(player: P)

    /** Schedules a repeating player-owned task and returns its cancellation handle. */
    public fun repeat(player: P, ticks: Long, action: Runnable): AutoCloseable
}

/** Platform-native text input bridge, such as a chat prompt or an anvil screen. */
public interface MenuTextInput<P> {
    /** Prompts for one text value and invokes completion or cancellation exactly once. */
    public fun request(player: P, prompt: Component, complete: (String) -> Unit, cancel: () -> Unit = {})

    /** Cancels a pending text prompt for this player. */
    public fun cancel(player: P)
}
