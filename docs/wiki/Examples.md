# Examples

**English** · [Deutsch am Ende der Seite](#deutsch)

The repository contains runnable examples under `examples/`. Kotlin and Java versions are provided for each supported target where the API supports both languages.

## Minimal examples

The small configuration example in [Getting Started](Getting-Started.md) is the minimal starting point. The runnable projects below demonstrate complete integrations and include setup beyond the minimum.

## Practical examples

- [Standalone JVM, Kotlin](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/jvm-kotlin) and [Java](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/jvm-java): annotated commands in a console application.
- [Paper, Kotlin](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/paper-kotlin) and [Java](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/paper-java): platform commands and game integration.
- [Velocity, Kotlin](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/velocity-kotlin) and [Java](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/velocity-java): proxy commands and plugin messaging.
- [JDA, Kotlin](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/jda-kotlin) and [Java](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/jda-java): Discord slash commands.

## Storage and updates

- SQLite uses a real in-memory or file-based database. See [Kotlin](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/storage-sqlite-kotlin) and [Java](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/storage-sqlite-java).
- MongoDB uses your connection string and a typed collection. See [Kotlin](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/storage-mongodb-kotlin) and [Java](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/storage-mongodb-java).
- The [Paper/Folia updater demos](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/consumer/updater) show how plugins opt in to GitHub updates before a regular restart.

## Advanced game examples

- [Paper, Kotlin](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/paper-kotlin) and [Java](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/paper-java): arena lifecycle, teams and reconnect handling.
- [Minestom, Kotlin](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/minestom-kotlin) and [Java](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/minestom-java): a standalone server using the game adapter.

The Paper and Minestom examples also contain a small Kotlin or Java menu integration. See [Inventory and Menus](Inventory-and-Menus.md) for the API guide.

The Paper and Minestom game samples combine arena lifecycle, teams and reconnect handling. The JVM Kotlin example combines commands, typed configuration and translations.

Run tasks and required environment variables are documented in each example's `README.md`. Do not put bot tokens in source files or Gradle scripts.

## Independent consumers

For builds outside the monorepo, see the [independent consumer checks](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/consumer). They resolve the published Qavlen dependencies from JitPack and the Gradle Plugin Portal.

## Deutsch

Unter `examples/` findest du lauffähige Kotlin- und Java-Projekte für die
unterstützten Integrationen. [Getting Started](Getting-Started.md) ist das
kleinste Beispiel. Die Paper- und Minestom-Beispiele zeigen außerdem Game- und
Menu-Integrationen; die Storage-Beispiele verwenden SQLite beziehungsweise
MongoDB.

Die [unabhängigen Consumer-Projekte](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/consumer)
prüfen Installationen außerhalb des Monorepos über JitPack und das Gradle
Plugin Portal. Lege keine Bot-Tokens in Quellcode oder Gradle-Skripten ab.
