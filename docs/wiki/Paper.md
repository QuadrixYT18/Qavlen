# Paper und Folia

**Deutsch** · [English](Paper-EN.md)

Der Paper-Adapter verbindet Befehle, Dienste, Komponenten und Scheduler mit Paper und Folia. Wähle im Gradle-Plugin `platform("paper", "26.3")`. Für Menüs und Updates ergänze die jeweiligen Funktionen. `QavlenPaperPlugin` entdeckt Befehle und Listener und verwaltet Dienste.

Mit `./gradlew runServer` baust du das Plugin und startest einen lokalen Paper-Server. Für Folia wählst du `platform("folia", "26.3")` und startest `runFolia`. Die Optionen für Verzeichnis, Java und Download stehen unter [Gradle-Plugin](Gradle-Plugin.md#lokalen-server-starten).

## Befehle

Annotierte Befehle werden beim Build erfasst und über Papers Befehls-API registriert. `QavlenPaperPlugin` übernimmt die Registrierung. Bei einer vorhandenen `JavaPlugin`-Klasse kannst du einmal `PaperCommands.discover(this)` verwenden. Übersetzte Hilfetexte und Antworten werden für den Absender aufgelöst. Die native Befehlsbeschreibung wird einmal in der Standardsprache registriert.

```kotlin
override fun onEnable() {
    val translations = Translations.builder()
        .resources(javaClass.classLoader, "lang", listOf(Locale.ENGLISH, Locale.GERMAN))
        .directory(dataPath.resolve("lang"))
        .build()
    val commands = PaperCommands(this, CommandDispatcher(translations))
    commands.register(CoinsCommand())
}
```

```java
@Override
public void onEnable() {
    Translations translations = Translations.builder()
        .resources(getClass().getClassLoader(), "lang", List.of(Locale.ENGLISH, Locale.GERMAN))
        .directory(getDataPath().resolve("lang"))
        .build();
    PaperCommands commands = new PaperCommands(this, new CommandDispatcher(translations));
    commands.register(new CoinsCommand());
}
```

## Konfigurationsdateien

Lege Standarddateien unter `src/main/resources` ab. Übergib den Classloader des Plugins beim Laden. Bestehende Werte bleiben erhalten, fehlende Schlüssel werden ergänzt. Die vollständigen Regeln für Validierung und Neuladen stehen unter [Konfiguration](Configuration.md).

```kotlin
val messages = YamlConfig.load(dataPath.resolve("messages.yml"), javaClass.classLoader)
player.sendMessage(messages.getComponent("welcome", "player" to player.name))
```

## Nachrichten und Sprachen

Die automatische Sprachintegration ist für den Entwicklungsstand 0.6.5-SNAPSHOT beschrieben. Lege die Sprachdateien unter `src/main/resources/lang/` ab. Beim Start erkennt `QavlenPaperPlugin` die enthaltenen Dateien, kopiert sie in den Datenordner und registriert `AdventureMessages` als Dienst. Vorhandene Übersetzungen bleiben bei Updates erhalten. Neue Schlüssel werden ergänzt. Deutsch wird als Standard gewählt, sofern vorhanden, danach Englisch oder die erste vorhandene Sprache.

```yaml
# src/main/resources/lang/de.yml
shop:
  command: "Öffnet den Shop"
  title: "<gradient:#55ddff:#aa66ff><bold>Sternen-Shop</bold></gradient>"
  balance: "<gray>Dein Guthaben: <gold>{coins}</gold> Münzen</gray>"
```

```yaml
# src/main/resources/lang/en.yml
shop:
  command: "Opens the shop"
  title: "<gradient:#55ddff:#aa66ff><bold>Star Shop</bold></gradient>"
  balance: "<gray>Your balance: <gold>{coins}</gold> coins</gray>"
```

Injiziere den Dienst in einen automatisch entdeckten Befehl. Die Sprache wird beim Anzeigen anhand des Spielers gewählt. Das Menü kann einmal erstellt und für mehrere Spieler verwendet werden.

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

Ergänze `shop.command` in beiden Dateien. Der Befehlsbaum von Paper hat eine gemeinsame Beschreibung, die bei der Registrierung in der Standardsprache gesetzt wird. Antworten und Befehls-Hilfe verwenden die Sprache des jeweiligen Absenders.

### Komponenten in Paper

`messages.render(player, key)` liefert eine Adventure-Komponente. `renderLines` teilt einen mehrzeiligen Wert in einzelne Komponenten. Verwende diese für Titel, Dialoge, Bücher, Item-Namen und Lore. Tablist und Scoreboards kannst du für jeden Spieler separat rendern.

```kotlin
val title = messages.render(player, "shop.title")
player.showTitle(Title.title(title, messages.render(player, "shop.balance", mapOf("coins" to 250))))
player.sendPlayerListHeaderAndFooter(
    messages.render(player, "tab.header"),
    messages.render(player, "tab.footer"),
)
objective.displayName(messages.render(player, "scoreboard.title"))
team.prefix(messages.render(player, "scoreboard.team"))
bookMeta.pages(messages.renderLines(player, "book.rules"))
sign.getSide(Side.FRONT).line(0, messages.render(player, "sign.shop"))
sign.update()
```

```java
Component title = messages.render(player, "shop.title");
player.showTitle(Title.title(title, messages.render(player, "shop.balance", Map.of("coins", 250))));
player.sendPlayerListHeaderAndFooter(
    messages.render(player, "tab.header"), messages.render(player, "tab.footer"));
objective.displayName(messages.render(player, "scoreboard.title"));
team.prefix(messages.render(player, "scoreboard.team"));
bookMeta.pages(messages.renderLines(player, "book.rules"));
sign.getSide(Side.FRONT).line(0, messages.render(player, "sign.shop"));
sign.update();
```

Ein echtes Schild und ein gespeichertes Buch enthalten jeweils einen gemeinsamen Text. Für unterschiedliche Buchsprachen erstelle pro Spieler ein eigenes Item. Für ein Schild mit unterschiedlicher Sprache brauchst du eine spielerspezifische Darstellung, etwa eine virtuelle Anzeige. Ein normales Schild zeigt allen den zuletzt gespeicherten Text. Verwende auf Folia den zuständigen Entity- oder Region-Scheduler für Änderungen an Serverobjekten.

### PlaceholderAPI

Ist PlaceholderAPI installiert und aktiviert, ersetzt Qavlen Ausdrücke wie `%player_name%` beim Rendern für einen Spieler. Das Gradle-Plugin trägt PlaceholderAPI als optionale Paper-Abhängigkeit ein. Die Bibliothek wird nicht gebündelt. Ohne das Plugin bleiben solche Ausdrücke unverändert. Erweiterungen müssen auf dem Server installiert sein. Prüfe bei Folia, ob die jeweilige Erweiterung den Aufruf auf dem Spieler-Thread unterstützt.

```yaml
profile:
  greeting: "<green>Hallo %player_name%!</green>"
```

Eigene Werte wie `{coins}` kannst du als Map übergeben. Beide Arten werden als Text eingesetzt. Leere Übersetzungen ergeben `Value <key> is missing`. Der Gradle-Task `qavlenScanTranslations` ergänzt statische Schlüssel aus Kotlin-Dateien mit leeren Werten. Dynamisch zusammengesetzte Schlüssel und Java-Quellen musst du ergänzen.

Für eigene Ladepfade oder zusätzliche Sprachen kannst du `PaperMessages.load(plugin, locales, defaultLocale)` verwenden. Registriere das Ergebnis in `configureServices`, bevor die automatische Erkennung läuft.

## Updates

Mit `PaperUpdates.stageLocal(plugin, path)` kannst du ein bereits lokal vorhandenes, vertrauenswürdiges Plugin-JAR für den nächsten regulären Neustart bereitstellen. Die Methode prüft Identität, Version und Kompatibilität und legt es im konfigurierten Paper-Update-Verzeichnis ab. Der Aufruf führt synchrone Dateioperationen aus. Für externe Releases und Sicherungen siehe [Updater](Updater.md).

## Scheduling und Folia

Verwende `PaperScheduler` für globale, regionale und entitätsbezogene Aufgaben. Wähle den Scheduler nach dem Besitzer der Daten. Auf Folia dürfen Spieler und Blöcke nur auf dem zuständigen Thread verändert werden.

| Methode | Läuft auf | Einsatz |
| --- | --- | --- |
| `global`, `globalLater`, `globalTimer` | Globaler Region | Weltunabhängiger Zustand |
| `at`, `atLater`, `atTimer` | Region des Standorts | Blöcke und Chunks |
| `entity`, `entityLater`, `entityTimer` | Region der Entität, folgt ihrer Bewegung | Spieler und Entitäten |
| `async`, `asyncLater`, `asyncTimer`, `supplyAsync` | Worker-Thread | Dateien, Datenbanken, HTTP |

## Inventarmenüs

Injiziere `PaperMenus`. Mit `menus.menu("shop", "shop.title")` wird der Titel pro Spieler übersetzt. Die [Menü-Anleitung](Inventory-and-Menus.md) erklärt Slots, Animationen, Navigation und Java-Builder.

## Ereignisse

Implementiere für Listener das native Bukkit-Interface `Listener` und verwende `@EventHandler`. Automatisch entdeckte Dienste, die Listener implementieren, werden beim Start registriert.

```kotlin
val subscription = Events.listen(plugin, PlayerJoinEvent::class.java) { event ->
    plugin.logger.info("${event.player.name} joined")
}
subscription.close() // unregisters
```

```java
EventSubscription subscription = Events.listen(plugin, PlayerJoinEvent.class,
    event -> plugin.getLogger().info(event.getPlayer().getName() + " joined"));
```

## Gegenstände

`ItemBuilder` unterstützt Namen, Lore und Metadaten. Für spielerspezifische Texte rendere die Schlüssel mit dem Spieler und übergib die erhaltenen Komponenten an den Builder oder die native Paper-API.

```kotlin
val icon = ItemBuilder.of(Material.DIAMOND)
    .name(messages, player, "shop.diamond.name")
    .lore(messages, player, "shop.diamond.lore", placeholder("price", 250))
    .glint(true)
    .hide(DataComponentTypes.ENCHANTMENTS)
    .data(priceKey, 250)
    .build()

val head = ItemBuilder.of(Material.PLAYER_HEAD).profile(target.playerProfile).build()
val filler = ItemBuilder.of(Material.GRAY_STAINED_GLASS_PANE).hideTooltip().build()
```

```java
ItemStack icon = ItemBuilder.of(Material.DIAMOND)
    .name(messages, player, "shop.diamond.name")
    .lore(messages, player, "shop.diamond.lore", Placeholder.of("price", 250))
    .glint(true)
    .build();
```

## Plugin-Messaging

Registriere den Kanal mit der Paper-Integration. Verwende denselben Kanalnamen im Proxy und prüfe eingehende Daten. Das Format und die Berechtigungen legst du in deiner Anwendung fest.

```kotlin
val channel = PluginChannel(plugin, "myplugin:sync") { player, data ->
    plugin.logger.info("Received ${data.size} bytes from ${player.name}")
}
channel.send(player, bytes) // through this player's connection
channel.send(bytes)         // through any online player; false if nobody is online
channel.close()
```

## Persistente Daten

Verwende die Hilfen für Papers Persistent Data Container, um typisierte Werte an unterstützten Objekten abzulegen. Verwende bei Änderungen die native Bearbeitungsmethode des jeweiligen Objekts.

```kotlin
val coins = PersistentKey(plugin, "coins", PersistentDataType.LONG)
coins.set(player, 10)
val balance = coins.getOrDefault(player, 0)
coins.set(itemStack, 5) // edits the item's container without copying its meta
```

## Sichere Teleports

Nutze die asynchrone Teleport-Integration für Ziele in ungeladenen Chunks. Verarbeite das Ergebnis auf dem zuständigen Spieler-Thread.

## Paketierung

Das Gradle-Plugin richtet Shadow für Paper automatisch ein. `assemble` baut das JAR, `qavlenVerifyJar` prüft Metadaten und Ressourcen. Mit `jarFileName` setzt du den vollständigen Dateinamen.
