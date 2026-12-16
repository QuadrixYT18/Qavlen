# Inventare und Menüs

**Deutsch** · [English](Inventory-and-Menus-EN.md)

Definiere ein Menü einmal und öffne für jeden Spieler eine eigene Sitzung. Layout, Navigation und Seitenzustand sind unabhängig vom Serveradapter. Paper/Folia und Minestom übernehmen native Inventare und die Ausführung auf dem jeweiligen Spieler-Thread. Wähle `platform(...)` und `modules { menu() }`.

## Titel, MiniMessage und Übersetzungen

### Übersetzter Bestätigungsdialog

Rendere Titel, Nachricht und Schaltflächen für den Spieler vor dem Öffnen. `showConfirmation` plant Anzeige und Rückrufe auf dem Entity-Scheduler. Ergänze die verwendeten Schlüssel in deinen Sprachdateien.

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

Auch im Dialog funktionieren MiniMessage und optionale PlaceholderAPI-Platzhalter.

Ein Titel kann als Text, Adventure-Komponente oder Übersetzungsschlüssel angegeben werden. Injiziere `PaperMenus` in deinen Dienst oder Befehl und verwende `menus.menu` mit einem Schlüssel. Der Titel wird beim Öffnen für den jeweiligen Spieler gerendert. MiniMessage und optionale PlaceholderAPI-Platzhalter funktionieren auch im Titel.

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

Für einen festen Titel funktionieren weiterhin `PaperMenus.menu(id, text, rows)` und die Variante mit einer Adventure-Komponente. Die Sprachdateien und die Registrierung erklärt [Paper und Folia](Paper.md).

## Erstes Menü

Wähle im Gradle-Plugin Paper mit `menu()`. Injiziere `PaperMenus` in einen `@Service` oder einen automatisch entdeckten Befehl. Die statische Kotlin-DSL definiert Slots und Klickaktionen. Öffne das Menü über `menus.open(player, menu)`. Java verwendet den flüssigen Builder mit Java-Callbacks. Für übersetzte Titel steht `localizedBuilder` zur Verfügung.

```kotlin
val shop = PaperMenus.menu("shop", "Shop", rows = 3) {
    button(13, ItemStack.of(Material.DIAMOND)) {
        purchase(player)
        session.close()
    }
}

menus.open(player, shop)
```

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

Für wiederkehrende Layouts liest `MenuLayout.fromPattern` Zeilen mit genau neun Zeichen. `.` markiert Inhaltsplätze, `#` feste Dekoration, Leerzeichen und Bindestriche gesperrte Plätze. Ungültige Zeilen, doppelte Slots und überlappende Bereiche werden abgelehnt. Wiederverwendbare Vorlagen können in mehrere Menüs eingebaut werden.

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

## Sitzungen und Navigation

Jedes Öffnen erzeugt eine eigene Sitzung. Mit `session.put` speicherst du Werte pro Spieler, mit `back()` kehrst du zum vorherigen Menü zurück. Seitenzahl und Seitenposition bleiben je Navigationseintrag erhalten. `MenuKey` ermöglicht typgeprüfte Werte. Speichere spielerspezifischen Zustand in der Sitzung.

```kotlin
val parent = PaperMenus.menu("parent", Component.text("Parent"), 1) {
    item(4, arrowItem) { it.session.open(childMenu) }
}

// In a menu callback:
click.session.back()  // false at the root menu
click.session.close() // releases this viewer's session and refresh task
```

```java
MenuSession<Player, ItemStack> session = menus.open(player, shop);
session.put("filter", "rare");
session.page(1, 3);
session.close();
```

```kotlin
val selectedProduct = menuKey<String>("selected-product")
click.session.put(selectedProduct, "diamond")
val selected = click.session.get(selectedProduct)
```

## Gegenstände, Klicks und Aktualisierung

Ein Slot kann einen festen Gegenstand oder einen asynchronen Anbieter verwenden. Nutze Plattformobjekte nur auf dem zuständigen Spieler-Thread. Alte Ergebnisse geschlossener oder inzwischen aktualisierter Sitzungen werden verworfen. `refreshEvery` arbeitet in Ticks. Klicks und Ziehen im verwalteten Inventar werden abgefangen, die Aktion erhält den normalisierten Klicktyp.

Anbieter geben ein `CompletionStage<I?>` zurück. Löse Bukkit- oder Minestom-Werte auf dem zuständigen Thread auf, bevor du Daten im Hintergrund lädst. Die Plattform schreibt nur geänderte Slots zurück. Beim Schließen oder Wechseln des Menüs werden die zugehörigen Aktualisierungsaufgaben beendet.

```kotlin
val playerId = player.uniqueId
slot(4, MenuItemProvider { player, state ->
    CompletableFuture.supplyAsync { accountService.balance(playerId) }
        .thenApply { balance -> balanceItem(balance, state.page) }
})
refreshEvery(20)
```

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

