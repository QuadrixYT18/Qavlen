# Qavlen

Qavlen provides Kotlin and Java libraries for configuration, commands, menus, games, storage and updates. Use the platform integration for Paper/Folia, Velocity, Minestom or JDA, or select individual libraries for a standalone JVM application.

[![Build](https://github.com/QuadrixYT18/Qavlen/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/QuadrixYT18/Qavlen/actions/workflows/ci.yml) [![License](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)

## Start with the Gradle plugin

Use JDK 25 and the Gradle wrapper. Apply `io.github.quadrixyt18.qavlen` once in settings. It configures repositories and applies the project plugin, so the project can select `platform("paper")` and `modules { config(); menu() }` without a second Qavlen plugin line. Paper API, BOM, metadata and Shadow packaging are configured automatically.

| Goal | Guide |
| --- | --- |
| Build a Paper or Folia plugin | [Paper quickstart](docs/wiki/Paper-Quickstart-EN.md) |
| Run a standalone configuration example | [Getting started](docs/wiki/Getting-Started-EN.md) |
| Configure platforms, modules, processors or Shadow | [Gradle plugin reference](docs/wiki/Gradle-Plugin-EN.md) |
| Use Gradle without the plugin or use Maven | [Manual JitPack installation](docs/wiki/Installation-EN.md#manual-installation) |
| Upgrade an existing 0.5.9 project | [Migration guide](docs/wiki/Migration-Guides-EN.md) |

The current release is [0.6.3](https://github.com/QuadrixYT18/Qavlen/releases/tag/v0.6.3). See the [independent consumers](examples/consumer/README.md) for local publication and verification examples.

## Libraries

- [Configuration, typed settings and serialization](docs/wiki/Configuration-EN.md), [commands and annotations](docs/wiki/Commands-EN.md)
- [Inventory menus](docs/wiki/Inventory-and-Menus-EN.md) and [games](docs/wiki/Game-Framework-EN.md)
- [JDBC, SQLite, MongoDB and optional caching](docs/wiki/Storage-EN.md)
- [HTTP and JSON clients](docs/wiki/Networking-EN.md)

## Repository layout

Library sources live in `modules/`. The [module manifest](gradle/library-modules.txt) maps each unchanged Gradle project path and artifact ID to its directory. See [Contributing](CONTRIBUTING.md) for development checks.

Sources for the [GitHub Wiki](https://github.com/QuadrixYT18/Qavlen/wiki) live in this repository. For development, see the [contribution guide](CONTRIBUTING.md). Qavlen is licensed under the [Apache License 2.0](LICENSE).
