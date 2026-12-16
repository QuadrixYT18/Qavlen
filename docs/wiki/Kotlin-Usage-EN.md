# Kotlin Usage

**English** · [Deutsch](Kotlin-Usage.md)

Start with the [Gradle plugin setup](Installation-EN.md#install-with-the-gradle-plugin). Use Kotlin DSL builders, reified helpers and `use` for resources you own. Call `close()` for resources managed by your application or server plugin lifecycle.

- Builders accept `java.util.function` types, which Kotlin lambdas convert to automatically: `command("coins") { it.permission("coins.use") }`.
- Reified helpers avoid class literals: `context.argument<Int>("amount")`, `context.sender<Player>()`, `codec.decode<List<Item>>(json)`.
- `placeholder("name", value)` creates a translation placeholder.
- `ConfigOptions { defaults(...); version(2) }` builds configuration options.
- Nullable parameters mark optional command arguments together with `@Optional`.

Apply Kotlin in your project and Qavlen once in settings. Qavlen applies its
managed KSP plugin automatically when the selected platform needs annotated
command processing. Do not add a separate KSP plugin declaration:

```kotlin
// settings.gradle.kts
plugins { id("io.github.quadrixyt18.qavlen") version "0.6.5" }
```

```kotlin
// build.gradle.kts
plugins {
    kotlin("jvm") version "2.4.21"
}

qavlen { platform("paper") }
```

## Kotlin commands

Place the class under `src/main/kotlin`. The processor generates its command descriptor during the build. The Paper integration registers it at startup. The `hello` alias uses the same executor as `greet`.

```kotlin
@Command("greet", aliases = ["hello"])
class GreetCommand {
    @Subcommand("user")
    fun user(context: CommandContext, name: String, @Optional count: Int?) {
        context.replyTranslated("greet.friendly", placeholder("name", name))
    }
}
```

Import `Command`, `Subcommand` and `Optional` from `de.quadrixyt.qavlen.commands.annotations`, `CommandContext` from `de.quadrixyt.qavlen.commands` and `placeholder` from `de.quadrixyt.qavlen.language`. Add `greet.friendly` to your language files. The command `/greet user Alex` leaves `count` empty. The reply uses the sender's locale.

## Resources and Java

Use `use` for resources you open and close long-lived services at shutdown. The [Java guide](Java-Usage-EN.md) describes the corresponding builders and callbacks. Menus support both the Kotlin DSL and Java builders.

Suspend functions are not supported as command methods. Start coroutines from the executor if you need them.
