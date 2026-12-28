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

## Was auf Minestom funktioniert

| Funktion                        | Wie                                                                                    |
| ------------------------------- | -------------------------------------------------------------------------------------- |
| Befehle                         | `MinestomCommands` oder `MinestomIntegration.install(...)`                             |
| Menüs                           | `MinestomMenus.menu(...)`, dieselbe Kotlin-Syntax wie auf Paper                        |
| Spiele                          | `MinestomGamePlatform()` bereitet Arenen als **Instanzen** vor                         |
| Config, Storage, Cache, Network | Plattformunabhängige Module funktionieren unverändert                                  |
| Updates                         | Brauchen einen Launcher, der bereitgestellte Updates nach dem Ende der JVM installiert |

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

Minestom hat **kein eigenes Berechtigungssystem**, deshalb fragt Qavlen dich. Übergib ein `MinestomPermissions`, das entscheidet, wer einen Berechtigungsknoten besitzt:

```kotlin
MinestomCommands(manager, connections, dispatcher, permissions = { sender, node ->
    sender !is Player || myPermissionStore.has(sender.uuid, node)
})
```

Standard ist `MinestomPermissions.CONSOLE_ONLY`: Die Konsole darf alle Befehle nutzen, Spieler haben keine Berechtigungen. `MinestomPermissions.ALLOW_ALL` ist für Entwicklungsserver gedacht.

{% hint style="info" %}
Minestom kennt Qavlens Argumentstruktur nicht. Der Client zeigt jeden Befehl deshalb mit einem freien Textargument statt eines typisierten Argumentbaums. Tab-Vervollständigung funktioniert trotzdem, weil der Dispatcher sie beantwortet.
{% endhint %}

Der Argumenttyp `player` wird automatisch hinzugefügt; er löst einen Spieler über den exakten Namen auf und schlägt alle Online-Spieler vor.
