---
description: >-
  Modular Java and Kotlin library for Paper, Folia, Velocity, Minestom and
  Discord.
icon: house
---

# Qavlen

**Build Minecraft plugins, servers and Discord bots from small, optional building blocks.** Qavlen gives Java and Kotlin projects configuration, commands, menus, games, databases, caching, HTTP clients and update checks. You pick only what you need.

{% hint style="info" %}
Current release **0.6.5** · Java **25** · Gradle **9.9.1** · Apache License 2.0
{% endhint %}

## Start here

<table data-view="cards"><thead><tr><th></th><th></th><th data-hidden data-card-target data-type="content-ref"></th></tr></thead><tbody><tr><td><strong>Setting up</strong></td><td>Add Qavlen with the Gradle plugin, or without it. Gradle and Maven.</td><td><a href="introduction/setting-up.md">setting-up.md</a></td></tr><tr><td><strong>Quickstart</strong></td><td>Build and run your first Paper plugin in four steps.</td><td><a href="introduction/quickstart.md">quickstart.md</a></td></tr><tr><td><strong>Module overview</strong></td><td>Which modules exist, what they do and which ones you need.</td><td><a href="introduction/modules.md">modules.md</a></td></tr><tr><td><strong>Java and Kotlin</strong></td><td>The same API in both languages, side by side.</td><td><a href="introduction/java-and-kotlin.md">java-and-kotlin.md</a></td></tr></tbody></table>

## A first look

Define a command once. It runs on Paper, Velocity and Discord.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
class MyPlugin : QavlenPaperPlugin()

@Command("hello")
class HelloCommand {

    @Execute
    fun hello(source: CommandSource) {
        source.sendMessage("Hello!")
    }
}
```
{% endtab %}

{% tab title="Java" %}
```java
public final class MyPlugin extends QavlenPaperPlugin {
}

@Command(name = "hello")
public final class HelloCommand {

    @Execute
    public void hello(CommandSource source) {
        source.sendMessage("Hello!");
    }
}
```
{% endtab %}
{% endtabs %}

## What you get

| I want to…                                     | Module     | Page                              |
| ---------------------------------------------- | ---------- | --------------------------------- |
| Read and save config files safely              | `config`   | [Config](modules/config.md)       |
| Write commands once for every platform         | `commands` | [Commands](modules/commands.md)   |
| Open inventory menus per player                | `menu`     | [Menu](modules/menu.md)           |
| Run matches, arenas and rounds                 | `game`     | [Game framework](modules/game.md) |
| Talk to MariaDB, PostgreSQL, SQLite or MongoDB | `storage`  | [Storage](modules/storage.md)     |
| Cache values locally or in Redis               | `cache`    | [Cache](modules/cache.md)         |
| Call REST APIs                                 | `network`  | [Network](modules/network.md)     |
| Check for and install plugin updates           | `updater`  | [Updater](modules/updater.md)     |

## Your platform

| Platform              | Page                                     |
| --------------------- | ---------------------------------------- |
| Paper and Folia       | [Paper and Folia](platforms/paper.md)    |
| Velocity proxy        | [Velocity](platforms/velocity.md)        |
| Minestom server       | [Minestom](platforms/minestom.md)        |
| Discord bot           | [JDA (Discord)](platforms/jda.md)        |
| Plain JVM application | [Setting up](introduction/setting-up.md) |

## Why Qavlen

* **One definition, many platforms:** commands and menus are written once and adapted to Paper, Velocity, Minestom and Discord.
* **No reflection at runtime:** annotations are checked while you compile, and the generated code calls your methods directly.
* **Safe by default:** config files are written atomically, broken files are never overwritten, and blocking database calls can be forbidden on the main thread.
* **Opt-in everything:** every module is optional, and nothing is downloaded or installed unless you enable it.
* **Java and Kotlin:** both are first-class, and every example shows both.

## Source code

The code lives at [github.com/QuadrixYT18/Qavlen](https://github.com/QuadrixYT18/Qavlen).
