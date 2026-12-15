# Qavlen

Qavlen is a set of Kotlin-first libraries with Java APIs for Paper/Folia, Velocity, Minestom, JDA and standalone JVM projects. Pick the modules you need for configuration, commands, menus, games, storage, updates and more.

[![Build](https://github.com/QuadrixYT18/Qavlen/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/QuadrixYT18/Qavlen/actions/workflows/ci.yml) [![License](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)

## Get started with 0.5.9

| What are you building? | Start here |
| --- | --- |
| A Paper plugin | [Build and install your first plugin](docs/wiki/Paper-Quickstart.md) |
| A Velocity plugin, Minestom server or JDA bot | [Platform setup](docs/wiki/Gradle-Plugin.md#platform-quickstarts) |
| A standalone Java or Kotlin application | [Load your first YAML config](docs/wiki/Getting-Started.md) |
| A build using Maven or direct Gradle dependencies | [Install using the JitPack BOM](docs/wiki/Installation.md) |

Use JDK 25. The Gradle plugin is published as `io.github.quadrixyt18.qavlen` version `0.5.9`. Direct library dependencies use the JitPack tag `v0.5.9`. [Gradle Plugin Portal](https://plugins.gradle.org/plugin/io.github.quadrixyt18.qavlen/0.5.9) · [Release notes](https://github.com/QuadrixYT18/Qavlen/releases/tag/v0.5.9)

### What the Gradle plugin does

Apply it in `build.gradle.kts`, then select your platform and modules:

```kotlin
plugins {
    java
    id("io.github.quadrixyt18.qavlen") version "0.5.9"
}

qavlen {
    platform("paper")
    modules { config() }
}
```

Gradle adds the Qavlen BOM, `qavlen-paper` and `qavlen-config`. Add JitPack in `settings.gradle.kts` and declare your Paper API as `compileOnly`. For deployment, use Shadow to bundle Qavlen into your own plugin JAR, as shown in the [Paper quickstart](docs/wiki/Paper-Quickstart.md).

## Find a module

- [Configuration](docs/wiki/Configuration.md) and [commands](docs/wiki/Commands.md), including [KSP and javac processing](docs/wiki/Annotations.md)
- [Inventory menus](docs/wiki/Inventory-and-Menus.md) and the [game framework](docs/wiki/Game-Framework.md) for Paper/Folia and Minestom
- [Storage](docs/wiki/Storage.md), including JDBC, SQLite and MongoDB, and [caching](docs/wiki/Cache.md)
- [Update checks and staging](docs/wiki/Update-Checker.md), including Paper's restart update folder

See the [GitHub Wiki](https://github.com/QuadrixYT18/Qavlen/wiki), [example projects](examples/README.md) or [contribution guide](CONTRIBUTING.md) for more. Qavlen is licensed under the [Apache License 2.0](LICENSE).
