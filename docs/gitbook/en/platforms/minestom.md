---
icon: server
---

# Minestom

Minestom is a **platform** you can select with `platform("minestom")`. It brings the `qavlen-minestom` artifact with the [Commands](../modules/commands.md) integration, and the [Menu](../modules/menu.md) and [Game framework](../modules/game.md) modules pick their matching Minestom adapter automatically.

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
Minestom is a standalone server, so you declare it yourself with `implementation` (Maven: normal compile scope). Qavlen does not add it.
{% endhint %}

## What works on Minestom

| Feature                         | How                                                              |
| ------------------------------- | ---------------------------------------------------------------- |
| Commands                        | `MinestomCommands` or `MinestomIntegration.install(...)`         |
| Menus                           | `MinestomMenus.menu(...)`, same Kotlin syntax as on Paper        |
| Games                           | `MinestomGamePlatform()` prepares arenas as **instances**        |
| Config, storage, cache, network | Platform-independent modules work unchanged                      |
| Updates                         | Need a launcher that installs staged updates after the JVM exits |

## Commands

`qavlen-minestom` registers Qavlen commands with Minestom's `CommandManager`. Parsing, cooldowns and translated error messages are the same as on Paper and Velocity, because the work is done by Qavlen's own dispatcher.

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

Classes annotated with `@Command` are discovered the same way as on the other platforms. Call `MinestomIntegration.install(...)` once after the server is initialised; closing the returned `MinestomInstallation` unregisters everything again.

### Permissions

Minestom has **no permission system of its own**, so Qavlen asks you. Pass a `MinestomPermissions` to decide who holds a permission node:

```kotlin
MinestomCommands(manager, connections, dispatcher, permissions = { sender, node ->
    sender !is Player || myPermissionStore.has(sender.uuid, node)
})
```

The default is `MinestomPermissions.CONSOLE_ONLY`: the console may use every command and players hold no permissions. `MinestomPermissions.ALLOW_ALL` is meant for development servers.

{% hint style="info" %}
Minestom does not know Qavlen's argument structure. The client therefore shows each command with one free-text argument instead of a typed argument tree. Tab completion still works, because the dispatcher answers it.
{% endhint %}

The `player` argument type is added automatically; it resolves a player by exact name and suggests everyone who is online.
