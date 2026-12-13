# Examples

The repository contains runnable examples under `examples/`. Kotlin and Java versions are provided for each supported target where the API supports both languages.

## Minimal examples

The small configuration example in [Getting Started](Getting-Started) is the minimal starting point. The runnable projects below demonstrate complete integrations and include setup beyond the minimum.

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

The Paper and Minestom examples also contain a small Kotlin or Java menu integration. See [Inventory and Menus](Inventory-and-Menus) for the API guide and 0.5.5 migration steps.

The Paper and Minestom game samples combine arena lifecycle, teams and reconnect handling. The JVM Kotlin example combines commands, typed configuration and translations.

Run tasks and required environment variables are documented in each example's `README.md`. Do not put bot tokens in source files or Gradle scripts.

For builds outside the monorepo, see the [independent consumer checks](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/consumer). They use separate Gradle wrappers and do not resolve from Maven Local. The JitPack check is available now; the Plugin Portal check must wait until the plugin is publicly listed.
