# Qavlen

Qavlen provides Kotlin and Java libraries for configuration, commands, menus, games, storage and updates. Use the platform integration for Paper/Folia, Velocity, Minestom or JDA, or select individual libraries for a standalone JVM application.

[![Build](https://github.com/QuadrixYT18/Qavlen/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/QuadrixYT18/Qavlen/actions/workflows/ci.yml) [![License](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)

## Start with the Gradle plugin

Use JDK 25 and the Gradle wrapper. Apply `io.github.quadrixyt18.qavlen` in your settings for repository setup and in your project to select features. For example, a Paper project can select `platform("paper")` and `modules { config(); menu() }`. The plugin imports the BOM and adds the libraries for that selection.

| Goal | Guide |
| --- | --- |
| Build a Paper or Folia plugin | [Paper quickstart](docs/wiki/Paper-Quickstart.md) |
| Run a standalone configuration example | [Getting started](docs/wiki/Getting-Started.md) |
| Configure platforms, modules, processors or Shadow | [Gradle plugin reference](docs/wiki/Gradle-Plugin.md) |
| Use Gradle without the plugin or use Maven | [Manual JitPack installation](docs/wiki/Installation.md#manual-installation) |
| Upgrade an existing 0.5.9 project | [Migration guide](docs/wiki/Migration-Guides.md) |

The current release is [0.6.1](https://github.com/QuadrixYT18/Qavlen/releases/tag/v0.6.1). See the [independent consumers](examples/consumer/README.md) for local publication and verification examples.

## Libraries

- [Configuration and typed serialization](docs/wiki/Configuration.md), [translations](docs/wiki/Language-and-Localization.md), and [commands](docs/wiki/Commands.md)
- [Inventory menus](docs/wiki/Inventory-and-Menus.md) and [games](docs/wiki/Game-Framework.md)
- [JDBC, SQLite and MongoDB](docs/wiki/Storage.md), [local cache](docs/wiki/Cache.md), and [Redis](docs/wiki/Redis.md)
- [HTTP](docs/wiki/Networking.md), [scheduling](docs/wiki/Scheduler.md), and [update checks and staging](docs/wiki/Update-Checker.md)

## Repository layout

Library sources live in `modules/`. The [module manifest](gradle/library-modules.txt) maps each unchanged Gradle project path and artifact ID to its directory. See [Contributing](CONTRIBUTING.md) for development checks.

Sources for the [GitHub Wiki](https://github.com/QuadrixYT18/Qavlen/wiki) live in this repository. For development, see the [contribution guide](CONTRIBUTING.md). Qavlen is licensed under the [Apache License 2.0](LICENSE).