## Seitennavigation

`MenuPages` filtert und sortiert eine Momentaufnahme. `pageItems` verteilt die Ergebnisse auf Inhaltsplätze. Für Datenbanken liefert `MenuPageSource` jeweils eine Seite mit der Gesamtseitenzahl. Java verwendet `JavaMenuBuilder.pagination`. Führe Datenbankzugriffe außerhalb des Serverthreads aus und übergebe unveränderliche Daten.

Vorherige und nächste Seite sind gewöhnliche Slots mit einer Aktion. Die Seitenquelle erhält den unveränderlichen Sitzungszustand und kann daraus beispielsweise Suchfilter lesen. Kehrst du aus einem Untermenü zurück, werden die Seitenposition und die Seitenzahl des vorherigen Menüs wiederhergestellt.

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

## Animationen und Komponenten

`animate` wechselt Gegenstände in einem Tick-Intervall pro Sitzung. Beim Schließen wird der Timer beendet. Mehrere Animationen teilen sich die schnellste Aktualisierung. `toggle` speichert einen booleschen Wert pro Sitzung, `confirmationMenu` erstellt eine Ja-Nein-Auswahl. Wiederverwendbare Komponenten können Gruppen von Slots installieren. Java erreicht dynamische Slots über Anbieter und `refreshEvery`.

Mit `MenuTemplate` kannst du ein geprüftes Layout für mehrere Menüs wiederverwenden. Eine `MenuComponent` bündelt wiederkehrende Slots. Java kann solche Gruppen über `JavaMenuBuilder.component(Consumer)` einfügen. Zustände wie ein aktivierter Schalter bleiben in der Sitzung des jeweiligen Spielers.

```kotlin
val status = PaperMenus.menu("status", Component.text("Status"), rows = 1) {
    animate(4, MenuAnimation(listOf(loadingOne, loadingTwo, loadingThree), intervalTicks = 5))
}
```

```java
List<ItemStack> frames = List.of(loadingOne, loadingTwo, loadingThree);
JavaMenuBuilder<Player, ItemStack> status = MenusApi.<Player, ItemStack>builder(
        "status", Component.text("Status"), 1)
    .slot(4, (player, state) -> CompletableFuture.completedFuture(
        frames.get((int) ((System.nanoTime() / 250_000_000L) % frames.size()))), click -> {})
    .refreshEvery(5L);

menus.open(player, status.build());
```

## Texteingabe

Beide Adapter unterstützen eine private Chat-Eingabe. Paper bietet zusätzlich eine native Amboss-Eingabe und Bestätigungsdialoge. Der Amboss stellt das vorherige verwaltete Menü wieder her. Übergib Titel, Text und Schaltflächen als Komponenten. Für andere native Inventartypen verwende `openNative`. Diese Ansichten behalten ihre Plattforminteraktionen und sind keine verwalteten Menü-Sitzungen.

`PaperMenus.openNative` und `MinestomMenus.openNative` planen das Öffnen auf dem Spieler-Scheduler und liefern ein Future zurück. Paper verwendet dafür `MenuType`, Minestom `InventoryType`. Die gemeinsame Menü-API kontrolliert die Interaktionen dieser nativen Ansichten nicht. Verwende ein verwaltetes Menü, wenn Qavlen die Slots schützen und Klicks an deine Aktionen weitergeben soll.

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

```kotlin
// Paper: opens the real player crafting view with vanilla behavior.
menus.openNative(player, MenuType.CRAFTING, Component.text("Crafting"))

// Minestom: the same native inventory type is available through Minestom.
menus.openNative(player, InventoryType.CRAFTING, Component.text("Crafting"))
```

## Plattformunterstützung

Paper und Folia unterstützen Truhen, Trichter, native Dialoge und Amboss-Eingaben. Minestom unterstützt verwaltete Truhen und Trichter sowie Chat-Eingaben. Beide Adapter können native Inventartypen öffnen. Auf Folia müssen Spieleroperationen auf dem Entity-Scheduler bleiben. Nutze `supportedCapabilities`, wenn du plattformspezifische Funktionen auswählst.

| Plattform | Inventare und Scheduler | Texteingabe und Dialoge | Grenzen |
| --- | --- | --- | --- |
| Paper | Paper-`MenuType` und Entity-Scheduler | Privater Chat, Amboss und native Bestätigungsdialoge | Verwaltete Menüs sind Truhen oder Trichter. Native Ansichten behalten Plattforminteraktionen |
| Folia | Gleicher Paper-Adapter mit Entity-Scheduler | Privater Chat, Amboss und native Bestätigungsdialoge | Operationen gehören auf den Entity-Scheduler des Spielers |
| Minestom | Truhe, Trichter und native `InventoryType`, Spieler-Scheduler | Private Chat-Antwort | Keine native Amboss-Eingabe oder Dialoge im Adapter |
