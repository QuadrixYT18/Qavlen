# Kotlin Usage

**English** · [Deutsch am Ende der Seite](#deutsch)

Start with the [Gradle plugin setup](Installation.md#install-with-the-gradle-plugin). Use Kotlin DSL builders, reified helpers and `use` for resources you own. Call `close()` for resources managed by your application or server plugin lifecycle.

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
plugins { id("io.github.quadrixyt18.qavlen") version "0.6.2" }
```

```kotlin
// build.gradle.kts
plugins {
    kotlin("jvm") version "2.4.21"
}

qavlen { platform("paper") }
```

Suspend functions are not supported as command methods. Start coroutines from the executor if you need them.

## Deutsch

Für Kotlin genügt das Kotlin-JVM-Plugin plus Qavlen in den Settings. Qavlen lädt KSP automatisch, sobald die gewählten Commands den Kotlin-Prozessor benötigen; KSP muss weder in `plugins` noch in `settings.gradle.kts` separat deklariert werden. Verwende Data Classes und die Kotlin-DSLs für Konfiguration, Menüs und Commands. Plattform- und optionale Module kommen nur dazu, wenn dein Projekt sie nutzt. Die Beispiele oben zeigen vollständige Gradle-Konfigurationen und Kotlin-Aufrufe.
