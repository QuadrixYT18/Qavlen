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

## Quick start

A complete Minestom server with two commands and a menu. Copy it, run it and join on `localhost:25565`.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
fun main() {
    val server = MinecraftServer.init()
    val menus = MinestomMenus()
    val welcome = menu<Player, ItemStack>("welcome", Component.text("Welcome"), 1) {
        item(4, ItemStack.of(Material.DIAMOND)) { click ->
            click.player.sendMessage(Component.text("Hello from the menu!"))
            menus.runtime.close(click.player, closeInventory = true)
        }
    }

    val commands = MinestomCommands(
        MinecraftServer.getCommandManager(),
        MinecraftServer.getConnectionManager(),
        CommandDispatcher(),
        MinestomPermissions.ALLOW_ALL, // development only, see "Permissions"
    )
    commands.register(
        command("menu") { root ->
            root.description("Opens the welcome menu")
            root.executes { menus.open(it.sender(Player::class.java), welcome) }
        },
    )
    commands.register(
        command("tell") { root ->
            root.argument("target", MinestomPlayerArgument(MinecraftServer.getConnectionManager()))
            root.argument("message", ArgumentTypes.greedyString())
            root.executes {
                it.argument<Player>("target").sendMessage(Component.text("${it.source.name}: ${it.argument<String>("message")}"))
                it.reply("Sent.")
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
    MenuSpec<Player, ItemStack> welcome = MenusApi.<Player, ItemStack>builder("welcome", Component.text("Welcome"), 1)
        .item(4, ItemStack.of(Material.DIAMOND), (MenuClickContext<Player, ItemStack> click) -> {
            click.getPlayer().sendMessage(Component.text("Hello from the menu!"));
            menus.getRuntime().close(click.getPlayer(), true);
        })
        .build();

    MinestomCommands commands = new MinestomCommands(
        MinecraftServer.getCommandManager(),
        MinecraftServer.getConnectionManager(),
        new CommandDispatcher(),
        MinestomPermissions.ALLOW_ALL); // development only, see "Permissions"
    commands.register(CommandDefinition.builder("menu")
        .description("Opens the welcome menu")
        .executes(context -> menus.open(context.sender(Player.class), welcome))
        .build());
    commands.register(CommandDefinition.builder("tell")
        .argument("target", new MinestomPlayerArgument(MinecraftServer.getConnectionManager()), "")
        .argument("message", ArgumentTypes.INSTANCE.greedyString(), "")
        .executes(context -> {
            Player target = context.argument("target", Player.class);
            target.sendMessage(Component.text(context.getSource().getName() + ": " + context.argument("message", String.class)));
            context.reply("Sent.");
        })
        .build());

    server.start("0.0.0.0", 25565);
}
```
{% endtab %}
{% endtabs %}

In game, type `/menu` to open the menu and `/tell <player> <text>` to message someone. The full runnable projects, including a game round with teams and a scoreboard, are in the repository under [`examples/minestom-kotlin`](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/minestom-kotlin) and [`examples/minestom-java`](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/minestom-java). Start them with `./gradlew :examples:minestom-kotlin:run`.

## What works on Minestom

| Feature                         | How                                                              |
| ------------------------------- | ---------------------------------------------------------------- |
| Commands                        | `MinestomCommands` or `MinestomIntegration.install(...)`         |
| Menus                           | `MinestomMenus.menu(...)`, same Kotlin syntax as on Paper        |
| Games                           | `MinestomGamePlatform()` prepares arenas as **instances**        |
| Config, storage, cache, network | Platform-independent modules work unchanged                      |
| Updates                         | `StandaloneUpdates` with the bundled `UpdateLauncher` (see [Updater](../modules/updater.md)) |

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

### Typed arguments in the client

Qavlen declares the full command structure to Minestom: subcommands, numbers (with their range), booleans, words and free text. Players see coloured arguments, usage hints and suggestions as they type, like on Paper and Velocity.

Minestom's parser only decides what the client shows. When you run a command, Qavlen receives the original text, so parsing, permissions, cooldowns and translated error messages are the same as on every other platform. Input that Minestom cannot match, for example a number out of range, is answered by Qavlen with its own message. Suggestions come from the argument type or from a [completion](../modules/commands.md#tab-completion) such as `@players`.

The `player` argument type is added automatically; it resolves a player by exact name and suggests everyone who is online.

## Troubleshooting

| Problem                                                       | Cause and fix                                                                                                            |
| ------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------ |
| Players get "You do not have permission to use this command." | The default is `MinestomPermissions.CONSOLE_ONLY`. Pass your own `MinestomPermissions`, or `ALLOW_ALL` while developing. |
| A command is missing in the client's command list             | The client only shows commands the sender may use. Check the permission, then rejoin.                                    |
| `NoClassDefFoundError` for MiniMessage                        | `qavlen-minestom` brings MiniMessage along. With Maven or a custom setup, make sure its dependencies are not excluded.   |
| `IllegalStateException` when registering                      | Minestom allows each name once. Use `commands.unregister("name")` first or pick another name.                            |
| Tab completion shows nothing                                  | Completion starts after the command name and one space. Types such as `player` suggest online players only.              |
