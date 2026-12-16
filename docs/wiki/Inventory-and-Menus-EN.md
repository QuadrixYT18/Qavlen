# Menus

**English** · [Deutsch](Inventory-and-Menus.md)

Define a menu once and open a separate session for each player. Sessions hold navigation, page and component state. On Qavlen 0.6.5, use `platform("paper")` or `platform("minestom")` with `modules { menu() }` to select the matching adapter.

The common API owns menu definitions, session state, navigation, layout validation, asynchronous item providers, reusable page sources, and timed item animation. Paper/Folia and Minestom adapters own native inventories, events, and player-thread scheduling.

## Titles, MiniMessage, and translations

### Localized confirmation dialog

Render the title, message and buttons for the player before opening the dialog. `showConfirmation` schedules display and callbacks on the entity scheduler. Add the keys to your language files.

```kotlin
menus.showConfirmation(
    player,
    messages.render(player, "shop.confirm.title"),
    messages.render(player, "shop.confirm.message", mapOf("coins" to 250)),
    messages.render(player, "shop.confirm.yes"),
    messages.render(player, "shop.confirm.no"),
    { messages.send(player, "shop.purchased") },
    { messages.send(player, "shop.cancelled") },
)
```

```java
menus.showConfirmation(
    player,
    messages.render(player, "shop.confirm.title"),
    messages.render(player, "shop.confirm.message", Map.of("coins", 250)),
    messages.render(player, "shop.confirm.yes"),
    messages.render(player, "shop.confirm.no"),
    () -> messages.send(player, "shop.purchased"),
    () -> messages.send(player, "shop.cancelled")
);
```

MiniMessage and optional PlaceholderAPI placeholders work in the dialog as well.

A title can be plain text, an Adventure component or a translation key. Inject `PaperMenus` and call `menus.menu` with a key. The title is rendered for the player opening the menu. MiniMessage and optional PlaceholderAPI substitutions also work in titles.

```kotlin
@Command("shop", description = "shop.command")
class ShopCommand(
    private val messages: AdventureMessages,
    private val menus: PaperMenus,
) {
    private val shop = menus.menu("shop", "shop.title", rows = 3) {
        button(13, ItemStack.of(Material.DIAMOND)) {
            messages.send(player, "shop.balance", mapOf("coins" to 250))
            session.close()
        }
    }

    @Execute
    fun open(@Sender player: Player) {
        menus.open(player, shop)
    }
}
```

```java
@Command(name = "shop", description = "shop.command")
public final class ShopCommand {
    private final AdventureMessages messages;
    private final PaperMenus menus;

    public ShopCommand(AdventureMessages messages, PaperMenus menus) {
        this.messages = messages;
        this.menus = menus;
    }

    @Execute
    public void open(@Sender Player player) {
        var shop = menus.localizedBuilder("shop", "shop.title", 3)
            .item(13, ItemStack.of(Material.DIAMOND), click -> {
                messages.send(click.getPlayer(), "shop.balance", Map.of("coins", 250));
                click.getSession().close();
            }).build();
        menus.open(player, shop);
    }
}
```

For static titles, use `PaperMenus.menu(id, text, rows)` or its component overload. See [Paper](Paper-EN.md) for language files and service registration.

## First menu

Select `platform("paper", "26.3")` and `modules { menu() }` in the Qavlen
Gradle block. The plugin adds the Paper API to `compileOnly` automatically.
For Minestom, select `platform("minestom")` and provide the Minestom runtime.

Kotlin on Paper:

```kotlin
val shop = PaperMenus.menu("shop", "Shop", rows = 3) {
    button(13, ItemStack.of(Material.DIAMOND)) {
        purchase(player)
        session.close()
    }
}

menus.open(player, shop)
```

With `QavlenPaperPlugin` and `modules { menu() }`, inject `PaperMenus` into a
`@Service`, command or listener constructor. Qavlen creates it, registers its
events and closes it on shutdown. Existing `JavaPlugin` applications can create
and close `PaperMenus` themselves. The adapter also works on Folia. Minestom
supports the same Kotlin syntax through `MinestomMenus.menu`.

Java uses a fluent builder with Java callback types:

