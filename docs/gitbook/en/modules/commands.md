---
icon: terminal
---

# Commands

`qavlen-commands` lets you **define a command once and run it on every platform**. The platform adapters translate the same definition into Brigadier trees ([Paper](../platforms/paper.md), [Velocity](../platforms/velocity.md)) [Minestom](../platforms/minestom.md) commands, or Discord slash commands ([JDA](../platforms/jda.md)).

## Installation

{% tabs %}
{% tab title="build.gradle.kts" %}
```kotlin
qavlen {
    platform("paper")
    modules { commands() }
}
```
{% endtab %}

{% tab title="build.gradle" %}
```groovy
qavlen {
    platform 'paper'
    modules { commands() }
}
```
{% endtab %}

{% tab title="pom.xml" %}
```xml
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-commands</artifactId>
</dependency>
```

For annotations, also add `qavlen-commands-processor` as an **annotation processor** (Java) or KSP processor (Kotlin), never as a normal dependency. See [Setting up](../introduction/setting-up.md).
{% endtab %}
{% endtabs %}

{% hint style="success" %}
With the Gradle plugin and platform Paper, Velocity, Minestom or JDA, command processing is enabled **automatically**: javac for Java, Qavlen's managed KSP for Kotlin.
{% endhint %}

## Your first command

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
@Command("ping")
class PingCommand {
    @Execute
    fun ping(context: CommandContext) = context.reply("Pong!")
}
```
{% endtab %}

{% tab title="Java" %}
```java
@Command(name = "ping")
public final class PingCommand {
    @Execute
    public void ping(CommandContext context) {
        context.reply("Pong!");
    }
}
```
{% endtab %}
{% endtabs %}

On Paper, extend `QavlenPaperPlugin` and your `@Command` classes are found and registered at startup. For an existing `JavaPlugin`, call `PaperCommands.discover(this)` once in `onEnable`.

## Annotations

| Annotation                                | Target          | Meaning                                                               |
| ----------------------------------------- | --------------- | --------------------------------------------------------------------- |
| `@Command(name, aliases, description)`    | class           | Root command                                                          |
| `@Execute`                                | method          | Runs when the command is used without a subcommand                    |
| `@Subcommand(path, aliases, description)` | method          | Adds a subcommand; `admin reset` creates nested nodes                 |
| `@Permission(value)`                      | class or method | Requires a permission. A class permission also applies to subcommands |
| `@Require(Condition::class)`              | class or method | Requires a custom condition                                           |
| `@Cooldown(seconds)`                      | method          | Cooldown per command source                                           |
| `@Arg(name, description)`                 | parameter       | Argument name or description                                          |
| `@Optional`                               | parameter       | Optional argument (Java: wrapper type, not primitive)                 |
| `@Greedy`                                 | parameter       | The last `String` argument takes the rest of the input                |
| `@Range(min, max)`                        | parameter       | Limits a numeric argument                                             |
| `@Length(min, max)`                       | parameter       | Limits a string's length                                              |
| `@Sender`                                 | parameter       | Injects a typed command sender                                        |

`CommandContext` and `CommandSource` parameters are injected; all other parameters become command arguments. Argument names default to the parameter name in kebab case (`playerName` becomes `player-name`).

### Subcommands and arguments

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
@Command("greet", aliases = ["hello"])
class GreetCommand {
    @Subcommand("user")
    fun user(context: CommandContext, name: String, @Optional count: Int?) {
        context.replyTranslated("greet.friendly", placeholder("name", name))
    }
}
```
{% endtab %}

{% tab title="Java" %}
```java
@Command(name = "greet", aliases = {"hello"})
public final class GreetCommand {
    @Subcommand(path = "user")
    public void user(CommandContext context, String name, @Optional Integer count) {
        context.replyTranslated("greet.friendly", Placeholder.of("name", name));
    }
}
```
{% endtab %}
{% endtabs %}

