# Qavlen

Qavlen is a modular Kotlin and Java library for JVM applications with integrations for [Paper](https://papermc.io), [Minestom](https://minestom.net), [Velocity](https://papermc.io/software/velocity) and [JDA](https://github.com/discord-jda/JDA). Its general modules - configuration, localization, commands, storage, caching, serialization, networking and scheduling - work without Minecraft or Discord; the platform modules build on them. Optional `qavlen-game-api`, `qavlen-game-paper` and `qavlen-game-minestom` modules provide shared match logic and complete Paper/Minestom adapters without introducing Minecraft dependencies into existing Qavlen modules.

Commands are defined once, with annotations or in code, and run as native Brigadier commands on Paper and Velocity, as slash commands on Discord, or from plain text in any application.

```kotlin
@Command("coins", description = "coins.description")
class CoinsCommand(private val economy: Economy) {
    @Execute
    fun balance(@Sender player: Player, context: CommandContext) {
        context.replyTranslated("coins.balance", placeholder("amount", economy.balance(player)))
    }

    @Subcommand("give")
    @Permission("coins.admin")
    fun give(target: Player, @Range(min = 1.0) amount: Int) {
        economy.deposit(target, amount)
    }
}
```

```java
@Command(name = "coins")
public final class CoinsCommand {
    @Subcommand(path = "give")
    @Permission("coins.admin")
    public void give(CommandContext context, Player target, @Range(min = 1) int amount) {
        context.replyTranslated("coins.given", Placeholder.of("amount", amount));
    }
}
```

The annotation processor (KSP for Kotlin, javac for Java) validates command classes at compile time and generates small descriptors, so there is no classpath scanning or reflective invocation at runtime.

## Configuration

```kotlin
@Configuration("My plugin")
data class PluginConfig(
    @Comment("Maximum player count")
    @Range(min = 1.0, max = 100.0)
    val maxPlayers: Int = 20,
    val database: DatabaseSettings = DatabaseSettings(database = "myplugin"),
)

val config = Configs.open<PluginConfig>(Path.of("config.yml")) { environment("MYPLUGIN") }
config.update { copy(maxPlayers = 50) }
config.save()
```

The file is created with comments from the defaults, missing values are added without touching existing ones, every value is validated before it becomes active, and environment overrides never end up in the file.

Path-based files can start from a default file in `src/main/resources`. It is copied on the first start, and later plugin versions only add missing keys, together with their comments:

```kotlin
val config = YamlConfig.load(dataFolder.toPath().resolve("config.yml"), javaClass.classLoader)
```

Messages in a configuration render as MiniMessage components. Placeholder values are inserted as plain text, so a player named `<click:run_command:/op me>` cannot inject tags:

```kotlin
val messages = YamlConfig.load(dataPath.resolve("messages.yml"))
player.sendMessage(messages.getComponent("welcome", "player" to player.name))
```

An update check for your own plugin needs one call; it runs asynchronously and never installs anything:

```kotlin
UpdateChecker.modrinth("my-plugin", pluginMeta.version) { platform("paper") }.checkAsync().thenAccept { result ->
    if (result is UpdateResult.Available) logger.info("Update ${result.latestVersion}: ${result.releaseUrl}")
}
```

## Modules

| Artifact | Purpose |
| --- | --- |
| `qavlen-core` | Resource scopes, atomic file writes, duration parsing |
| `qavlen-config` | YAML/JSON files with defaults, validation, migrations, backups and safe reloads; MiniMessage components with injection-safe placeholders |
| `qavlen-language` | Translations with locale fallbacks, namespaces and typed placeholders, rendered as Adventure components |
| `qavlen-commands` | Command definitions, typed arguments, permissions, cooldowns, localized errors |
| `qavlen-commands-processor` | Annotation processor for `ksp` and `annotationProcessor`, managed by the Gradle plugin |
| `qavlen-brigadier` | Brigadier tree builder shared by Paper and Velocity |
| `qavlen-paper` | Brigadier commands, menus, items, plugin messaging, Folia-aware scheduling, events, persistent data, safe teleports |
| `qavlen-velocity` | Proxy commands and plugin messaging |
| `qavlen-jda` | Localized slash commands, autocomplete, change-aware registration |
| `qavlen-storage` | HikariCP, prepared statements, transactions, async queries, migrations; MariaDB, PostgreSQL and SQLite, with data transfer between them |
| `qavlen-cache` / `qavlen-cache-redis` | Caffeine local cache and optional Redis cache |
| `qavlen-serialization` | Jackson-based JSON codec and typed configurations for data classes and records (YAML with comments, JSON, TOML) |
| `qavlen-network` | JSON REST client with timeouts and bounded retries |
| `qavlen-scheduler` | Error-tolerant delayed and repeating tasks |
| `qavlen-updater` | Update checks for your plugin on Modrinth, GitHub Releases and Hangar, with channels and compatibility filters |
| `qavlen-game-api` | Platform-neutral match lifecycle, players, teams, results, events and game service contracts, with Java-facing identifier facades |
| `qavlen-game-paper` | Paper game instances, scheduling, worlds, players, inventory, scoreboards, presentation and boss bars |
| `qavlen-game-minestom` | Minestom game instances, scheduling, instances, players, inventory, blocks, sidebars and presentation |
| `qavlen-bom` | Version alignment for published Qavlen modules |
| `de.quadrixyt.qavlen` | Gradle plugin for selecting Qavlen modules and platform adapters |

## Installation

Qavlen requires Java 25 and is published through [JitPack](https://jitpack.io/#QuadrixYT18/Qavlen). Replace `VERSION` with the release tag you want to use or a commit hash.

```kotlin
repositories {
    mavenCentral()
    maven("https://jitpack.io")
}

dependencies {
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-paper:VERSION")
    ksp("com.github.QuadrixYT18.Qavlen:qavlen-commands-processor:VERSION")              // Kotlin
    // annotationProcessor("com.github.QuadrixYT18.Qavlen:qavlen-commands-processor:VERSION") // Java
}
```

Platform APIs (Paper, Minestom, Velocity, JDA, JDBC drivers) are not bundled; declare them yourself. Plugins should shade and relocate Qavlen — see [Installation](docs/wiki/Installation.md).

Game modules are opt-in. Depend on `qavlen-game-api` for platform-independent match logic, and add exactly the adapter you use (`qavlen-game-paper` or `qavlen-game-minestom`). Neither adapter is a dependency of the general Qavlen modules.

Arena templates can be allocated and reset on Paper and Minestom within each platform's world-management rules. Optional `GameProgressionProvider` implementations connect match results to external statistics and reward storage without adding a database dependency. Resource-pack requests expose client status subscriptions for accepted, downloaded, declined and failed packs; details are in the [Game Framework guide](docs/wiki/Game-Framework.md).

The public Gradle plugin is published to the Gradle Plugin Portal as `de.quadrixyt.qavlen`; Qavlen library artifacts resolve from JitPack. For release 0.5.5, set both versions to `0.5.5` and select only the modules used by the project:

```kotlin
plugins {
    id("org.jetbrains.kotlin.jvm") version "2.4.21"
    id("application")
    id("de.quadrixyt.qavlen") version "0.5.5"
}

repositories {
    mavenCentral()
    maven("https://jitpack.io")
}

dependencies {
    implementation("net.minestom:minestom:2026.12.07b-26.3")
}

application {
    mainClass.set("example.MainKt")
}

qavlen {
    version.set("0.5.5")
    platform("minestom")
    minestomMainClass.set("example.MainKt")
    modules { game() }
}
```

The plugin also registers `qavlenInfo` and `qavlenCheck`. For builds that do not use the plugin, import `qavlen-bom` as a Gradle platform to align Qavlen dependency versions.

```kotlin
dependencies {
    implementation(platform("com.github.QuadrixYT18.Qavlen:qavlen-bom:VERSION"))
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-game-api")
}
```

## Compatibility

| | Version | Verified |
| --- | --- | --- |
| Java | 25 | CI |
| Kotlin / KSP | 2.4.21 / 2.3.14 | CI, binary compatibility checks |
| Paper | 26.3 | live server and CI |
| Minestom | `2026.12.07b-26.3` | adapter tests; no live deployment recorded |
| Velocity | 4.3.1 | live proxy and CI |
| Qavlen game adapters / Gradle plugin | 0.5.5-SNAPSHOT | current working-tree changes have not been verified by a complete build; rerun CI and API checks before release |
| JDA | 6.7.0 | CI (not yet against Discord) |
| Redis | 8 | CI |

See [Compatibility](docs/wiki/Compatibility.md) for every dependency and what exactly was tested.

## Documentation

- [Wiki](https://github.com/QuadrixYT18/Qavlen/wiki), maintained in [`docs/wiki`](docs/wiki)
- [Examples](examples) for plain JVM, Paper, Minestom game servers, Velocity and JDA in Kotlin and Java
- KDoc in the sources; every module publishes a sources jar

## Building

```shell
./gradlew build
```

This compiles all modules and examples and runs the tests, ktlint and detekt. Redis tests run when `REDIS_URL` is set.

## License

Apache License 2.0, see [LICENSE](LICENSE).