```java
MenuSpec<Player, ItemStack> shop = MenusApi.<Player, ItemStack>builder(
        "shop", Component.text("Shop"), 3)
    .item(13, ItemStack.of(Material.DIAMOND), click -> {
        purchase(click.getPlayer());
        click.getSession().close();
    })
    .build();

menus.open(player, shop);
```

## Layouts

Use slot numbers for small menus. For repeated layouts, `MenuLayout.fromPattern` accepts nine characters per row: `.` is configurable content, `#` is a fixed decoration slot, and spaces or `-` are unavailable.

```kotlin
val shopLayout = MenuLayout.fromPattern(
    "#########",
    "#.......#",
    "#.......#",
    "###---###",
)

val shop = PaperMenus.menu("shop", Component.text("Shop"), rows = 4) {
    layout(shopLayout)
    item(10, diamondItem) { click -> buy(click.player) }
}
```

Layouts reject rows of the wrong width, unsupported markers, overlapping slots, and slot indices outside the inventory. `MenuTemplate` reuses a layout and its configured items across definitions.

Java can reuse the same validated layout with a Java template:

```java
MenuLayout layout = MenuLayout.fromPattern(
    "#########",
    "#.......#",
    "#.......#",
    "###---###"
);
JavaMenuTemplate<Player, ItemStack> template = MenusApi.template(layout, builder ->
    builder.item(10, diamondItem, click -> buy(click.getPlayer())));
MenuSpec<Player, ItemStack> shop = MenusApi.builder("shop", Component.text("Shop"), template).build();
```

## Sessions and navigation

Definitions can be shared across viewers. Each call to `open` creates an independent session. Put values and page state on that session; do not keep viewer state in a shared menu definition.

```kotlin
val parent = PaperMenus.menu("parent", Component.text("Parent"), 1) {
    item(4, arrowItem) { it.session.open(childMenu) }
}

// In a menu callback:
click.session.back()  // false at the root menu
click.session.close() // releases this viewer's session and refresh task
```

Java receives the same independent session when opening a menu:

```java
MenuSession<Player, ItemStack> session = menus.open(player, shop);
session.put("filter", "rare");
session.page(1, 3);
session.close();
```

Session values are available through `session.put(key, value)` and the immutable `MenuState.values` snapshot passed to providers. Kotlin and Java can use runtime-checked `MenuKey` values when they want typed access. Page position is stored per navigation entry, so returning from a child restores the previous menu's page and page count. Changes to session state schedule a render on the platform thread.

```kotlin
val selectedProduct = menuKey<String>("selected-product")
click.session.put(selectedProduct, "diamond")
val selected = click.session.get(selectedProduct)
```

## Items, clicks, and refresh

An item can be static or provided for each player and render. Providers return `CompletionStage<I?>`, so slow data work can happen asynchronously. Do not access Bukkit or Minestom objects from a worker thread; resolve platform values on the owning thread before starting background work.

```kotlin
val playerId = player.uniqueId
slot(4, MenuItemProvider { player, state ->
    CompletableFuture.supplyAsync { accountService.balance(playerId) }
        .thenApply { balance -> balanceItem(balance, state.page) }
})
refreshEvery(20)
```

The runtime discards results from stale renders and closed sessions. Refresh intervals are measured in server ticks and their tasks are cancelled when a session ends or changes menu. Menu clicks and drags that touch the menu are cancelled before inventory movement; the shared API reports normalized click types to the configured callback.

Use the `toggle` helper for a boolean option. Its value and displayed item are isolated to each viewer's session. A reusable `MenuComponent` can install a group of slots into multiple definitions; Java can compose the same kind of reusable group with `JavaMenuBuilder.component(Consumer)`:

```kotlin
toggle(
    index = 13,
    key = "sounds",
    enabledItem = soundOnItem,
    disabledItem = soundOffItem,
    initial = true,
) { click, enabled ->
    settings.setSounds(click.player, enabled)
}
```

## Pagination

`MenuPages` snapshots a collection, then applies filtering and sorting before slicing it into pages. `pageItems` binds that source to the content slots and initializes the session's page count:

