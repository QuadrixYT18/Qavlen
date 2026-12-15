# Menus

Define a menu once and open a separate session for each player. Sessions hold navigation, page and component state. On Qavlen 0.5.9, use `platform("paper")` or `platform("minestom")` with `modules { menu() }` to select the matching adapter.

The common API owns menu definitions, session state, navigation, layout validation, asynchronous item providers, reusable page sources, and timed item animation. Paper/Folia and Minestom adapters own native inventories, events, and player-thread scheduling.

## First menu

Select the menu module and the application's platform as described in [Gradle Plugin](Gradle-Plugin). Keep the platform API in the application: Qavlen's Paper adapter is `compileOnly`, and the Minestom API is supplied by the Minestom application.

Kotlin on Paper:

```kotlin
val shop = PaperMenus.menu("shop", Component.text("Shop"), rows = 3) {
    slot(13) {
        item(ItemBuilder.of(Material.DIAMOND).name(Component.text("Buy a diamond")).build())
        onClick { click ->
            purchase(click.player)
            click.session.close()
        }
    }
}

menus.open(player, shop)
```

Create one `PaperMenus` during plugin startup and close it during shutdown. The same adapter works on Folia and schedules inventory operations through the viewer's entity scheduler.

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

The source receives the player's immutable state snapshot, so filters and search terms remain session-scoped. It supplies the current page count. Run database access asynchronously and avoid using platform objects on the worker thread.

## Animation and components

`animate` renders a timed sequence independently for each viewer and stops its timer when the session closes. Multiple animation slots share the fastest required refresh interval, and adapters only write slots whose item changed:

```kotlin
val status = PaperMenus.menu("status", Component.text("Status"), rows = 1) {
    animate(4, MenuAnimation(listOf(loadingOne, loadingTwo, loadingThree), intervalTicks = 5))
}
```

`toggle` provides a session-scoped boolean component, and `confirmationMenu` builds a reusable yes/no menu from two slots. Other controls can be composed from normal slots, session state, and page helpers. Use a page source when only the current result page should be loaded from a database or service.

## Text input

`PaperMenus` and `MinestomMenus` implement `MenuTextInput` with a private one-message chat prompt. Paper also provides native anvil text input; when it is opened from a Qavlen menu, completion returns the viewer to that menu. Minestom currently uses the chat prompt.

```kotlin
menus.request(player, Component.text("Enter a name"), { name ->
    search(name)
}, {
    // The player cancelled or the prompt was replaced.
})

// Prefer Paper's native anvil text field where available; keep chat as a fallback.
if (!menus.requestAnvil(player, Component.text("Search"), "", ::search)) {
    menus.request(player, Component.text("Search"), ::search)
}

menus.showConfirmation(
    player,
    Component.text("Delete profile?"),
    Component.text("This cannot be undone."),
    Component.text("Delete"),
    Component.text("Cancel"),
    Runnable { deleteProfile(player) },
    Runnable { reopenProfileMenu(player) },
)
```

Paper also exposes `showConfirmation`, backed by Paper's native Dialog API. Check `supportedCapabilities` before calling platform-specific behavior. Both adapters provide managed chest and hopper menus. Paper advertises native anvil input and native dialogs; Minestom does not advertise either capability.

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

## Migration from 0.5.7

Menu APIs are not source- or binary-compatible across this rewrite. Replace old `Menu`, `PaginatedMenu`, `MenuClick`, `ClickHandler`, and `Menus.install(plugin)` usage with a `PaperMenus` or `MinestomMenus` instance, immutable `MenuSpec` definitions, and player-scoped `MenuSession` state. Replace runtime-level navigation calls with `click.session.open(menu)`, `click.session.back()`, and `click.session.close()`. Existing Qavlen modules outside `menu:*` are unchanged by this menu migration.
