# Kotlin Usage

Start with the [Gradle plugin setup](Installation.md#install-with-the-gradle-plugin). Use Kotlin DSL builders, reified helpers and `use` for resources you own. Call `close()` for resources managed by your application or server plugin lifecycle.

- Builders accept `java.util.function` types, which Kotlin lambdas convert to automatically: `command("coins") { it.permission("coins.use") }`.
- Reified helpers avoid class literals: `context.argument<Int>("amount")`, `context.sender<Player>()`, `codec.decode<List<Item>>(json)`.
- `placeholder("name", value)` creates a translation placeholder.
- `ConfigOptions { defaults(...); version(2) }` builds configuration options.
- Nullable parameters mark optional command arguments together with `@Optional`.

Annotated commands are processed by KSP:

```kotlin
plugins {
    kotlin("jvm") version "2.4.21"
    id("com.google.devtools.ksp") version "2.3.14"
    id("io.github.quadrixyt18.qavlen")
}

qavlen { processors { commands() } }
```

Suspend functions are not supported as command methods. Start coroutines from the executor if you need them.
