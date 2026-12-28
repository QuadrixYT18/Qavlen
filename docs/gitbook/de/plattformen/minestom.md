---
icon: server
---

# Minestom

Minestom ist eine **Plattform**, die du mit `platform("minestom")` wählst. Sie bringt das Artefakt `qavlen-minestom` mit der Anbindung für [Commands](../module/commands.md) mit, und die Module [Menu](../module/menu.md) und [Game-Framework](../module/game.md) wählen ihren passenden Minestom-Adapter automatisch.

## Installation

{% tabs %}
{% tab title="build.gradle.kts" %}
```kotlin
plugins {
    kotlin("jvm") version "2.4.21"
    application
}

qavlen {
    platform("minestom")
    modules { game(); menu() }
}

dependencies { implementation("net.minestom:minestom:2026.12.07b-26.3") }
application { mainClass.set("example.MainKt") }
```
{% endtab %}

{% tab title="build.gradle" %}
```groovy
plugins {
    id 'java'
    id 'application'
}

qavlen {
    platform 'minestom'
    modules { game(); menu() }
}

dependencies { implementation 'net.minestom:minestom:2026.12.07b-26.3' }
application { mainClass = 'example.Main' }
```
{% endtab %}

{% tab title="pom.xml" %}
```xml
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-minestom</artifactId>
</dependency>
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-game-minestom</artifactId>
</dependency>
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-menu-minestom</artifactId>
</dependency>
<dependency>
  <groupId>net.minestom</groupId>
  <artifactId>minestom</artifactId>
  <version>2026.12.07b-26.3</version>
</dependency>
```
{% endtab %}
{% endtabs %}

{% hint style="warning" %}
Minestom ist ein eigenständiger Server, du deklarierst ihn also selbst mit `implementation` (Maven: normaler Compile-Scope). Qavlen fügt ihn nicht hinzu.
{% endhint %}

## Schnellstart

