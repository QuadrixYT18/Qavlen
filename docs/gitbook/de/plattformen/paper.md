---
icon: paper-plane
---

# Paper und Folia

`qavlen-paper` ist der Adapter für **Paper 26.3** und lässt sich auf **Folia** verwenden, wenn du dessen Threading-Regeln beachtest. Deklariere `paper-api` als `compileOnly` (das Gradle-Plugin erledigt das für dich).

## Installation

{% tabs %}
{% tab title="build.gradle.kts" %}
```kotlin
qavlen {
    platform("paper", "26.3") // oder platform("folia", "26.3")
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

Das Plugin erzeugt außerdem die `plugin.yml` und baut ein Shadow-Jar. Lokal testest du mit `./gradlew runServer` (Paper) oder `./gradlew runFolia`.

## Befehle

`PaperCommands` registriert Befehle über Papers Lifecycle-API als **native Brigadier-Bäume**. Spieler bekommen Syntax-Hervorhebung, Inline-Validierung und Vorschläge.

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

* `@Sender player: Player` erhält den ausführenden Spieler (auch bei `/execute as`). `@Sender sender: CommandSender` erhält jeden Sender.
* Nachrichten werden als MiniMessage in der Client-Sprache des Spielers gerendert.
* Einfachster Start: Erweitere `QavlenPaperPlugin`. Deine `@Command`-Klassen, `@Service`-Klassen und Listener werden dann automatisch gefunden.

## Konfigurationsdateien

Standarddateien in `src/main/resources` werden mit dem Class Loader des Plugins erzeugt und aktualisiert. Du brauchst kein `saveDefaultConfig()`.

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

## Nachrichten und Sprachdateien

Lege Sprachdateien in `src/main/resources/lang/` ab. Beim Start kopiert `QavlenPaperPlugin` die mitgelieferten Dateien in den Plugin-Ordner und registriert `AdventureMessages`. Die Sprache des Betrachters wird gewählt, wenn die Nachricht oder das Menü angezeigt wird.

```yaml
# src/main/resources/lang/de.yml
shop:
  command: "Öffnet den Shop"
  title: "<gradient:#55ddff:#aa66ff><bold>Sternen-Shop</bold></gradient>"
  balance: "<gray>Dein Guthaben: <gold>{coins}</gold> Münzen</gray>"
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

`messages.render(player, key)` liefert eine Adventure-Komponente für Titel, Dialoge, Bücher, Item-Namen und Lore.

Siehe auch: [Menu](../module/menu.md), [Commands](../module/commands.md), [Dienste und Erkennung](../module/services.md).
