Qavlen is a set of Kotlin and Java libraries for JVM applications, with integrations for Paper, Minestom, Velocity and JDA. The general modules work without Minecraft or Discord; the platform modules build on them.

| Module | Artifact | Purpose |
| --- | --- | --- |
| [Core](Core) | `qavlen-core` | Resource scopes, atomic file writes, duration parsing |
| [Configuration](Configuration) | `qavlen-config` | YAML and JSON files by path, with defaults, schemas, migrations, safe reloads and MiniMessage components |
| [Language](Language-and-Localization) | `qavlen-language` | Translations with locale fallbacks, namespaces and typed placeholders |
| [Commands](Commands) | `qavlen-commands` | Command trees, typed arguments, permissions, cooldowns, localized errors |
| [Annotations](Annotations) | `qavlen-commands-processor` | KSP and javac processor for `@Command` classes |
| [Adventure](Adventure) | `qavlen-config`, `qavlen-language` | MiniMessage components from configurations and translations, with injection-safe placeholders |
| [Brigadier](Brigadier) | `qavlen-brigadier` | Shared Brigadier tree builder used by Paper and Velocity |
| [Paper](Paper) | `qavlen-paper` | Brigadier commands, menus, items, plugin messaging, Folia-aware scheduling, events, persistent data, safe teleports |
| [Game Framework](Game-Framework) | `qavlen-game-api`, `qavlen-game-paper`, `qavlen-game-minestom` | Shared match and arena logic with Paper/Folia and Minestom adapters |
| [Gradle Plugin](Gradle-Plugin) | `de.quadrixyt.qavlen` | BOM-managed dependencies, processor configuration, platform metadata and development tasks |
| [Velocity](Velocity) | `qavlen-velocity` | Proxy commands and plugin messaging |
| [JDA](JDA) | `qavlen-jda` | Localized slash commands with autocomplete and change-aware registration |
| [Storage](Storage) | `qavlen-storage` | HikariCP pool, prepared statements, transactions, migrations |
| [Cache](Cache) | `qavlen-cache` | Caffeine-backed local cache |
| [Redis](Redis) | `qavlen-cache-redis` | Shared cache in Redis |
| [Serialization](Serialization) | `qavlen-serialization` | Jackson-based JSON codec and [typed configurations](Typed-Configuration) for data classes and records (YAML, JSON, TOML) |
| [Networking](Networking) | `qavlen-network` | JSON REST client with timeouts and retries |
| [Scheduler](Scheduler) | `qavlen-scheduler` | Delayed and repeating tasks for plain JVM applications |
| [Update Checker](Update-Checker) | `qavlen-updater` | Update checks for your plugin on Modrinth, GitHub Releases and Hangar |

Start with [Getting Started](Getting-Started). [Compatibility](Compatibility) lists the supported versions and how they were tested. Complete projects are in the [`examples`](https://github.com/QuadrixYT18/Qavlen/tree/master/examples) directory.
