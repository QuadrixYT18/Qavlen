# Command Annotations

Annotated command classes are processed at build time. The processor validates them and generates one small Java class per command, `<Class>_QavlenCommand`, which builds the `CommandDefinition` and calls your methods directly. There is no classpath scanning and no reflective method invocation at runtime; `dispatcher.register(instance)` loads the generated class by name.

```kotlin
@Command("ping")
class PingCommand {
    @Execute
    fun ping(context: CommandContext) {
        context.reply("Pong!")
    }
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
| `@Command(name, aliases, description)` | class | root command |
| `@Execute` | method | runs when the root command is used without subcommand |
| `@Subcommand(path, aliases, description)` | method | subcommand; `"admin reset"` creates nested nodes |
| `@Permission(value)` | class, method | required permission; on the class it applies to every subcommand |
| `@Require(Condition::class)` | class, method | [conditions](Commands.md#conditions); classes need a public no-argument constructor, Kotlin objects are used directly |
| `@Cooldown(seconds)` | method | per-source cooldown |
| `@Arg(name, description)` | parameter | argument name and description |
| `@Optional` | parameter | optional argument (nullable in Kotlin, wrapper type in Java) |
| `@Greedy` | parameter | last `String` argument takes the rest of the input |
| `@Range(min, max)` | parameter | bounds for `Int`, `Long` or `Double` |
| `@Length(min, max)` | parameter | length bounds for `String` |
| `@Sender` | parameter | the command source converted to the parameter type |

Parameters of type `CommandContext` and `CommandSource` are injected. All other parameters are arguments; their type is resolved through the dispatcher's `ArgumentTypeRegistry` when the command is registered. Argument names default to the parameter name in kebab case (`playerName` becomes `player-name`). Descriptions are translation keys or literal text.

## Compile-time checks

The build fails with a message on the offending element when, for example:

- a name or alias is not 1-32 lowercase letters, digits, `-` or `_`;
- a subcommand path is declared twice, or a node has both arguments and subcommands;
- a method is not public, returns a value, is static, is a suspend or extension function, or uses varargs;
- a parameter is generic, an array or a collection;
- a required argument follows an optional one, `@Greedy` is not on the last `String`, `@Range` is not on a number;
- an optional argument is primitive, or a non-optional Kotlin parameter is nullable;
- `@Length` is not on a `String`, or a `@Require` class does not implement `CommandCondition` or cannot be created;
- `@Permission` or `@Require` is on the `@Execute` method of a command that has subcommands (it would restrict them too; put it on the class), or `@Permission` is on both the class and the `@Execute` method.

## Build setup

Use `qavlen { processors { commands() } }`. The plugin adds the command API, the BOM, and the matching processor dependency. Kotlin projects apply KSP, and Java projects apply the Java plugin. See the [Gradle plugin reference](Gradle-Plugin.md#command-processors) for explicit processor selection. Both generate identical descriptors. The KSP processor is isolating per source file and the javac processor is registered as isolating for Gradle's incremental compilation.
