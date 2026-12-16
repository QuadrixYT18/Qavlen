package de.quadrixyt.qavlen.menu

import net.kyori.adventure.text.Component
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionStage
import kotlin.jvm.javaObjectType

/** A rendered item is deliberately supplied by the platform adapter. */
public fun interface MenuItemProvider<P, I> {
    public fun item(player: P, state: MenuState): CompletionStage<I?>

    /** Cancels provider-owned work when its render becomes stale or the session closes. */
    public fun cancel(player: P, pending: CompletionStage<I?>): Unit = Unit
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

/** A named, runtime-checked key for values stored in one player's menu session. */
public class MenuKey<T : Any> private constructor(public val name: String, public val type: Class<T>) {
    init {
        require(name.isNotBlank()) { "Menu state key must not be blank" }
    }

    public companion object {
        /** Creates a Java-friendly state key using its runtime value type. */
        @JvmStatic
        public fun <T : Any> of(name: String, type: Class<T>): MenuKey<T> = MenuKey(name, type)
    }
}

/** Creates a state key whose type is inferred from the Kotlin call site. */
public inline fun <reified T : Any> menuKey(name: String): MenuKey<T> =
    MenuKey.of(name, T::class.javaObjectType)

/** A reusable chest layout that separates data slots from fixed decoration slots. */
public class MenuLayout @JvmOverloads constructor(
    rows: Int,
    contentSlots: List<Int>,
    decorationSlots: Set<Int> = emptySet(),
    size: Int = rows * 9,
) {
    /** Number of rows, from one to six. */
    public val rows: Int = rows

    /** Slots intended for paginated or otherwise changing content. */
    public val contentSlots: List<Int> = contentSlots.toList()

    /** Slots reserved for fixed controls or decoration. */
    public val decorationSlots: Set<Int> = decorationSlots.toSet()

    /** Number of native slots, which may be smaller than a chest layout. */
    public val size: Int = size

    init {
        require(rows in 1..6)
        require(
            this.contentSlots.distinct().size == this.contentSlots.size &&
                this.decorationSlots.intersect(this.contentSlots.toSet()).isEmpty(),
        )
        require(size in 1..(rows * 9))
        require((this.contentSlots + this.decorationSlots).all { it in 0 until size })
    }

    public companion object {
        /**
         * Creates a chest layout from nine-character rows. `.` marks content slots, `#` marks fixed
         * decoration slots, and spaces or `-` mark slots that cannot be configured.
         */
        @JvmStatic
        public fun fromPattern(vararg rows: String): MenuLayout {
            require(rows.size in 1..6) { "A chest layout must have one to six rows" }
            require(rows.all { it.length == 9 }) { "Every layout row must contain exactly nine characters" }

            val content = mutableListOf<Int>()
            val decoration = mutableSetOf<Int>()
            rows.forEachIndexed { row, pattern ->
                pattern.forEachIndexed { column, marker ->
                    val slot = row * 9 + column
                    when (marker) {
                        '.' -> content.add(slot)
                        '#' -> decoration.add(slot)
                        ' ', '-' -> Unit
                        else -> require(false) { "Unsupported layout marker '$marker' at slot $slot" }
                    }
                }
            }
            return MenuLayout(rows.size, content, decoration)
        }
    }
}

/** Information about a click, independent of the platform's event class. */
public data class MenuClickContext<P, I>(
    /** Player who made the click. */
    public val player: P,
    /** Slot index within the menu. */
    public val slot: Int,
    /** Normalized click button. */
    public val button: MenuButton,
    /** Hotbar index for number-key swaps, if supplied by the platform. */
    public val hotbarSlot: Int? = null,
    /** Player-specific menu session. */
    public val session: MenuSession<P, I>,
)

/** Normalized interaction types understood by the common menu runtime. */
public enum class MenuButton {
    LEFT,
    RIGHT,
    SHIFT_LEFT,
    SHIFT_RIGHT,
    MIDDLE,
    DOUBLE,
    DROP,
    CONTROL_DROP,
    HOTBAR_SWAP,
    OFFHAND_SWAP,
    OTHER,
}

/** Platform features a menu adapter can provide without fallback behavior. */
public enum class MenuCapability {
    CHEST_MENUS,
    HOPPER_MENUS,
    NATIVE_INVENTORY_TYPES,
    PRIVATE_CHAT_INPUT,
    NATIVE_ANVIL_INPUT,
    NATIVE_DIALOGS,
    NATIVE_CRAFTING,
    NATIVE_MERCHANT,
}

/** Native inventory shape shared by supported platform adapters. */
public enum class MenuKind { CHEST, HOPPER }

/** One result page returned by an asynchronous source. */
public data class MenuPage<T>(public val items: List<T>, public val pageCount: Int) {
    init {
        require(pageCount > 0) { "Page count must be positive" }
    }
}

/** Loads one server-side page without requiring the complete collection in memory. */
public fun interface MenuPageSource<P, T> {
    public fun load(player: P, page: Int, pageSize: Int, state: MenuState): CompletionStage<MenuPage<T>>

    /** Cancels work owned by the source when a newer page request replaces this one. */
    public fun cancel(player: P, pending: CompletionStage<MenuPage<T>>): Unit = Unit
}

/** A slot definition. The platform adapter remains responsible for blocking inventory movement. */
public data class MenuSlot<P, I>(
    public val item: MenuItemProvider<P, I>,
    public val action: MenuAction<P, I> = MenuAction { CompletableFuture.completedFuture(Unit) },
    public val enabled: (P) -> Boolean = { true },
)

/** Kotlin DSL for one menu slot. Configure its item, visibility, and click behavior together. */
public class MenuSlotBuilder<P, I> {
    private var provider: MenuItemProvider<P, I>? = null
    private var action: MenuAction<P, I> = MenuAction { CompletableFuture.completedFuture(Unit) }
    private var enabled: (P) -> Boolean = { true }

    /** Uses one item value for every render. Platform adapters should copy mutable item stacks when displaying them. */
    public fun item(item: I): MenuSlotBuilder<P, I> = itemFrom { _, _ -> CompletableFuture.completedFuture(item) }

    /** Computes an item for the viewer and current state; asynchronous work may return a pending stage. */
    public fun itemFrom(provider: MenuItemProvider<P, I>): MenuSlotBuilder<P, I> = apply {
        this.provider = provider
    }

    /** Hides and disables this slot when the predicate returns false. */
    public fun enabledIf(predicate: (P) -> Boolean): MenuSlotBuilder<P, I> = apply { enabled = predicate }

    /** Registers a synchronous click action. */
    public fun onClick(action: (MenuClickContext<P, I>) -> Unit): MenuSlotBuilder<P, I> = apply {
        this.action = MenuAction { context ->
            action(context)
            CompletableFuture.completedFuture(Unit)
        }
    }

    /** Registers a click action that completes asynchronously. */
    public fun onClickAsync(action: MenuAction<P, I>): MenuSlotBuilder<P, I> = apply { this.action = action }

    internal fun build(): MenuSlot<P, I> = MenuSlot(
        requireNotNull(provider) { "A menu slot must define an item or item provider" },
        action,
        enabled,
    )
}

/** Immutable description of a menu; instances can be reused by many players. */
public class MenuSpec<P, I> internal constructor(
    /** Stable identifier used by adapters and diagnostics. */
    public val id: String,
    /** Adventure title shown in the native inventory. */
    public val title: Component,
    /** Reusable slot layout. */
    public val layout: MenuLayout,
    /** Native inventory shape used by the platform adapter. */
    public val kind: MenuKind,
    /** Configured dynamic or static slots. */
    public val slots: Map<Int, MenuSlot<P, I>>,
    /** Number of pages initially available to each session. */
    public val initialPageCount: Int,
    /** Optional asynchronous page source and its rendered content slots. */
    public val pageSource: MenuPageProvider<P, I>?,
    public val pageSlots: List<Int>,
    /** Optional automatic refresh interval in ticks. */
    public val refreshTicks: Long?,
    /** Cleanup callback invoked when the player's session ends. */
    public val onClose: ((P) -> Unit)?,
    private val viewerTitle: ((P) -> Component)?,
) {
    /** Resolves the title for this viewer when the native menu is opened. */
    public fun titleFor(viewer: P): Component = viewerTitle?.invoke(viewer) ?: title

    /** Number of rows in this menu. */
    public val rows: Int get() = layout.rows

    /** Total number of slots in this menu. */
    public val size: Int get() = layout.size
}

/** A reusable group of menu slots that can be installed into multiple definitions. */
public fun interface MenuComponent<P, I> {
    /** Adds this component's slots and behavior to [builder]. */
    public fun install(builder: MenuBuilder<P, I>)
}

/** Kotlin DSL builder. Each opened player receives independent session state. */
public class MenuBuilder<P, I>(private val id: String, private val title: Component, private val rows: Int) {
    private val slots: MutableMap<Int, MenuSlot<P, I>> = linkedMapOf()
    private var layout: MenuLayout = MenuLayout(rows, (0 until rows * 9).toList())
    private var kind: MenuKind = MenuKind.CHEST
    private var refreshTicks: Long? = null
    private var onClose: ((P) -> Unit)? = null
    private var viewerTitle: ((P) -> Component)? = null
    private var initialPageCount: Int = 1
    private var pageSource: MenuPageProvider<P, I>? = null
    private var pageSlots: List<Int> = emptyList()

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
        require(index in 0 until layout.size) { "Slot $index is outside this menu" }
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

    /** Defines a slot with the Kotlin builder DSL. */
    public fun slot(index: Int, configure: MenuSlotBuilder<P, I>.() -> Unit): MenuBuilder<P, I> = apply {
        val definition = MenuSlotBuilder<P, I>().apply(configure).build()
        slotAsync(index, definition.item, definition.enabled, definition.action)
    }

    /** Adds a fixed item with a click handler using Kotlin receiver syntax. */
    public fun button(index: Int, item: I, onClick: MenuClickContext<P, I>.() -> Unit = {}): MenuBuilder<P, I> =
        slot(index) {
            this.item(item)
            this.onClick { context -> onClick.invoke(context) }
        }

    /** Installs a reusable component while keeping all state inside each viewer's session. */
    public fun component(component: MenuComponent<P, I>): MenuBuilder<P, I> = apply { component.install(this) }

    /** Adds a dynamic slot whose click handler completes asynchronously. */
    public fun slotAsync(
        index: Int,
        item: MenuItemProvider<P, I>,
        enabled: (P) -> Boolean = { true },
        action: MenuAction<P, I>,
    ): MenuBuilder<P, I> = apply {
        require(index in 0 until layout.size) { "Slot $index is outside this menu" }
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

    /** Selects a supported native inventory shape. Hopper menus always contain five slots. */
    public fun kind(kind: MenuKind): MenuBuilder<P, I> = apply {
        require(slots.isEmpty()) { "Select the menu kind before configuring slots" }
        when (kind) {
            MenuKind.CHEST -> layout = MenuLayout(rows, (0 until rows * 9).toList())
            MenuKind.HOPPER -> {
                require(rows == 1) { "Hopper menus do not use chest row counts" }
                layout = MenuLayout(1, (0 until 5).toList(), size = 5)
            }
        }
        this.kind = kind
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
        refreshTicks = refreshTicks?.let { minOf(it, ticks) } ?: ticks
    }

    /** Computes the native title for each viewer when the menu is opened. */
    public fun titleFrom(render: (P) -> Component): MenuBuilder<P, I> = apply { viewerTitle = render }

    /** Sets the initial page count used by reusable page sources. */
    public fun pageCount(count: Int): MenuBuilder<P, I> = apply {
        require(count > 0) { "Page count must be positive" }
        initialPageCount = count
    }

    /** Binds a server-side page source to the given content slots. */
    public fun <T> pagination(
        slots: List<Int>,
        pageSize: Int,
        source: MenuPageSource<P, T>,
        render: (P, T) -> I,
    ): MenuBuilder<P, I> {
        require(pageSize > 0) { "Page size must be positive" }
        return pageProvider(
            slots,
            object : MenuPageProvider<P, I> {
                private val pendingSources = java.util.concurrent.ConcurrentHashMap<
                    CompletionStage<MenuPage<I>>,
                    CompletionStage<MenuPage<T>>,
                    >()

                override fun load(player: P, state: MenuState): CompletionStage<MenuPage<I>> {
                    val sourceRequest = requireNotNull(source.load(player, state.page, pageSize, state)) {
                        "A menu page source returned a null CompletionStage"
                    }
                    val mappedRequest = sourceRequest.thenApply { page ->
                        MenuPage(page.items.take(pageSize).map { value -> render(player, value) }, page.pageCount)
                    }

                    pendingSources[mappedRequest] = sourceRequest
                    mappedRequest.whenComplete { _, _ -> pendingSources.remove(mappedRequest, sourceRequest) }
                    return mappedRequest
                }

                override fun cancel(player: P, pending: CompletionStage<MenuPage<I>>) {
                    pendingSources.remove(pending)?.let { source.cancel(player, it) }
                }
            },
        )
    }

    /** Uses a custom page provider that can also cancel its own asynchronous work. */
    public fun pageProvider(
        slots: List<Int>,
        provider: MenuPageProvider<P, I>,
    ): MenuBuilder<P, I> = apply {
        require(slots.isNotEmpty()) { "At least one pagination slot is required" }
        require(slots.distinct().size == slots.size) { "Pagination slots must be unique" }
        require(slots.all { it in layout.contentSlots }) { "Pagination slots must be declared content slots" }
        require(slots.none { it in this.slots }) { "Pagination slots cannot also define ordinary slot items" }
        pageSlots = slots.toList()
        pageSource = provider
    }

    /** Runs after a session closes. */
    public fun onClose(action: (P) -> Unit): MenuBuilder<P, I> = apply {
        val previous = onClose
        onClose = if (previous == null) {
            action
        } else {
            { player ->
                previous(player)
                action(player)
            }
        }
    }

    public fun build(): MenuSpec<P, I> = MenuSpec(
        id,
        title,
        layout,
        kind,
        slots.toMap(),
        initialPageCount,
        pageSource,
        pageSlots,
        refreshTicks,
        onClose,
        viewerTitle,
    )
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

    /** Computes the title for each viewer when the menu is opened. */
    public fun titleFrom(render: java.util.function.Function<P, Component>): JavaMenuBuilder<P, I> =
        apply { delegate.titleFrom(render::apply) }

    /** Applies a reusable Java-defined layout and slot template. */
    public fun template(template: JavaMenuTemplate<P, I>): JavaMenuBuilder<P, I> = apply {
        delegate.layout(template.layout)
        template.applyTo(this)
    }

    /** Applies a reusable Java component to this menu definition. */
    public fun component(component: java.util.function.Consumer<JavaMenuBuilder<P, I>>): JavaMenuBuilder<P, I> =
        apply { component.accept(this) }

    /** Selects a native inventory shape before adding slots. */
    public fun kind(kind: MenuKind): JavaMenuBuilder<P, I> = apply { delegate.kind(kind) }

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

    /** Sets the initial page count used by reusable page sources. */
    public fun pageCount(count: Int): JavaMenuBuilder<P, I> = apply { delegate.pageCount(count) }

    /** Binds an asynchronous page source using Java functional interfaces. */
    public fun <T> pagination(
        slots: List<Int>,
        pageSize: Int,
        source: MenuPageSource<P, T>,
        render: java.util.function.BiFunction<P, T, I>,
    ): JavaMenuBuilder<P, I> = apply { delegate.pagination(slots, pageSize, source, render::apply) }

    /** Uses a custom Java page provider. */
    public fun pageProvider(
        slots: List<Int>,
        provider: MenuPageProvider<P, I>,
    ): JavaMenuBuilder<P, I> = apply { delegate.pageProvider(slots, provider) }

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

    /** Reads a player-specific value through its runtime-checked key type. */
    public fun <T : Any> get(key: MenuKey<T>): T?

    /** Stores a player-specific value using a typed key. */
    public fun <T : Any> put(key: MenuKey<T>, value: T)

    /** Removes and returns a custom session value. */
    public fun remove(key: String): Any?

    /** Sets the zero-based current page and total page count. */
    public fun page(page: Int, pageCount: Int)

    /** Opens a child menu for this player while preserving this session's state. */
    public fun open(menu: MenuSpec<P, I>)

    /** Returns to the previous menu, or false when this is the root menu. */
    public fun back(): Boolean

    /** Closes this player's menu session and releases its resources. */
    public fun close()
}

/** Platform-neutral contract used by the runtime to request one rendered page. */
public interface MenuPageProvider<P, I> {
    public fun load(player: P, state: MenuState): CompletionStage<MenuPage<I>>

    /** Cancels source-owned work for a request that no longer belongs to the active render. */
    public fun cancel(player: P, pending: CompletionStage<MenuPage<I>>): Unit = Unit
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

    /** Opens native anvil-based text input when the platform supports it. Returns false otherwise. */
    public fun requestAnvil(
        player: P,
        title: Component,
        initialText: String,
        complete: (String) -> Unit,
        cancel: () -> Unit = {},
    ): Boolean = false
}
