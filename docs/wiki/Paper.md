# Paper

**English** · [Deutsch am Ende der Seite](#deutsch)

`qavlen-paper` targets Paper 26.3 and is safe to use on Folia when you follow the threading notes below. Declare `paper-api` as `compileOnly`.

Follow the [Paper quickstart](Paper-Quickstart.md) to add Qavlen to a new project, generate metadata and build the JAR. The examples below assume the Paper adapter is already available.

## Commands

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

`PaperCommands` registers commands through Paper's lifecycle API (`LifecycleEvents.COMMANDS`) as native Brigadier trees, so clients get syntax highlighting, inline validation and suggestions. Permissions are Brigadier requirements, which hides commands from players who cannot use them. `Player` arguments use Paper's player selector (`@p` works), `World` arguments the world argument; numbers, booleans and strings map to Brigadier types with their ranges.

`@Sender player: Player` receives the executing player (respecting `/execute as`), `@Sender sender: CommandSender` any sender. Messages render as MiniMessage in the player's client locale.

## Configuration files

Default files in `src/main/resources` are created and updated with the plugin's class loader; no `saveDefaultConfig()` is needed (see [Configuration](Configuration.md#bundled-default-files)):

```kotlin
val messages = YamlConfig.load(dataPath.resolve("messages.yml"), javaClass.classLoader)
player.sendMessage(messages.getComponent("welcome", "player" to player.name))
```

## Messages

Paper localization is optional and lives in the Paper platform guide. Put files
such as `src/main/resources/lang/en.yml` and `lang/de.yml` in your plugin. The
Gradle plugin scans literal keys in Kotlin sources and adds missing keys with
empty values; fill in the text for each locale. An empty value is shown in-game
as `Value <key> is missing`, so unfinished translations are visible while you
develop. Dynamic keys assembled at runtime must be added by hand.

```kotlin
private val messages = PaperMessages.load(
    plugin = this,
    locales = listOf(Locale.ENGLISH, Locale.GERMAN),
    defaultLocale = Locale.ENGLISH,
)

messages.send(player, "welcome", placeholder("player", player.name))
player.sendMessage(PaperMessages.miniMessage("<gradient:#55ddff:#aa66ff>Shop</gradient>"))
```

```java
AdventureMessages messages = PaperMessages.load(
    this,
    List.of(Locale.ENGLISH, Locale.GERMAN));
messages.send(player, "welcome", Placeholder.of("player", player.getName()));
player.sendMessage(PaperMessages.miniMessage("<gradient:#55ddff:#aa66ff>Shop</gradient>"));
```

Translations use MiniMessage. Placeholder values are inserted as plain text,
so player names cannot inject MiniMessage tags. `PaperMessages.load` copies
bundled files into the plugin's `lang` folder and keeps server-owner edits when
new defaults are added. Use the same `AdventureMessages` instance for command
descriptions, chat, titles, action bars, items and menu titles. The `Translations`
builder is also available when you need custom loading or validation; ordinary
plugins do not need to configure it separately.

The `Translations`
builder is also available when you need custom loading or validation; ordinary
plugins do not need to configure it separately.

`messages.render(locale, key, placeholders)` returns a MiniMessage-rendered
Adventure `Component`. Literal keys in these Kotlin calls are added to the
language YAML files by `qavlenScanTranslations`. Java sources and keys assembled
at runtime are not scanned, so add those keys to each YAML file yourself. Pass
the rendered component to any Paper API that accepts one:
menus and confirmation dialogs, chat/anvil prompts, book pages, sign lines,
player-list header/footer and names, scoreboard titles/lines, titles, action
bars, item names and lore. Qavlen does not intercept every Bukkit setter: choose
the player's locale, render the key and pass the result to the native API.

```kotlin
val locale = messages.locale(player)
val args = mapOf("player" to player.name)

// Per-player outputs can use each viewer's locale.
player.sendPlayerListHeaderAndFooter(
    messages.render(locale, "tab.header", args),
    messages.render(locale, "tab.footer", emptyMap()),
)
player.playerListName(messages.render(locale, "tab.name", args))
objective.displayName(messages.render(locale, "scoreboard.title", args))
team.prefix(messages.render(locale, "scoreboard.team", args))

// Paper APIs that store Components also accept rendered translations.
bookMeta.pages(messages.renderLines(locale, "book.rules", args))
sign.getSide(Side.FRONT).line(0, messages.render(locale, "sign.shop", args))
sign.update()
```

A book item or physical sign stores one shared text, so it cannot show a
separate language to each viewer. Create a per-player book item when needed.
For per-viewer signs, use a virtual/player-specific display; changing the real
sign changes what everyone sees. Tablist and scoreboards are per-player, so
render them separately for each viewer.

## Updates

Paper updater staging, version checks and restart behavior are documented in the [Updater guide](Updater.md#paper-and-folia). The guide also covers manual launcher installation for other platforms.

## Scheduling and Folia

`PaperScheduler(plugin)` exposes Paper's region-aware schedulers, which run on the correct thread on Paper and Folia:

| Method | Runs on | Use for |
| --- | --- | --- |
| `global`, `globalLater`, `globalTimer` | global region | world-independent state |
| `at`, `atLater`, `atTimer` | the region owning a location | blocks and chunks |
| `entity`, `entityLater`, `entityTimer` | the region owning an entity, following it | players and entities |
| `async`, `asyncLater`, `asyncTimer`, `supplyAsync` | a worker thread | I/O, databases, HTTP |

On Folia there is no main thread; never touch an entity or block from another region's thread. `PaperScheduler.isFolia` tells which server is running. `ticks(Duration)` converts durations to ticks.

## Inventory menus

Paper and Folia use the same session-based API as Minestom. Create one `PaperMenus` instance for the plugin and close it during shutdown. The adapter schedules inventory changes on the viewer's entity scheduler, including on Folia. See [Inventory and Menus](Inventory-and-Menus.md) for Kotlin, Java, pagination, async sources,.

## Events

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

`plugin.listen<PlayerJoinEvent> { ... }` is the Kotlin shorthand. Priority and `ignoreCancelled` are optional parameters.

## Items

`ItemBuilder` creates item stacks through Paper's data component API. Names and lore are rendered without Minecraft's default italics, and both can come from translations so menus show the viewer's language. A multi-line translation becomes one lore line per line.

```kotlin
val locale = messages.locale(player)
val icon = ItemBuilder.of(Material.DIAMOND)
    .name(messages, locale, "shop.diamond.name")
    .lore(messages, locale, "shop.diamond.lore", placeholder("price", 250))
    .glint(true)
    .hide(DataComponentTypes.ENCHANTMENTS)
    .data(priceKey, 250)
    .build()

val head = ItemBuilder.of(Material.PLAYER_HEAD).profile(target.playerProfile).build()
val filler = ItemBuilder.of(Material.GRAY_STAINED_GLASS_PANE).hideTooltip().build()
```

```java
ItemStack icon = ItemBuilder.of(Material.DIAMOND)
    .name(messages, locale, "shop.diamond.name")
    .lore(messages, locale, "shop.diamond.lore", Placeholder.of("price", 250))
    .glint(true)
    .build();
```

Further methods: `amount`, `unbreakable`, `enchant` (also above the normal maximum level), `model` (item model from a resource pack) and `customModelData`. `ItemBuilder.from(item)` starts from a copy; `build()` returns a new stack each time.

In multi-line translations, close MiniMessage tags on the line that opens them, because lines are split before parsing.

## Plugin messaging

```kotlin
val channel = PluginChannel(plugin, "myplugin:sync") { player, data ->
    plugin.logger.info("Received ${data.size} bytes from ${player.name}")
}
channel.send(player, bytes) // through this player's connection
channel.send(bytes)         // through any online player; false if nobody is online
channel.close()
```

This is the backend counterpart of the [Velocity](Velocity.md) `PluginChannel`. Plugin messages travel through a player's connection, so a player must be online. The backend cannot distinguish messages written by the proxy from messages written by the client. Only trust them when the proxy drops client messages on the channel, as Qavlen's Velocity `PluginChannel` does, and when the server is reachable only through the proxy. On Folia the handler runs on the connection's thread; use `PaperScheduler` before touching the world.

## Persistent data

```kotlin
val coins = PersistentKey(plugin, "coins", PersistentDataType.LONG)
coins.set(player, 10)
val balance = coins.getOrDefault(player, 0)
coins.set(itemStack, 5) // edits the item's container without copying its meta
```

## Safe teleports

`SafeTeleport.teleport(entity, location, radius)` loads the target chunk asynchronously, searches the nearest location with solid ground and two passable blocks without lava, fire, cactus or portals, and teleports with `teleportAsync`. It completes with `false` when nothing safe is found. The search runs on the thread owning the chunk and only inspects chunks owned by that thread.

## Packaging

The Gradle plugin applies and configures Shadow for Paper automatically. The
shaded jar includes Qavlen's runtime libraries and Kotlin standard library when
your project uses Kotlin. Keep server APIs on `compileOnly`.

## Deutsch

Das Paper-Modul bündelt die Integration für Paper und Folia. Die Gradle-DSL ergänzt die Plattform-API, Metadaten und bei Bedarf Shadow; eigene Commands werden über das Command-Modul entdeckt und registriert. Konfigurationsdateien und Spielertexte lassen sich mit der Konfigurations-API beziehungsweise der optionalen Localization-Unterstützung verwalten. MiniMessage ist für Titel und Nachrichten verfügbar. Scheduling berücksichtigt Paper/Folia-Kontexte; Events, Items, Plugin-Messaging, Persistent Data und sichere Teleports sind in den Abschnitten oben beschrieben. Wähle Folia nur, wenn dein Plugin die Region-Scheduler-Regeln tatsächlich einhält. `AdventureMessages.render(locale, key, placeholders)` liefert lokalisierte MiniMessage-Components für Dialoge, Prompts, Bücher, Schilder, Tablist, Scoreboards, Titel, Actionbar, Items und Menüs. Übergib diese Components an die jeweilige Paper-API; Qavlen fängt native Bukkit-Aufrufe nicht automatisch ab. Per-Spieler-Ausgaben wie Tablist und Scoreboard werden mit der Locale des jeweiligen Spielers gerendert. Ein echter Buchgegenstand oder ein physisches Schild speichert dagegen gemeinsamen Text und kann nicht gleichzeitig für jeden Betrachter eine andere Sprache zeigen.
