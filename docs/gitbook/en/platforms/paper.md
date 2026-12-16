---
icon: paper-plane
---

# Paper and Folia

`qavlen-paper` is the adapter for **Paper 26.3** and is safe to use on **Folia** when you follow Folia's threading rules. Declare `paper-api` as `compileOnly` (the Gradle plugin does it for you).

## Installation

{% tabs %}
{% tab title="build.gradle.kts" %}
```kotlin
qavlen {
    platform("paper", "26.3") // or platform("folia", "26.3")
    modules { config(); commands() }
    paper { mainClass.set("de.example.ExamplePlugin") }
}
```
{% endtab %}

{% tab title="build.gradle" %}
```groovy
qavlen {
    platform 'paper', '26.3'
    modules { config(); commands() }
    paper { mainClass.set('de.example.ExamplePlugin') }
}
```
{% endtab %}

{% tab title="pom.xml" %}
```xml
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-paper</artifactId>
</dependency>
<dependency>
  <groupId>io.papermc.paper</groupId>
  <artifactId>paper-api</artifactId>
  <version>26.3.build.256-stable</version>
  <scope>provided</scope>
</dependency>
```
{% endtab %}
{% endtabs %}

The plugin also generates `plugin.yml` and builds a Shadow jar. Test locally with `./gradlew runServer` (Paper) or `./gradlew runFolia`.

## Commands

`PaperCommands` registers commands through Paper's lifecycle API as **native Brigadier trees**. Players get syntax highlighting, inline validation and suggestions.

{% tabs %}
{% tab title="Kotlin" %}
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
{% endtab %}

{% tab title="Java" %}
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
{% endtab %}
{% endtabs %}

* `@Sender player: Player` receives the executing player (also with `/execute as`). `@Sender sender: CommandSender` receives any sender.
* Messages render as MiniMessage in the player's client language.
* Easiest start: extend `QavlenPaperPlugin`. Your `@Command` classes, `@Service` classes and listeners are then discovered automatically.

## Configuration files

Default files in `src/main/resources` are created and updated with the plugin's class loader. You do not need `saveDefaultConfig()`.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val messages = YamlConfig.load(dataPath.resolve("messages.yml"), javaClass.classLoader)
player.sendMessage(messages.getComponent("welcome", "player" to player.name))
```
{% endtab %}

{% tab title="Java" %}
```java
YamlConfig messages = YamlConfig.load(getDataPath().resolve("messages.yml"), getClass().getClassLoader());
player.sendMessage(messages.getComponent("welcome", Map.of("player", player.getName())));
```
{% endtab %}
{% endtabs %}

## Messages and language files

Put language files into `src/main/resources/lang/`. At startup `QavlenPaperPlugin` copies the bundled files to the plugin folder and registers `AdventureMessages`. The viewer's language is chosen when the message or menu is shown.

```yaml
# src/main/resources/lang/en.yml
shop:
  command: "Opens the shop"
  title: "<gradient:#55ddff:#aa66ff><bold>Star Shop</bold></gradient>"
  balance: "<gray>Your balance: <gold>{coins}</gold> coins</gray>"
```

{% tabs %}
{% tab title="Kotlin" %}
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
{% endtab %}

{% tab title="Java" %}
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
{% endtab %}
{% endtabs %}

`messages.render(player, key)` returns an Adventure component for titles, dialogs, books, item names and lore.

See also: [Menu](../modules/menu.md), [Commands](../modules/commands.md), [Services and discovery](../modules/services.md).