```kotlin
val pages = MenuPages(products, pageSize = 2)
    .filter { it.enabled }
    .sort(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

val shop = PaperMenus.menu("shop", Component.text("Shop"), rows = 1) {
    pageItems(listOf(0, 1), pages) { _, product -> product.icon }
    item(8, nextPageItem) { click ->
        click.session.page(click.session.state.page + 1, pages.pageCount)
    }
}
```

Previous and next controls remain ordinary slots. Use `MenuPageSource` when only one page should be fetched from a database or service:

```kotlin
val source = MenuPageSource<Player, Product> { viewer, page, pageSize, state ->
    val viewerId = viewer.uniqueId
    CompletableFuture.supplyAsync {
        val result = productRepository.search(
            viewerId,
            state.values["query"] as? String,
            page,
            pageSize,
        )
        MenuPage(result.items, result.pageCount)
    }
}

val shop = PaperMenus.menu("shop", Component.text("Shop"), rows = 6) {
    pagination((0 until 45).toList(), 45, source) { _, product -> product.icon }
    item(49, nextPageItem) { click ->
        click.session.page(click.session.state.page + 1, click.session.state.pageCount)
    }
}
```

Java uses `MenuPageSource` and `JavaMenuBuilder.pagination` for the same database-backed paging:

```java
MenuPageSource<Player, Product> source = (viewer, page, pageSize, state) ->
    CompletableFuture.supplyAsync(() -> productRepository.loadPage(viewer.getUniqueId(), page, pageSize));

MenuSpec<Player, ItemStack> shop = MenusApi.<Player, ItemStack>builder(
        "shop", Component.text("Shop"), 6)
    .pagination(IntStream.range(0, 45).boxed().toList(), 45, source,
        (viewer, product) -> product.icon())
    .item(49, nextPageItem, click -> {
        MenuState state = click.getSession().getState();
        click.getSession().page(state.getPage() + 1, state.getPageCount());
    })
    .build();
```

The source receives the player's immutable state snapshot, so filters and search terms remain session-scoped. It supplies the current page count. Run database access asynchronously and avoid using platform objects on the worker thread.

## Animation and components

`animate` renders a timed sequence independently for each viewer and stops its timer when the session closes. Multiple animation slots share the fastest required refresh interval, and adapters only write slots whose item changed:

```kotlin
val status = PaperMenus.menu("status", Component.text("Status"), rows = 1) {
    animate(4, MenuAnimation(listOf(loadingOne, loadingTwo, loadingThree), intervalTicks = 5))
}
```

Java can make the same slot dynamic with an item provider and a refresh interval:

```java
List<ItemStack> frames = List.of(loadingOne, loadingTwo, loadingThree);
JavaMenuBuilder<Player, ItemStack> status = MenusApi.<Player, ItemStack>builder(
        "status", Component.text("Status"), 1)
    .slot(4, (player, state) -> CompletableFuture.completedFuture(
        frames.get((int) ((System.nanoTime() / 250_000_000L) % frames.size()))), click -> {})
    .refreshEvery(5L);

menus.open(player, status.build());
```

The provider is re-evaluated for each viewer every five ticks. Kotlin's `animate` helper also manages per-session animation start, pause and cleanup state.

`toggle` provides a session-scoped boolean component, and `confirmationMenu` builds a reusable yes/no menu from two slots. Other controls can be composed from normal slots, session state, and page helpers. Use a page source when only the current result page should be loaded from a database or service.

## Text input

`PaperMenus` and `MinestomMenus` implement `MenuTextInput` with a private one-message chat prompt. Paper also provides native anvil text input; when it is opened from a Qavlen menu, completion returns the viewer to that menu. Minestom currently uses the chat prompt.

```kotlin
menus.request(player, messages.render(player, "input.name.prompt", emptyMap()), { name ->
    search(name)
}, {
    // The player cancelled or the prompt was replaced.
})

// Prefer Paper's native anvil field where available; keep localized chat as fallback.
val searchPrompt = messages.render(player, "input.search.prompt", emptyMap())
if (!menus.requestAnvil(player, searchPrompt, "", ::search)) {
    menus.request(player, searchPrompt, ::search)
}

menus.showConfirmation(
    player,
    messages.render(player, "profile.delete.title", emptyMap()),
    messages.render(player, "profile.delete.message", emptyMap()),
    messages.render(player, "common.confirm", emptyMap()),
    messages.render(player, "common.cancel", emptyMap()),
    Runnable { deleteProfile(player) },
    Runnable { reopenProfileMenu(player) },
)
```

