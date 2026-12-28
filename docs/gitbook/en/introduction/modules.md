---
icon: cubes
---

# Module overview

Qavlen consists of **17 modules**. Each one is optional, so your plugin or application only contains what it really uses. Menus and games bring their **Paper and Minestom adapters automatically** when you select a platform, so you never pick those by hand.

{% hint style="success" %}
**Rule of thumb:** select a platform, start with `config()` and add other modules when you need them. Importing the BOM alone adds no runtime code.
{% endhint %}

## At a glance

| Area          | Modules                                                                                                                                        | In one sentence                                             |
| ------------- | ---------------------------------------------------------------------------------------------------------------------------------------------- | ----------------------------------------------------------- |
| **Basics**    | [Core](../modules/core.md), [Config](../modules/config.md)                                                                                     | Utilities, scheduling, configuration files and translations |
| **Commands**  | [Commands](../modules/commands.md)                                                                                                             | Define commands once, run them on every platform            |
| **Data**      | [Storage](../modules/storage.md), [Cache](../modules/cache.md)                                                                                 | Databases (SQL, SQLite, MongoDB) and caching (local, Redis) |
| **Network**   | [Network](../modules/network.md), [Updater](../modules/updater.md)                                                                             | HTTP/JSON clients and update checks                         |
| **Interface** | [Menu](../modules/menu.md)                                                                                                                     | Inventory menus                                             |
| **Games**     | [Game framework](../modules/game.md)                                                                                                           | Matches, arenas, teams and rounds                           |
| **Platforms** | [Paper / Folia](../platforms/paper.md), [Velocity](../platforms/velocity.md), [Minestom](../platforms/minestom.md), [JDA](../platforms/jda.md) | Integrations for servers, proxies and Discord               |
| **Extras**    | [Services and discovery](../modules/services.md)                                                                                               | Automatic wiring of services, commands and listeners        |

## Platforms

A project selects **one platform**. The platform decides which adapters Qavlen adds for menus and games.

| Platform   | Selector                 | What you get                                                              |
| ---------- | ------------------------ | ------------------------------------------------------------------------- |
| Paper      | `platform("paper")`      | Paper adapter, Brigadier commands, plugin metadata, menu and game adapter |
| Folia      | `platform("folia")`      | Same adapter as Paper, with Folia-safe defaults                           |
| Velocity   | `platform("velocity")`   | Velocity adapter and Brigadier commands                                   |
| Minestom   | `platform("minestom")`   | Minestom commands, menu and game adapter (you add Minestom yourself)      |
| JDA        | `platform("jda")`        | Discord slash commands (you add JDA yourself)                             |
| Standalone | `platform("standalone")` | Plain JVM application, no platform API                                    |

## All modules in detail

### Basics

| Module                         | Artifact        | Selector   | What it does                                                                                             |
| ------------------------------ | --------------- | ---------- | -------------------------------------------------------------------------------------------------------- |
| [Core](../modules/core.md)     | `qavlen-core`   | `core()`   | Resource management, services, file helpers, durations and tasks. No Minecraft or database dependencies. |
| [Config](../modules/config.md) | `qavlen-config` | `config()` | YAML/JSON/TOML files, typed settings, serialization and translations.                                    |

### Commands

| Module                             | Artifact          | Selector     | What it does                                                                                                                                               |
| ---------------------------------- | ----------------- | ------------ | ---------------------------------------------------------------------------------------------------------------------------------------------------------- |
| [Commands](../modules/commands.md) | `qavlen-commands` | `commands()` | Platform-independent commands and annotations (`@Command`, `@Subcommand`). The build-time processor (`qavlen-commands-processor`) is set up automatically. |

### Data

| Module                           | Artifact                 | Selector           | What it does                                 |
| -------------------------------- | ------------------------ | ------------------ | -------------------------------------------- |
| [Storage](../modules/storage.md) | `qavlen-storage`         | `storage()`        | Pooled JDBC (HikariCP) and migrations.       |
| Storage SQLite                   | `qavlen-storage-sqlite`  | `storageSqlite()`  | Embedded SQLite with WAL mode and snapshots. |
| Storage MongoDB                  | `qavlen-storage-mongodb` | `storageMongodb()` | MongoDB collections and transactions.        |
| [Cache](../modules/cache.md)     | `qavlen-cache`           | `cache()`          | In-process cache.                            |
| Cache Redis                      | `qavlen-cache-redis`     | `redis()`          | Redis cache shared between processes.        |

### Network

| Module                           | Artifact         | Selector    | What it does                                                      |
| -------------------------------- | ---------------- | ----------- | ----------------------------------------------------------------- |
| [Network](../modules/network.md) | `qavlen-network` | `network()` | Small JSON REST client on `java.net.http`.                        |
| [Updater](../modules/updater.md) | `qavlen-updater` | `updater()` | Checks Modrinth, GitHub Releases or Hangar. Downloads are opt-in. |

### Menus and games

| Module                               | Artifact          | Selector | What it does                                                                                                    |
| ------------------------------------ | ----------------- | -------- | --------------------------------------------------------------------------------------------------------------- |
| [Menu](../modules/menu.md)           | `qavlen-menu`     | `menu()` | Menu definitions, sessions, navigation and animations. The Paper or Minestom adapter is added by your platform. |
| [Game framework](../modules/game.md) | `qavlen-game-api` | `game()` | Games, arenas, teams and rounds. The Paper or Minestom adapter is added by your platform.                       |

### Platform modules

| Module                                 | Artifact          | Selector               | What it does             |
| -------------------------------------- | ----------------- | ---------------------- | ------------------------ |
| [Paper / Folia](../platforms/paper.md) | `qavlen-paper`    | `platform("paper")`    | Paper and Folia adapter. |
| [Velocity](../platforms/velocity.md)   | `qavlen-velocity` | `platform("velocity")` | Velocity proxy adapter.  |
| [Minestom](../platforms/minestom.md)   | `qavlen-minestom` | `platform("minestom")` | Minestom commands.       |
| [JDA](../platforms/jda.md)             | `qavlen-jda`      | `platform("jda")`      | Discord slash commands.  |

## Which modules do I need?

| Project type          | Typical selection                                            |
| --------------------- | ------------------------------------------------------------ |
| Paper or Folia plugin | `platform("paper")` + `config()` + `commands()` (+ `menu()`) |
| Velocity proxy plugin | `platform("velocity")` + `commands()`                        |
| Discord bot           | `platform("jda")` + `commands()`                             |
| Minestom server       | `platform("minestom")` + `commands()` / `game()` / `menu()`  |
| Plain JVM application | `platform("standalone")` + `config()`                        |

{% hint style="info" %}
Behind the scenes the BOM covers **21 artifacts**: the 17 modules above plus the four adapters `qavlen-menu-paper`, `qavlen-menu-minestom`, `qavlen-game-paper` and `qavlen-game-minestom`. The adapters only matter if you install manually with Maven, see [Setting up](setting-up.md).
{% endhint %}

Next: [Set up your build](setting-up.md).
