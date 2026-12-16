---
icon: discord
---

# JDA (Discord)

`qavlen-jda` turns Qavlen commands into **Discord slash commands** with JDA 6. You write the command once and it also works on Paper and Velocity.

## Installation

{% tabs %}
{% tab title="build.gradle.kts" %}
```kotlin
qavlen {
    platform("jda")
    modules { commands() }
}

dependencies { implementation("net.dv8tion:JDA:6.7.0") }
```
{% endtab %}

{% tab title="build.gradle" %}
```groovy
qavlen {
    platform 'jda'
    modules { commands() }
}

dependencies { implementation 'net.dv8tion:JDA:6.7.0' }
```
{% endtab %}

{% tab title="pom.xml" %}
```xml
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-jda</artifactId>
</dependency>
<dependency>
  <groupId>net.dv8tion</groupId>
  <artifactId>JDA</artifactId>
  <version>6.7.0</version>
</dependency>
```
{% endtab %}
{% endtabs %}

JDA is declared by **you** with `implementation`.

## Register commands

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val commands = JdaCommands(CommandDispatcher(translations))
commands.register(PollCommand())
val jda = JDABuilder.createLight(token).addEventListeners(commands).build().awaitReady()
commands.syncGlobal(jda).join()   // or syncGuild(guild) while developing
```
{% endtab %}

{% tab title="Java" %}
```java
JdaCommands commands = new JdaCommands(new CommandDispatcher(translations));
commands.register(new PollCommand());
JDA jda = JDABuilder.createLight(token).addEventListeners(commands).build().awaitReady();
commands.syncGlobal(jda).join();
```
{% endtab %}
{% endtabs %}

{% hint style="success" %}
Use `syncGuild(guild)` while developing. Guild commands update instantly, global commands can take a while to appear.
{% endhint %}

## Structure

A root command either has options or subcommands. Subcommands may contain one more level, which becomes a Discord subcommand group.

## Options

| Qavlen type | Discord option |
| --- | --- |
| `Int`, `Long` | integer with min/max |
| `Double` | number with min/max |
| `Boolean` | boolean |
| `String` (also greedy) | string |
| enums | string with choices (autocomplete above 25 constants) |
| `User`, `Member`, `Role`, `GuildChannel`, `Message.Attachment` | user, role, channel, attachment |
| other types | string with autocomplete from `ArgumentType.suggest` |

## Localization and permissions

- Descriptions are translation keys or plain text. The default locale is the description; every other locale that Discord supports is sent as a localization.
- Permission strings are names of JDA `Permission` constants, for example `@Permission("MANAGE_MESSAGES")`. A root permission also becomes the command's default member permission.

## Responses and deadlines

Executors run on **virtual threads**, not on JDA's event thread. Discord requires a reply within three seconds. If an executor has not replied after `deferAfter` (two seconds by default), the interaction is deferred automatically.

## Registration and rate limits

`syncGlobal` and `syncGuild` compare the registered commands with your local definitions and only send an update when something changed. Restarting a bot does not use up Discord's daily command-creation limit.

{% hint style="info" %}
Buttons, select menus and modals are not wrapped. Use JDA's own listeners for them.
{% endhint %}