Ein kompletter Minestom-Server mit zwei Befehlen und einem Menü. Kopieren, starten und auf `localhost:25565` beitreten.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
fun main() {
    val server = MinecraftServer.init()
    val menus = MinestomMenus()
    val welcome = menu<Player, ItemStack>("welcome", Component.text("Willkommen"), 1) {
        item(4, ItemStack.of(Material.DIAMOND)) { click ->
            click.player.sendMessage(Component.text("Hallo aus dem Menü!"))
            menus.runtime.close(click.player, closeInventory = true)
        }
    }

    val commands = MinestomCommands(
        MinecraftServer.getCommandManager(),
        MinecraftServer.getConnectionManager(),
        CommandDispatcher(),
        MinestomPermissions.ALLOW_ALL, // nur für die Entwicklung, siehe „Berechtigungen“
    )
    commands.register(
        command("menu") { root ->
            root.description("Öffnet das Willkommensmenü")
            root.executes { menus.open(it.sender(Player::class.java), welcome) }
        },
    )
    commands.register(
        command("tell") { root ->
            root.argument("target", MinestomPlayerArgument(MinecraftServer.getConnectionManager()))
            root.argument("message", ArgumentTypes.greedyString())
            root.executes {
                it.argument<Player>("target").sendMessage(Component.text("${it.source.name}: ${it.argument<String>("message")}"))
                it.reply("Gesendet.")
            }
        },
    )

    server.start("0.0.0.0", 25565)
}
```
{% endtab %}

{% tab title="Java" %}
```java
public static void main(String[] args) {
    MinecraftServer server = MinecraftServer.init();
    MinestomMenus menus = new MinestomMenus();
    MenuSpec<Player, ItemStack> welcome = MenusApi.<Player, ItemStack>builder("welcome", Component.text("Willkommen"), 1)
        .item(4, ItemStack.of(Material.DIAMOND), (MenuClickContext<Player, ItemStack> click) -> {
            click.getPlayer().sendMessage(Component.text("Hallo aus dem Menü!"));
            menus.getRuntime().close(click.getPlayer(), true);
        })
        .build();

    MinestomCommands commands = new MinestomCommands(
        MinecraftServer.getCommandManager(),
        MinecraftServer.getConnectionManager(),
        new CommandDispatcher(),
        MinestomPermissions.ALLOW_ALL); // nur für die Entwicklung, siehe „Berechtigungen“
    commands.register(CommandDefinition.builder("menu")
        .description("Öffnet das Willkommensmenü")
        .executes(context -> menus.open(context.sender(Player.class), welcome))
        .build());
    commands.register(CommandDefinition.builder("tell")
        .argument("target", new MinestomPlayerArgument(MinecraftServer.getConnectionManager()), "")
        .argument("message", ArgumentTypes.INSTANCE.greedyString(), "")
        .executes(context -> {
            Player target = context.argument("target", Player.class);
            target.sendMessage(Component.text(context.getSource().getName() + ": " + context.argument("message", String.class)));
            context.reply("Gesendet.");
        })
        .build());

    server.start("0.0.0.0", 25565);
}
```
{% endtab %}
{% endtabs %}

Im Spiel öffnet `/menu` das Menü, und `/tell <Spieler> <Text>` schreibt jemandem. Die vollständigen, lauffähigen Projekte samt Spielrunde mit Teams und Scoreboard liegen im Repository unter [`examples/minestom-kotlin`](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/minestom-kotlin) und [`examples/minestom-java`](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/minestom-java). Starten mit `./gradlew :examples:minestom-kotlin:run`.

## Was auf Minestom funktioniert

| Funktion                        | Wie                                                                                    |
| ------------------------------- | -------------------------------------------------------------------------------------- |
| Befehle                         | `MinestomCommands` oder `MinestomIntegration.install(...)`                             |
| Menüs                           | `MinestomMenus.menu(...)`, dieselbe Kotlin-Syntax wie auf Paper                        |
| Spiele                          | `MinestomGamePlatform()` bereitet Arenen als **Instanzen** vor                         |
| Config, Storage, Cache, Network | Plattformunabhängige Module funktionieren unverändert                                  |
| Updates                         | `StandaloneUpdates` mit dem mitgelieferten `UpdateLauncher` (siehe [Updater](../module/updater.md)) |

## Befehle

`qavlen-minestom` registriert Qavlen-Befehle im `CommandManager` von Minestom. Parsen, Cooldowns und übersetzte Fehlermeldungen sind wie auf Paper und Velocity, weil Qavlens eigener Dispatcher die Arbeit erledigt.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val dispatcher = CommandDispatcher()
val commands = MinestomCommands(
    MinecraftServer.getCommandManager(),
    MinecraftServer.getConnectionManager(),
    dispatcher,
)

commands.register(
    command("lobby") { root ->
        root.aliases("hub")
        root.argument("times", ArgumentTypes.integer(1, 3))
            .executes { println("lobby ${it.argument<Int>("times")}") }
    },
)
```
{% endtab %}

{% tab title="Java" %}
```java
CommandDispatcher dispatcher = new CommandDispatcher();
MinestomCommands commands = new MinestomCommands(
    MinecraftServer.getCommandManager(),
    MinecraftServer.getConnectionManager(),
    dispatcher);

commands.register(CommandDefinition.builder("lobby")
    .aliases("hub")
    .argument("times", ArgumentTypes.integer(1, 3))
    .executes(context -> System.out.println("lobby " + context.argument("times", Integer.class)))
    .build());
```
{% endtab %}
{% endtabs %}

Mit `@Command` annotierte Klassen werden wie auf den anderen Plattformen gefunden. Rufe `MinestomIntegration.install(...)` einmal auf, nachdem der Server initialisiert ist; `close()` auf der zurückgegebenen `MinestomInstallation` meldet alles wieder ab.

### Berechtigungen

Minestom hat **kein eigenes Berechtigungssystem**, deshalb fragt Qavlen dich. Übergib ein `MinestomPermissions`, das entscheidet, wer einen Berechtigungsknoten besitzt. Am einfachsten geht das mit einer **Berechtigungsdatei**:

```kotlin
val permissions = FilePermissions.open(Path.of("permissions.yml"))
val commands = MinestomCommands(manager, connections, dispatcher, permissions)
```

