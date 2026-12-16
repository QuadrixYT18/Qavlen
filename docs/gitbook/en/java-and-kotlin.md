---
icon: mug-hot
---

# Java and Kotlin

Qavlen is written in Kotlin but designed so that **Java feels natural**, too. Both languages use the same modules and the same build setup.

| | Java | Kotlin |
| --- | --- | --- |
| Build plugin | `java` | `kotlin("jvm") version "2.4.21"` |
| Command processing | javac (automatic) | KSP, managed by Qavlen (automatic) |
| Style | Static factories, builders, `CompletableFuture` | DSL builders, reified helpers, `use { }` |
| Optional command argument | `@Optional Integer count` | `@Optional count: Int?` |

## The same command in both languages

{% tabs %}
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
{% endtabs %}

Both accept `/greet user Alex` and `/greet user Alex 3`. Add `greet.friendly: Hello {name}!` to your language file.

## Tips for Java

- Factories are static: `YamlConfig.load(path)`, `CommandDefinition.builder("coins")`, `Database.mariadb(...)`.
- Command classes and methods must be `public`; nested command classes must be `static`.
- Optional arguments use wrapper types such as `Integer`.
- Asynchronous methods return `CompletableFuture`.
- Close owned clients and schedulers with try-with-resources.

## Tips for Kotlin

- Lambdas convert automatically: `command("coins") { it.permission("coins.use") }`.
- Reified helpers: `context.argument<Int>("amount")`, `context.sender<Player>()`.
- Use `use { }` for resources you own.

{% hint style="success" %}
Java use is tested continuously: a dedicated test project calls the configuration, command, storage, cache, scheduler, serialization and network APIs from plain Java.
{% endhint %}

Next: [Setting up](setting-up.md) or the [module overview](modules.md).
