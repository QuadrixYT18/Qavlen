# Paper

**English** · [Deutsch](Paper.md)

`qavlen-paper` targets Paper 26.3 and is safe to use on Folia when you follow the threading notes below. Declare `paper-api` as `compileOnly`.

Follow the [Paper quickstart](Paper-Quickstart-EN.md) to add Qavlen to a new project, generate metadata and build the JAR. The examples below assume the Paper adapter is already available.

Use `./gradlew runServer` to build the plugin and start a local Paper server. Select `platform("folia", "26.3")` and use `runFolia` for Folia. The [Gradle plugin guide](Gradle-Plugin-EN.md#run-a-local-server) covers configuration and disabling the tasks.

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

Default files in `src/main/resources` are created and updated with the plugin's class loader; no `saveDefaultConfig()` is needed (see [Configuration](Configuration-EN.md#bundled-default-files)):

```kotlin
val messages = YamlConfig.load(dataPath.resolve("messages.yml"), javaClass.classLoader)
player.sendMessage(messages.getComponent("welcome", "player" to player.name))
```

## Messages

Place language files in `src/main/resources/lang/`. At startup, `QavlenPaperPlugin` discovers the bundled files, copies them to the plugin data directory and registers `AdventureMessages` as a service. Existing translations are preserved when new keys are added. German is the default when present, followed by English or the first available language.

Inject the service into a discovered command. The viewer's language is selected when the message or menu is shown. A menu definition can be reused for several players.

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

### Components on Paper

`messages.render(player, key)` returns an Adventure component. `renderLines` splits a multiline value into components. Use them for titles, dialogs, books, item names and lore. Render tab lists and scoreboards separately for each viewer.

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

A real sign and a stored book each contain one shared text. Create an individual book item for each player. A sign that differs by viewer needs a player-specific display, such as a virtual sign. A normal sign shows its last stored text to everyone. On Folia, change server objects on the owning entity or region scheduler.

## PlaceholderAPI

When PlaceholderAPI is installed and enabled, Qavlen expands expressions such as `%player_name%` for the viewer. The Gradle plugin adds PlaceholderAPI as an optional Paper dependency. It is not bundled. Without the plugin, expressions remain unchanged. Install the relevant expansions on the server and check their Folia thread compatibility.

Pass your own values such as `{coins}` in a map. Both kinds of values are inserted as text. Empty translations display `Value <key> is missing`. The Gradle task `qavlenScanTranslations` adds static Kotlin keys with empty values. Add keys built at runtime and Java keys manually.

For custom paths or languages, call `PaperMessages.load(plugin, locales, defaultLocale)` and register the result in `configureServices` before automatic discovery.

```yaml
profile:
  greeting: "<green>Hallo %player_name%!</green>"
```

## Updates

Paper updater staging, version checks and restart behavior are documented in the [Updater guide](Updater-EN.md#paper-and-folia). The guide also covers manual launcher installation for other platforms.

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

Paper and Folia use the same session-based API as Minestom. Create one `PaperMenus` instance for the plugin and close it during shutdown. The adapter schedules inventory changes on the viewer's entity scheduler, including on Folia. See [Inventory and Menus](Inventory-and-Menus-EN.md) for Kotlin, Java, pagination, async sources,.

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

This is the backend counterpart of the [Velocity](Velocity-EN.md) `PluginChannel`. Plugin messages travel through a player's connection, so a player must be online. The backend cannot distinguish messages written by the proxy from messages written by the client. Only trust them when the proxy drops client messages on the channel, as Qavlen's Velocity `PluginChannel` does, and when the server is reachable only through the proxy. On Folia the handler runs on the connection's thread; use `PaperScheduler` before touching the world.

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
