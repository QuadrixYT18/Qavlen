# Qavlen

Qavlen is a set of Kotlin and Java libraries for JVM applications. Its optional modules cover configuration, commands, localization, storage, caching, networking and scheduling, with integrations for Paper, Velocity, Minestom and JDA.

[![Build](https://github.com/QuadrixYT18/Qavlen/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/QuadrixYT18/Qavlen/actions/workflows/ci.yml) [![License](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)

## Install

The installation example uses the released library version `0.5.4`. Use JitPack and the BOM to select modules. The Gradle plugin is not listed in the Plugin Portal at the time of this update; confirm its listing before applying it.

```kotlin
repositories {
    mavenCentral()
    maven("https://jitpack.io")
}

dependencies {
    implementation(platform("com.github.QuadrixYT18.Qavlen:qavlen-bom:v0.5.4"))
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-config")
}
```

Java 25 or newer is required. Platform APIs such as Paper, Velocity and JDA are declared by the application separately. See [Installation](docs/wiki/Installation.md) for platform repositories and annotation processors.

## Platforms

Optional integrations are available for Paper, Velocity, Minestom and JDA. General-purpose modules also work in standalone JVM applications.

## First use

```kotlin
import de.quadrixyt.qavlen.config.YamlConfig
import java.nio.file.Path

val config = YamlConfig.load(Path.of("config.yml"))
val serverName = config.getString("server.name", "lobby")
```

## Modules

- **Core:** configuration, typed serialization and localization
- **Commands:** shared command API, KSP and javac processors, Brigadier and platform adapters
- **Persistence:** JDBC storage, local and Redis caches
- **Utilities:** networking, scheduling and update checks
- **Game framework:** platform-neutral game API with Paper and Minestom adapters
- **Integrations:** Paper, Velocity and JDA

Each module is optional. The shared Game API does not add a Minecraft dependency to other modules.

## Documentation and examples

- [Getting started](docs/wiki/Getting-Started.md)
- [Installation](docs/wiki/Installation.md)
- [Gradle plugin](docs/wiki/Gradle-Plugin.md)
- [Module and platform guides](docs/wiki/Home.md)
- [Examples](examples/README.md)
- [GitHub Wiki](https://github.com/QuadrixYT18/Qavlen/wiki)

## Requirements and license

The current release requires Java 25. The checked-in Gradle Wrapper specifies the build's Gradle version. Qavlen is licensed under the [Apache License 2.0](LICENSE); contributions follow [CONTRIBUTING.md](CONTRIBUTING.md).