Paper exposes Java-friendly `Consumer` and `Runnable` overloads for chat and
anvil input, plus its native confirmation dialog:

```java
menus.requestText(player, messages.render(player, "input.name.prompt", Map.of()), name -> search.accept(name));

Component searchPrompt = messages.render(player, "input.search.prompt", Map.of());
if (!menus.requestAnvilText(player, searchPrompt, "", search::accept)) {
    menus.requestText(player, searchPrompt, name -> search.accept(name));
}

menus.showConfirmation(
    player,
    messages.render(player, "profile.delete.title", Map.of()),
    messages.render(player, "profile.delete.message", Map.of()),
    messages.render(player, "common.confirm", Map.of()),
    messages.render(player, "common.cancel", Map.of()),
    () -> deleteProfile(player),
    () -> reopenProfileMenu(player));
```

Paper also exposes `showConfirmation`, backed by Paper's native Dialog API. Check `supportedCapabilities` before calling platform-specific behavior. Both adapters provide managed chest and hopper menus. Paper advertises native anvil input and native dialogs; Minestom does not advertise either capability. Resolve titles, prompt text, dialog body and button labels to Components for the viewing player before opening the UI.

For native containers, `PaperMenus.openNative(player, MenuType, title)` uses Paper's `MenuType` API; `MinestomMenus.openNative(player, InventoryType, title)` uses Minestom's native inventory type. Both return a future and schedule creation/opening on the player's scheduler. Native views retain their platform interactions and are not managed `MenuSpec` sessions. Managed menu slots remain protected by default.

Paper 26.3 provides native generic 9-slot views (one to six rows), a 3×3 grid, Crafter, Anvil, Beacon, Blast Furnace, Brewing Stand, Crafting, Enchantment, Furnace, Grindstone, Hopper, Lectern, Loom, Merchant, Shulker Box, Smithing, Smoker, Cartography Table, and Stonecutter menu types. Minestom 2026.12.07b provides chest views (one to six rows), 3×3 window, Crafter, Anvil, Beacon, Blast Furnace, Brewing Stand, Crafting, Enchantment, Furnace, Grindstone, Hopper, Lectern, Loom, Merchant, Shulker Box, Smithing, Smoker, Cartography, and Stonecutter inventory types. The native adapters accept the platform's type directly:

```kotlin
// Paper: opens the real player crafting view with vanilla behavior.
menus.openNative(player, MenuType.CRAFTING, Component.text("Crafting"))

// Minestom: the same native inventory type is available through Minestom.
menus.openNative(player, InventoryType.CRAFTING, Component.text("Crafting"))
```

These are platform-native views, not managed GUI slots. The common API does not intercept their functional interactions or provide managed sessions for them. `NATIVE_CRAFTING` and `NATIVE_MERCHANT` capabilities are available on both adapters; native dialogs and anvil-based text input are Paper-only.

## Platform support

| Backend | Inventory and scheduling | Text input and dialogs | Current limits |
| --- | --- | --- | --- |
| Paper | Paper `MenuType` views; entity scheduler | Private chat, native anvil, and native confirmation dialogs | Managed menus are chest/hopper; native views keep platform interaction behavior |
| Folia | Same Paper adapter; entity-owned scheduling | Private chat, native anvil, and native confirmation dialogs | Operations must stay on the viewer's entity scheduler |
| Minestom | Native chest/hopper and selectable `InventoryType`; player scheduler | Private chat response | Native anvil text input and dialogs are not exposed by the adapter |

Paper item metadata is built with Qavlen's `de.quadrixyt.qavlen.paper.ItemBuilder`; Minestom uses its native `ItemStack` API or `MinestomItemBuilder`. The shared menu API has no mandatory Minecraft dependency.