{% hint style="info" %}
The processor checks your annotations **while compiling**: duplicate names, unsupported parameter types, optional arguments before required ones and invalid greedy arguments all fail the build. The generated code calls your methods directly, **without reflection**.
{% endhint %}

Rules to remember: command classes and methods must be `public`; nested command classes must be `static` (Java). Executors cannot be `suspend` functions or extension functions.

## Argument types

| Type                                     | Factory                                                | Native mapping                                 |
| ---------------------------------------- | ------------------------------------------------------ | ---------------------------------------------- |
| `String`                                 | `word()`, `greedyString()`                             | Brigadier string / Discord string              |
| `Int`, `Long`, `Double`                  | `integer(min, max)`, `longNumber(...)`, `decimal(...)` | Brigadier numbers / Discord numbers with range |
| `Boolean`                                | `bool()`                                               | Brigadier / Discord boolean                    |
| enums                                    | `enumeration(Class)`                                   | Suggestions / Discord choices                  |
| `UUID`, `Duration`                       | `uuid()`, `duration()`                                 | String with validation                         |
| `Player`, `World`                        | registered by `PaperCommands`                          | Paper selector and world arguments             |
| `Player`, `RegisteredServer`             | registered by `VelocityCommands`                       | String with suggestions                        |
| `User`, `Member`, `Role`, `GuildChannel` | registered by `JdaCommands`                            | Discord entity options                         |

Custom types implement `ArgumentType<T>` (`parse` and optional `suggest`) and are registered with `dispatcher.argumentTypes.register(...)`.

## Build commands in code

For dynamic commands you can build the same structure without annotations.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val coins = command("coins") { root ->
    root.aliases("money").description("coins.description")
    root.subcommand("give") { give ->
        give.permission("coins.admin")
            .cooldown(Duration.ofSeconds(5))
            .argument("target", ArgumentTypes.word())
            .argument("amount", ArgumentTypes.integer(1, 1000))
            .optionalArgument("reason", ArgumentTypes.greedyString())
            .executes { context ->
                val amount = context.argument<Int>("amount")
                context.replyTranslated("coins.given", placeholder("amount", amount))
            }
    }
}
dispatcher.register(coins)
```
{% endtab %}

{% tab title="Java" %}
```java
CommandDefinition coins = CommandDefinition.builder("coins")
    .subcommand("give", give -> give
        .permission("coins.admin")
        .argument("amount", ArgumentTypes.integer(1, 1000))
        .executes(context -> context.reply("Gave " + context.argument("amount", Integer.class))))
    .build();
```
{% endtab %}
{% endtabs %}

A node has either subcommands **or** arguments. Optional arguments follow required ones, and only the last argument may be greedy.

## Kotlin receiver DSL and `CommandModule`

Implement `CommandModule` and Qavlen discovers the class, injects its constructor dependencies and registers its definitions on Paper, Velocity, Minestom or JDA.

```kotlin
class CoinsCommands(private val coins: CoinsService) : CommandModule {
    override fun register(commands: CommandRegistry) {
        commands.command("coins") {
            aliases("money")
            sub("balance") {
                onExecute { reply("Your balance: ${coins.balance(source.name)}") }
            }
        }
    }
}
```

Mark `CoinsService` with `@Service` to inject it (see [Services and discovery](services.md)).

## Conditions, help and execution

* **Conditions** are extra requirements checked every time. A condition throws `CommandException` with a translated reason and also applies to subcommands.
* **Help:** `dispatcher.help(source)` lists the commands a source may use, translated for its locale. `context.sendHelp()` sends it from inside an executor.
* **Execution:** every run goes through `CommandDispatcher.invoke`, which checks permissions, the cooldown and then runs the executor. `CommandException(key, placeholders)` ends execution with a translated message. Other exceptions go to `dispatcher.errorHandler`.
* **Cooldowns** are per command source and command path. Sources with a bypass permission skip them.
* **Messages:** built-in messages use the `qavlen` namespace (`qavlen:command.no-permission`, ...). English and German are bundled; define the same keys in your translations to override them.
