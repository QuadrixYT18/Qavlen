---
icon: table-cells
---

# Menu

Define a menu **once** and open a separate session for every player. Sessions hold navigation, page and component state. The common API handles definitions, layouts, navigation, async item providers and animation. The **Paper/Folia** and **Minestom** adapters handle native inventories, events and player-thread scheduling.

{% hint style="info" %}
The matching adapter (`qavlen-menu-paper` or `qavlen-menu-minestom`) is added **automatically** by the Gradle plugin, depending on your platform. You do not select it yourself.
{% endhint %}

## Installation

{% tabs %}
{% tab title="build.gradle.kts" %}
```kotlin
qavlen {
    platform("paper", "26.3") // or "minestom"
    modules { menu() }
}
```
{% endtab %}

{% tab title="build.gradle" %}
```groovy
qavlen {
    platform 'paper', '26.3'
    modules { menu() }
}
```
{% endtab %}

{% tab title="pom.xml" %}
```xml
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-menu-paper</artifactId>
</dependency>
```

Use `qavlen-menu-minestom` on Minestom. Add the platform API yourself, see [Setting up](../introduction/setting-up.md).
{% endtab %}
{% endtabs %}

## Your first menu

With `QavlenPaperPlugin` and `menu()`, inject `PaperMenus` into a `@Service`, command or listener constructor. Qavlen creates it, registers its events and closes it on shutdown.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val shop = PaperMenus.menu("shop", "Shop", rows = 3) {
    button(13, ItemStack.of(Material.DIAMOND)) {
        purchase(player)
        session.close()
    }
}

menus.open(player, shop)
```
{% endtab %}

{% tab title="Java" %}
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
{% endtab %}
{% endtabs %}

Minestom supports the same Kotlin syntax through `MinestomMenus.menu`.

## Translated titles

A title can be plain text, an Adventure component or a **translation key**. The title is rendered for the player who opens the menu, so one definition serves every language.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
private val shop = menus.menu("shop", "shop.title", rows = 3) {
    button(13, ItemStack.of(Material.DIAMOND)) {
        messages.send(player, "shop.balance", mapOf("coins" to 250))
        session.close()
    }
}
```
{% endtab %}

{% tab title="Java" %}
```java
var shop = menus.localizedBuilder("shop", "shop.title", 3)
    .item(13, ItemStack.of(Material.DIAMOND), click -> {
        messages.send(click.getPlayer(), "shop.balance", Map.of("coins", 250));
        click.getSession().close();
    }).build();
```
{% endtab %}
{% endtabs %}

MiniMessage and optional PlaceholderAPI placeholders work in titles and dialogs. See [Paper](../platforms/paper.md) for language files.

## Layouts

`MenuLayout.fromPattern` takes nine characters per row: `.` is configurable content, `#` is a fixed decoration slot, and spaces or `-` are unused.

{% tabs %}
{% tab title="Kotlin" %}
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
{% endtab %}

{% tab title="Java" %}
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
{% endtab %}
{% endtabs %}

Layouts reject rows of the wrong width, unsupported markers, overlapping slots and slot numbers outside the inventory. `MenuTemplate` reuses a layout and its items across definitions.

## Sessions and navigation

Definitions are shared. Every call to `open` creates an **independent session**. Keep viewer state on the session, never in the shared definition.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val parent = PaperMenus.menu("parent", Component.text("Parent"), 1) {
    item(4, arrowItem) { it.session.open(childMenu) }
}

click.session.back()  // false at the root menu
click.session.close() // releases this viewer's session and refresh task
```
{% endtab %}

{% tab title="Java" %}
```java
MenuSession<Player, ItemStack> session = menus.open(player, shop);
session.put("filter", "rare");
session.page(1, 3);
session.close();
```
{% endtab %}
{% endtabs %}

## Items that load asynchronously

Item providers return `CompletionStage`, so slow data can load in the background. Do not touch Bukkit or Minestom objects from a worker thread.

## Confirmation dialog

{% tabs %}
{% tab title="Kotlin" %}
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
{% endtab %}

{% tab title="Java" %}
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
{% endtab %}
{% endtabs %}