Die Datei wird mit einem kleinen Beispiel angelegt, falls sie nicht existiert:

```yaml
default-group: default
groups:
  default:
    permissions: [example.version]
  moderator:
    inherits: [default]
    permissions: [example.kick, "-example.kick.admin"]
  admin:
    permissions: ["*"]
players:
  "c0a8e7d0-5b1f-4c5b-9a53-3f0f2b1d8a11": [admin]
```

- Ein Spieler ohne Eintrag gehört zu `default-group`. Spieler stehen mit UUID in der Liste, auf Offline-Mode-Servern mit Namen.
- Eine Gruppe listet Berechtigungsknoten und kann andere Gruppen mit `inherits` erben.
- `*` gibt alles, `example.*` alles unterhalb von `example`, und ein Knoten mit führendem `-` verbietet ihn. Ein Verbot gewinnt immer.
- Die Konsole hat jede Berechtigung.
- Mit `permissions.reload()` oder `permissions.reloadIfModified()` (zum Beispiel aus einem Konsolenbefehl) wendest du Änderungen ohne Neustart an. Ist die geänderte Datei kaputt, bleiben die bisherigen Berechtigungen aktiv und der Aufruf meldet den Fehler.

Für eigene Speicher, etwa eine Datenbank, schreibst du die Prüfung selbst:

```kotlin
MinestomCommands(manager, connections, dispatcher, permissions = { sender, node ->
    sender !is Player || myPermissionStore.has(sender.uuid, node)
})
```

Ohne Angabe gilt `MinestomPermissions.CONSOLE_ONLY`: Die Konsole darf alle Befehle nutzen, Spieler haben keine Berechtigungen. `MinestomPermissions.ALLOW_ALL` ist für Entwicklungsserver gedacht.

### Typisierte Argumente im Client

Qavlen meldet Minestom die komplette Befehlsstruktur: Subcommands, Zahlen (mit ihrem Bereich), Booleans, Wörter und freien Text. Spieler sehen beim Tippen farbige Argumente, Nutzungshinweise und Vorschläge, wie auf Paper und Velocity.

Minestoms Parser entscheidet nur, was der Client anzeigt. Beim Ausführen bekommt Qavlen den Originaltext, Parsen, Berechtigungen, Cooldowns und übersetzte Fehlermeldungen sind also wie auf jeder anderen Plattform. Eingaben, die Minestom nicht zuordnen kann, etwa eine Zahl außerhalb des Bereichs, beantwortet Qavlen mit einer eigenen Meldung. Vorschläge kommen vom Argumenttyp oder von einer [Completion](../module/commands.md#tab-vervollstandigung) wie `@players`.

Der Argumenttyp `player` wird automatisch hinzugefügt; er löst einen Spieler über den exakten Namen auf und schlägt alle Online-Spieler vor.

## Fehlerbehebung

| Problem                                                          | Ursache und Lösung                                                                                                                                 |
| ---------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------- |
| Spieler bekommen „Du hast keine Berechtigung für diesen Befehl.“ | Standard ist `MinestomPermissions.CONSOLE_ONLY`. Nutze `FilePermissions` oder ein eigenes `MinestomPermissions`, oder `ALLOW_ALL` zur Entwicklung. |
| Ein Befehl fehlt in der Befehlsliste des Clients                 | Der Client zeigt nur Befehle, die der Absender nutzen darf. Prüfe die Berechtigung und betritt den Server neu.                                     |
| `NoClassDefFoundError` für MiniMessage                           | `qavlen-minestom` bringt MiniMessage mit. Bei Maven oder eigenem Setup darf die Abhängigkeit nicht ausgeschlossen sein.                            |
| `IllegalStateException` beim Registrieren                        | Minestom erlaubt jeden Namen nur einmal. Rufe zuerst `commands.unregister("name")` auf oder wähle einen anderen Namen.                             |
| Tab-Vervollständigung zeigt nichts                               | Sie beginnt nach dem Befehlsnamen und einem Leerzeichen. Typen wie `player` schlagen nur Online-Spieler vor.                                       |
