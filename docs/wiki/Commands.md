# Commands

**English** · [Deutsch am Ende der Seite](#deutsch)

`qavlen-commands` defines commands once and runs them on every platform. The platform adapters translate the same `CommandDefinition` into Brigadier trees ([Paper](Paper.md), [Velocity](Velocity.md)) or slash commands ([JDA](JDA.md)); the `CommandDispatcher` parses plain text for console applications and tests.

## Annotated commands

The build-time processor validates annotated commands and generates a small
descriptor that calls your methods directly. It does not scan the classpath or
use reflection to invoke methods at runtime. On Paper, Velocity and JDA, the
platform selection enables processing automatically: Kotlin uses managed KSP
and Java uses javac. Standalone projects select `processors { commands() }`.

```kotlin
@Command("ping")
class PingCommand {
    @Execute
    fun ping(context: CommandContext) = context.reply("Pong!")
}
```

```java
@Command(name = "ping")
public final class PingCommand {
    @Execute
    public void ping(CommandContext context) {
        context.reply("Pong!");
    }
}
```

| Annotation | Target | Meaning |
| --- | --- | --- |
| `@Command(name, aliases, description)` | class | Root command. |
| `@Execute` | method | Runs when the command is used without a subcommand. |
| `@Subcommand(path, aliases, description)` | method | Adds a subcommand; `admin reset` creates nested nodes. |
| `@Permission(value)` | class or method | Requires a permission; class permissions also apply to subcommands. |
| `@Require(Condition::class)` | class or method | Requires a custom command condition. |
| `@Cooldown(seconds)` | method | Adds a cooldown per command source. |
| `@Arg(name, description)` | parameter | Sets the argument name or description. |
| `@Optional` | parameter | Marks an optional argument; Java uses a wrapper type, not a primitive. |
| `@Greedy` | parameter | Makes the final `String` argument consume the remaining input. |
| `@Range(min, max)` | parameter | Restricts a numeric argument. |
| `@Length(min, max)` | parameter | Restricts a string argument's length. |
| `@Sender` | parameter | Injects a typed command sender. |

`CommandContext` and `CommandSource` parameters are injected; other parameters
become command arguments. Argument names default to the parameter name in
kebab-case (`playerName` becomes `player-name`). Descriptions may be literal
text or translation keys.

The processor reports invalid declarations during compilation, including
duplicate names, unsupported parameter types, optional arguments before
required ones, invalid greedy arguments, and incompatible annotation
combinations. Generated descriptors invoke methods directly, without runtime
reflection.

More specifically, the build rejects malformed names and aliases, duplicate
subcommand paths, non-public/static/suspend/extension executors, generic or
collection arguments, invalid `@Range`/`@Length` use, and optional Java
primitives. Put class-wide permissions and conditions on the command class if
the command also has subcommands.

Paper and Velocity register commands through their native Brigadier APIs. The
bridge is included in the commands API; applications using those adapters do
not need to add or configure a separate Brigadier module. See the platform
chapters for native command behavior.

Native Brigadier trees preserve suggestions, argument ranges and permission
visibility. All platform execution still passes through `CommandDispatcher`,
so translated errors, cooldowns and permission checks work the same as for
commands dispatched from plain text. A separate Brigadier adapter is only
needed when integrating Qavlen with a custom Brigadier platform.

## Automatic discovery

Selecting Paper, Velocity or JDA enables the processor automatically. See
[Services and automatic discovery](Services-and-Discovery.md) for native listeners,
constructor injection, Kotlin/KSP setup and platform installation.

On Paper, extend `QavlenPaperPlugin` and declare commands with `@Command`.

```kotlin
class ExamplePlugin : QavlenPaperPlugin()

@Command("hello", aliases = ["hi"])
class HelloCommand {
    @Execute
    fun hello(source: CommandSource) {
        source.sendMessage("Hello!")
    }
}
```

```kotlin
qavlen {
    platform("paper", "26.3")
    paper { mainClass.set("de.example.ExamplePlugin") }
}
```

For an existing `JavaPlugin`, call `PaperCommands.discover(this)` once in
`onEnable`. Explicit registration remains available for dynamic commands.

Java uses the same annotations and the javac processor. Select Java processing
with `processors { commandsJavac() }` for standalone builds; selecting
`commands()` on a Java project chooses javac automatically.

```java
@Command(name = "hello", aliases = {"hi"})
public final class HelloCommand {
    @Execute
    public void hello(CommandSource source) {
        source.sendMessage("Hello!");
    }
}
```

For Paper, `CommandSource` can be replaced with `CommandSender`. The processor
generates the command descriptor during compilation; the Paper integration
discovers and registers it at startup.

## Defining commands

Annotations are the most convenient way to declare a fixed command. The same structure can be built dynamically in code:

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

Descriptions use the same language files as messages. The Gradle scan picks up literal keys in `.description("coins.description")` and in `@Command`, `@Subcommand` and `@Arg` annotations. `dispatcher.help(source)` resolves the description for that sender's locale. JDA can publish the available locale variants in its slash-command metadata. Paper's native command tree has one description at registration time, so it uses the configured default locale. An empty translation is shown as `Value coins.description is missing` where the platform supports a visible description.

```java
CommandDefinition coins = CommandDefinition.builder("coins")
    .subcommand("give", give -> give
        .permission("coins.admin")
        .argument("amount", ArgumentTypes.integer(1, 1000))
        .executes(context -> context.reply("Gave " + context.argument("amount", Integer.class))))
    .build();
```

A node has either subcommands or arguments. Optional arguments follow required ones, and only the last argument may be greedy. Invalid structures fail when the definition is built.

## Argument types

| Type | Factory | Native mapping |
| --- | --- | --- |
| `String` | `word()`, `greedyString()` | Brigadier string / Discord string |
| `Int`, `Long`, `Double` | `integer(min, max)`, `longNumber(...)`, `decimal(...)` | Brigadier numbers / Discord integer and number with range |
| `Boolean` | `bool()` | Brigadier bool / Discord boolean |
| enums | `enumeration(Class)` | suggestions / Discord choices |
| `UUID`, `Duration` | `uuid()`, `duration()` | string with validation |
| `Player`, `World` | registered by `PaperCommands` | Paper selector and world arguments |
| `Player`, `RegisteredServer` | registered by `VelocityCommands` | string with suggestions |
| `User`, `Member`, `Role`, `GuildChannel`, `Message.Attachment` | registered by `JdaCommands` | Discord entity options |

Custom types implement `ArgumentType<T>` (`parse` and optional `suggest`) and are registered with `dispatcher.argumentTypes.register(...)`, which also makes them available to annotated parameters.

## Conditions

Conditions are requirements beyond permissions, checked every time a command runs. A condition throws `CommandException` with a translated reason; conditions of a command also apply to its subcommands.

```kotlin
command("arena") { root ->
    root.condition { source ->
        if (!source.hasPermission("arena.join")) throw CommandException("arena.no-permission")
    }
    root.subcommand("join") { node ->
        node.executes { context -> context.reply("Joined the arena") }
    }
}
```

```java
CommandDefinition.builder("arena")
    .condition(source -> {
        if (!source.hasPermission("arena.join")) throw new CommandException("arena.no-permission");
    })
    .subcommand("join", join -> join.executes(context -> context.reply("Joined the arena")))
    .build();
```

## Validation

Besides typed parsing, `ArgumentTypes.word(min, max)` and `greedyString(min, max)` limit the length of text, and `integer`, `longNumber` and `decimal` take ranges. Invalid input is answered with a translated message that names the argument. Paper and Velocity show the limits through Brigadier where possible, Discord through option constraints.

## Help

`dispatcher.help(source)` lists every command the source may use, with usage and description translated for the source's locale. `dispatcher.sendHelp(source)` sends that list, and `context.sendHelp()` inside an executor sends the help of the current command:

```kotlin
root.subcommand("help") { it.executes(CommandContext::sendHelp) }
```

The header and line format are translation keys (`qavlen:command.help.header`, `qavlen:command.help.entry`, `qavlen:command.help.entry-plain`).

## Execution

Every execution goes through `CommandDispatcher.invoke`, which checks the permission of every node on the path, the cooldown and then runs the executor:

- `CommandException(key, placeholders)` ends execution with a translated message. Use it for expected failures.
- Any other exception is passed to `dispatcher.errorHandler` (logged by default) and answered with `qavlen:command.failed`. If the error handler itself fails, that is logged as well and the source still gets the failure message.
- Cooldowns are per `CommandSource.id` and command path. Sources with `cooldownBypassPermission` skip them.

## Messages

Built-in messages use the `qavlen` namespace (`qavlen:command.no-permission`, `qavlen:command.usage`, ...). English and German are bundled. Define the same keys in your translations to override them; keys you do not define fall back to the bundled text. `context.replyTranslated(key, ...)` sends your own translations in the source's locale.

## Sources

`CommandSource` describes who executes a command: `name`, `id`, `locale`, `hasPermission`, `sendMessage`, and the native `handle`. `context.sender(Player::class.java)` converts the source and fails with a translated message when it has another type, for example when the console runs a player-only command.


## Kotlin receiver DSL

For automatic registration, implement `CommandModule`. Qavlen discovers the class,
injects its constructor dependencies and registers its definitions on Paper, Velocity
or JDA. No `register(...)` call in the plugin main class is required.

```kotlin
class CoinsCommands(private val coins: CoinsService) : CommandModule {
    override fun register(commands: CommandRegistry) {
        commands.command("coins") {
            aliases("money")
            sub("balance") {
                onExecute { reply("Dein Kontostand: ${coins.balance(source.name)}") }
            }
        }
    }
}
```

Import `CommandModule`, `CommandRegistry`, `sub` and `onExecute` from
`de.quadrixyt.qavlen.commands`. Mark `CoinsService` with `@Service` to inject it.
The command processor must be enabled for the application, as it is by default
when selecting a supported platform.

For definitions created dynamically after startup, use the same receiver DSL.

```kotlin
val coins = commandDsl("coins") {
    aliases("money")
    sub("balance") {
        onExecute { reply("Your balance") }
    }
}
dispatcher.register(coins)
```

Register dynamic definitions with the platform command adapter. A top-level `val`
is not discovered automatically. Use a `CommandModule` for startup registration.

## Deutsch

Mit `qavlen-commands` definierst du Commands einmal und verwendest sie auf den
unterstützten Plattformen. Paper und Velocity registrieren sie als native
Brigadier-Commands; JDA erstellt Slash-Commands. Feste Commands können mit
Annotationen beschrieben werden, dynamische Commands mit dem Builder. Der
Prozessor prüft Annotationen beim Kompilieren und erzeugt direkten Aufrufcode
ohne Reflection zur Laufzeit.

Bei Paper, Velocity und JDA aktiviert die Plattformauswahl die automatische
Erkennung. Java nutzt javac; bei Kotlin lädt Qavlen KSP automatisch. Bukkit-
Listener verwenden weiterhin `org.bukkit.event.Listener` und
`@EventHandler`. Die Kotlin-Receiver-DSL ist eine zusätzliche Kotlin-Option;
Java verwendet die Builder- und Callback-API. Codebeispiele für beide Sprachen
stehen in den Abschnitten oben.
