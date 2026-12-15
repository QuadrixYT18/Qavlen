# Java Usage

Every API is designed to be called from Java without Kotlin function types, `Pair` or `Unit`.

- Factories are static: `YamlConfig.load(path)`, `Translations.builder()`, `CommandDefinition.builder("coins")`, `Database.mariadb(...)`.
- Optional parameters have overloads (`@JvmOverloads`).
- Kotlin properties are getters: `source.getName()`, `context.getSource()`.
- Asynchronous methods return `CompletableFuture`.
- Callbacks are functional interfaces such as `CommandExecutor`, `RowMapper`, and `ConfigValidator`. Menu callbacks use `MenuAction` and `MenuItemProvider`; see [Inventory and Menus](Inventory-and-Menus).

Annotated commands use the javac processor:

```kotlin
dependencies {
    implementation(platform("com.github.QuadrixYT18.Qavlen:qavlen-bom:v0.5.9"))
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-commands")
    annotationProcessor("com.github.QuadrixYT18.Qavlen:qavlen-commands-processor")
}
```

```java
@Command(name = "greet", aliases = {"hello"})
public final class GreetCommand {
    @Subcommand(path = "user")
    public void user(CommandContext context, String name, @Optional Style style) {
        context.replyTranslated("greet.friendly", Placeholder.of("name", name));
    }
}
```

Command classes and methods must be `public`; nested command classes must be `static`. Optional arguments use wrapper types such as `Integer`. The processor registers itself as an isolating processor, so Gradle keeps incremental compilation.

Java use is tested continuously: the `tests/java-api` project calls the configuration, language, command, storage, cache, scheduler, serialization and network APIs from plain Java, and the Java examples build Paper, Velocity and JDA integrations. Binary compatibility of all modules is checked against the recorded API dumps on every build.

For the optional game framework, use `GameDefinitionBuilder` and `ArenaDefinitionBuilder` instead of Kotlin DSL builders. `GameInstanceJava`, `GameRegistryJava`, `GameResultJava`, `GameEventJava` and the platform `*Java` facades accept game, team and player IDs as ordinary strings and expose callbacks as Java SAM types. The dedicated [game framework guide](Game-Framework) includes complete Paper and Minestom examples.
