# Inventory and Menus

> This API is available since Qavlen 0.5.6. The examples use the upcoming `v0.5.7` JitPack tag, which is not public yet; use `v0.5.6` until the release is available. The Gradle plugin remains unavailable until its exact version is listed in the Plugin Portal.

This page covers Qavlen's unified menu API for Paper, Folia, and Minestom. The menu definition and session runtime are platform-neutral; each adapter creates a native inventory and schedules its operations safely. A menu definition can be reused, while every viewer has an independent session, page, navigation stack, and values.

## Install the menu modules

The Gradle plugin adds the API, runtime, and adapter for the selected platform:

```kotlin
plugins {
    id("io.github.quadrixyt18.qavlen") version "0.5.7"
    kotlin("jvm") version "2.4.21"
}

qavlen {
    platform("paper") // use "minestom" for a Minestom application
    modules { menu() }
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:<your-paper-version>") // Paper only
}
```

The selected platform API remains a dependency of the application. For a manually managed build, add `qavlen-menu-api` and `qavlen-menu-core`, followed by `qavlen-menu-paper` or `qavlen-menu-minestom`. Use the Qavlen BOM or the same explicit version for each artifact. Minestom itself must also be present in the application.

## A small Kotlin menu

Create and close one adapter with the plugin lifecycle. The Paper adapter supports Paper and Folia:

```kotlin
private lateinit var menus: PaperMenus

override fun onEnable() {
    menus = PaperMenus(this)
}

override fun onDisable() {
    menus.close()
}

fun openShop(player: Player) {
    val shop = menu<Player, ItemStack>("shop", Component.text("Shop"), rows = 3) {
        item(13, ItemBuilder.of(Material.DIAMOND).name(Component.text("Buy a diamond")).build()) { click ->
            purchase(click.player)
        }
    }
    menus.open(player, shop)
}
```

All clicks in the menu and player inventory are cancelled by the adapters before item movement. The handler receives a `MenuClickContext` with the viewer, slot, normalized button, and their session.

## Java builder

The Java API uses ordinary Java callbacks and does not expose Kotlin function types:

```java
MenuSpec<Player, ItemStack> shop = MenusApi.<Player, ItemStack>builder(
        "shop", Component.text("Shop"), 3)
    .item(13, ItemStack.of(Material.DIAMOND), click -> purchase(click.getPlayer()))
    .build();

menus.open(player, shop);
```

Use the trailing Kotlin lambda for ordinary synchronous click actions. Use `slotAsync` or `itemAsync` when a click action returns a `CompletionStage`; item providers can return a `CompletionStage` directly for asynchronous data loading. The adapters schedule inventory changes on the player's platform-owned thread.

## Dynamic items and refresh

Item providers receive the viewer and an immutable snapshot of their session state. Return a completed stage for inexpensive work, or run database/network work asynchronously and return its stage:

```kotlin
slot(4, MenuItemProvider { player, state ->
    CompletableFuture.supplyAsync { loadBalance(player.uniqueId) }
        .thenApply { balance -> balanceIcon(balance, state.page) }
})
refreshEvery(20)
```

The runtime ignores results from a render that became stale after navigation, refresh, or close. Providers must not access Bukkit or Minestom state from their worker thread; resolve platform values before starting background work, then return immutable data for the icon. Repeating refresh tasks are cancelled with the session.

## Per-player state and navigation

Each call to `open` creates a new session. Store values in `session.put` and read them from `MenuState.values`. Push another `MenuSpec` with `runtime.push(player, child)` and call `runtime.back(player)` to return to the previous screen. Closing the active inventory or disconnecting releases that player's session and refresh task.

## Pagination, filtering, and sorting

`MenuPages` is a platform-neutral collection helper. It snapshots the input, applies a predicate and comparator, and clamps page indices. Use the `MenuState.page` value in item providers and update it from previous/next actions:

```kotlin
val pages = MenuPages(players, pageSize = 45)
    .filter { it.isOnline }
    .sort(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

// Render the entry at a content slot from pages.page(state.page).
// Navigation actions call session.page(session.state.page + 1, pages.pageCount).
```

`MenuLayout` validates reusable content and decoration slots. `MenuTemplate` combines a layout with shared slot configuration; per-menu configuration can add or replace slots after the template is applied.

## Confirmation and text input

`confirmationMenu(...)` builds yes/no actions with the same session and click protection. `PaperMenus` and `MinestomMenus` implement `MenuTextInput` using the native platform chat event. It consumes one message privately and has explicit completion and cancellation callbacks; it does not use NMS, packets, or reflection. Close the input adapter with the plugin/runtime lifecycle.

## Item builders

Paper projects can use `de.quadrixyt.qavlen.paper.ItemBuilder` for Adventure names and lore, translation rendering, enchantments, glint, model keys, custom model data, tooltip visibility, player profiles, and persistent data. Minestom provides `MinestomItemBuilder` for immutable item stacks with amount, name, and lore. Platform-specific item metadata remains in the adapter's native item API.

## Minestom

Create one `MinestomMenus` instance after `MinecraftServer.init()`, reuse `MenuSpec<Player, ItemStack>` definitions, and call `menus.open(player, spec)`. Each session gets its own `ContainerInventory`; the adapter uses the player's scheduler and cancels `InventoryPreClickEvent` before inventory changes. Close `MinestomMenus` when the server shuts down.

## Current scope

The shared layout models chest inventories with one to six rows. Item metadata remains platform-specific, so use Paper's `ItemBuilder` or Minestom's item API for native components. Text prompts currently use one private chat message; anvil and sign editor inputs are not part of this release.

## Migration from 0.5.5

The previous `Menu`, `PaginatedMenu`, `MenuClick`, `ClickHandler`, and `Menus.install(plugin)` types have been removed from the Paper module. Replace the global listener installation with a lifecycle-owned `PaperMenus` instance. Build immutable definitions with `menu(...)` or `MenusApi.builder(...)`, move per-viewer values and page state to the session, and use `MenuPages` for filtering and sorting. The same definition shape works with Minestom; only native item construction and adapter creation differ.
