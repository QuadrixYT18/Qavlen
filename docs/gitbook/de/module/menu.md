---
icon: table-cells
---

# Menu

Definiere ein Menü **einmal** und öffne für jeden Spieler eine eigene Sitzung. Sitzungen halten Navigation, Seiten- und Komponentenzustand. Die gemeinsame API kümmert sich um Definitionen, Layouts, Navigation, asynchrone Item-Provider und Animation. Die Adapter für **Paper/Folia** und **Minestom** kümmern sich um native Inventare, Events und das Scheduling auf dem Spieler-Thread.

{% hint style="info" %}
Den passenden Adapter (`qavlen-menu-paper` oder `qavlen-menu-minestom`) fügt das Gradle-Plugin je nach gewählter Plattform **automatisch** hinzu. Du wählst ihn nicht selbst.
{% endhint %}

## Installation

{% tabs %}
{% tab title="build.gradle.kts" %}
```kotlin
qavlen {
    platform("paper", "26.3") // oder "minestom"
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

Auf Minestom nimmst du `qavlen-menu-minestom`. Die Plattform-API fügst du selbst hinzu, siehe [Einrichtung](../einfuhrung/setting-up.md).
{% endtab %}
{% endtabs %}

## Dein erstes Menü

Mit `QavlenPaperPlugin` und `menu()` injizierst du `PaperMenus` in den Konstruktor eines `@Service`, Befehls oder Listeners. Qavlen erzeugt es, registriert seine Events und schließt es beim Herunterfahren.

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

Minestom unterstützt dieselbe Kotlin-Syntax über `MinestomMenus.menu`.

## Übersetzte Titel

Ein Titel kann einfacher Text, eine Adventure-Komponente oder ein **Übersetzungsschlüssel** sein. Der Titel wird für den Spieler gerendert, der das Menü öffnet. Eine Definition bedient so jede Sprache.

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

MiniMessage und optionale PlaceholderAPI-Platzhalter funktionieren in Titeln und Dialogen. Sprachdateien siehe [Paper](../plattformen/paper.md).

## Layouts

`MenuLayout.fromPattern` nimmt neun Zeichen pro Zeile: `.` ist konfigurierbarer Inhalt, `#` ist ein fester Dekorationsslot, Leerzeichen oder `-` sind ungenutzt.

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

Layouts lehnen Zeilen mit falscher Breite, nicht unterstützte Markierungen, überlappende Slots und Slotnummern außerhalb des Inventars ab. `MenuTemplate` verwendet ein Layout samt Items über mehrere Definitionen hinweg wieder.

## Sitzungen und Navigation

Definitionen werden geteilt. Jeder Aufruf von `open` erzeugt eine **unabhängige Sitzung**. Halte Betrachter-Zustand in der Sitzung, nie in der geteilten Definition.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val parent = PaperMenus.menu("parent", Component.text("Parent"), 1) {
    item(4, arrowItem) { it.session.open(childMenu) }
}

click.session.back()  // false im Wurzelmenü
click.session.close() // gibt Sitzung und Refresh-Task dieses Betrachters frei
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

## Asynchron ladende Items

Item-Provider liefern `CompletionStage`, langsame Daten können also im Hintergrund laden. Greife nicht von einem Worker-Thread auf Bukkit- oder Minestom-Objekte zu.

## Bestätigungsdialog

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
