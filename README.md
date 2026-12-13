# Qavlen

Qavlen is a set of Kotlin-first libraries with Java-friendly APIs for JVM applications. Its optional modules provide configuration, commands, localization, storage, caching, networking and scheduling, with integrations for Paper, Velocity, Minestom and JDA.

[![Build](https://github.com/QuadrixYT18/Qavlen/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/QuadrixYT18/Qavlen/actions/workflows/ci.yml) [![License](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)

## Install with Gradle

The Gradle plugin is `io.github.quadrixyt18.qavlen`. Its first public listing is awaiting Plugin Portal approval. After version `0.5.7` appears in the Portal, this is the preferred setup for a Paper plugin:

```kotlin
plugins {
    id("io.github.quadrixyt18.qavlen") version "0.5.7"
}

qavlen {
    platform("paper")
    modules { config(); commands() }
}
```

Add JitPack and Paper's repository to dependency resolution in `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        maven("https://jitpack.io")
        maven("https://repo.papermc.io/repository/maven-public/")
    }
}
```

Declare the Paper API as `compileOnly` in `build.gradle.kts`:

```kotlin
dependencies {
    compileOnly("io.papermc.paper:paper-api:<paper-version>")
}
```

Replace `<paper-version>` with the API version used by your server. The Qavlen plugin adds the selected modules, matching BOM and Paper adapter. It does not add platform APIs or configure your Java toolchain. Until the plugin is approved, use the manual Gradle setup in [Installation](docs/wiki/Installation.md).

## First use

```kotlin
import de.quadrixyt.qavlen.config.YamlConfig
import java.nio.file.Path

fun main() {
    val config = YamlConfig.load(Path.of("config.yml"))
    val serverName = config.getString("server.name", "lobby")
    println("Starting $serverName")
}
```

## Platforms and modules

Platform integrations are available for Paper/Folia, Velocity, Minestom and JDA. General modules also work in standalone JVM applications. Select only the modules your project uses.

Core modules include configuration, commands and processors, localization, serialization, JDBC storage, local and Redis caches, networking, scheduling and updates. Optional integrations include Brigadier, Adventure, the Game Framework, and the session-based menu framework for Paper/Folia and Minestom.

Qavlen 0.5.9 adds dedicated SQLite and MongoDB modules and an opt-in update workflow. See [Storage](docs/wiki/Storage.md) and [Updates](docs/wiki/Update-Checker.md) for module selection, examples, and deployment.

## Documentation and examples

- [Getting Started](docs/wiki/Getting-Started.md)
- [Installation](docs/wiki/Installation.md)
- [Gradle Plugin](docs/wiki/Gradle-Plugin.md)
- [Module and platform guides](docs/wiki/Home.md)
- [Inventory and Menus](docs/wiki/Inventory-and-Menus.md)
- [Examples](examples/README.md)
- [GitHub Wiki](https://github.com/QuadrixYT18/Qavlen/wiki)
- [Contributing](CONTRIBUTING.md)

## Requirements and license

Qavlen 0.5.7 requires Java 25. The checked-in Gradle Wrapper specifies the build's Gradle version. Qavlen is licensed under the [Apache License 2.0](LICENSE).
