# Gradle Plugin

The Gradle plugin selects Qavlen modules, imports the matching BOM and adds platform adapters. Server and service APIs remain the consumer project's responsibility.

The configured plugin ID and implementation Maven group are `io.github.quadrixyt18.qavlen`. The Java and Kotlin packages remain `de.quadrixyt.qavlen`. Gradle resolves this plugin only when the exact ID and version are listed in the Plugin Portal; otherwise use the manual coordinates in [Installation](Installation).

## Minimal setup

Plugin resolution uses the Gradle Plugin Portal. The Qavlen modules and BOM resolve from JitPack, so add JitPack to dependency repositories:

```kotlin
// settings.gradle.kts
pluginManagement {
    repositories { gradlePluginPortal(); mavenCentral() }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        maven("https://jitpack.io")
        // Paper API consumers also need Paper's repository.
        maven("https://repo.papermc.io/repository/maven-public/")
    }
}
```

```kotlin
// build.gradle.kts
plugins {
    java
    id("io.github.quadrixyt18.qavlen") version "0.5.5"
}

qavlen {
    platform("paper")
    modules { core() }
}
```

The plugin JAR carries its own version. If `qavlen.version` is omitted, the plugin uses that version for Qavlen libraries. A plain version such as `0.5.4` maps to the JitPack tag `v0.5.4`. Explicit versions matching `major.minor.patch` receive the same mapping; a version already beginning with `v`, a commit ID, or a branch version is passed to JitPack as written. For development builds loaded from an exploded class directory, the fallback is the consuming project's `version`.

The plugin does not change the consumer's Java toolchain and does not add Paper, Velocity, Minestom or JDA APIs. Qavlen 0.5.5 requires Java 25.

## Platforms and modules

`platform(name)` accepts `paper`, `velocity`, `minestom`, `jda`, or `standalone`. It automatically adds the corresponding Qavlen platform artifact for Paper, Velocity and JDA. Minestom has no separate platform artifact; its server API must be declared by the application.

Available module selectors are:

| DSL selector | Artifact |
| --- | --- |
| `core()` | `qavlen-core` |
| `config()` | `qavlen-config` |
| `language()` | `qavlen-language` |
| `commands()` | `qavlen-commands` |
| `commandsProcessor()` | `qavlen-commands-processor` |
| `serialization()` | `qavlen-serialization` |
| `storage()` | `qavlen-storage` |
| `cache()` | `qavlen-cache` |
| `redis()` | `qavlen-cache-redis` |
| `network()` | `qavlen-network` |
| `scheduler()` | `qavlen-scheduler` |
| `updater()` | `qavlen-updater` |
| `brigadier()` | `qavlen-brigadier` |
| `game()` | `qavlen-game-api`, plus `qavlen-game-paper` on Paper or `qavlen-game-minestom` on Minestom |
| `module("game-api")` | Select one artifact by its module key |

Additional module keys are `paper`, `velocity`, `jda`, `game-paper`, and `game-minestom`. The `game()` adapter follows the selected platform even if `platform(...)` is called after `modules { game() }`. Game adapters are available for Paper and Minestom.

Examples:

```kotlin
qavlen {
    platform("paper")
    modules {
        core()
        commands()
        game()
    }
}
```

## Dependency scopes and BOM

Module selectors add dependencies to `implementation` by default. The `module(name, configuration)` method supports `api`, `implementation`, `compileOnly`, `compileOnlyApi`, `runtimeOnly`, `testImplementation`, `testCompileOnly`, `testRuntimeOnly`, `annotationProcessor`, and `ksp`. `api` and `compileOnlyApi` require `java-library`; `annotationProcessor` requires `java`.

```kotlin
qavlen {
    module("core", "api")
    modules { compileOnly("paper") }
}
```

For every configuration used by selected modules, the plugin adds `qavlen-bom` as a Gradle platform. Module dependencies do not specify individual versions. If you do not use the plugin, import the BOM manually; the JitPack version is the release tag:

```kotlin
dependencies {
    implementation(platform("com.github.QuadrixYT18.Qavlen:qavlen-bom:v0.5.4"))
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-config")
}
```

## Command processors

The plugin offers two convenience methods:

```kotlin
qavlen {
    processors { commandsKsp() } // Kotlin sources; apply KSP in plugins {}
    // processors { commandsJavac() } // Java sources; apply java
}
```

They add `qavlen-commands`, add `qavlen-commands-processor` to `ksp` or `annotationProcessor`, and include the BOM in those configurations. The plugin checks that the relevant KSP or Java plugin is applied. It does not apply Kotlin or KSP for you.

## Kotlin and Groovy DSL

Kotlin DSL:

```kotlin
plugins {
    kotlin("jvm") version "2.4.21"
    id("com.google.devtools.ksp") version "2.3.14"
    id("io.github.quadrixyt18.qavlen") version "0.5.5"
}

qavlen {
    platform("standalone")
    modules { commands() }
    processors { commandsKsp() }
}
```

Groovy DSL:

```groovy
plugins {
    id 'java'
    id 'io.github.quadrixyt18.qavlen' version '0.5.5'
}

qavlen {
    platform 'paper'
    modules { core(); commands() }
    processors { commandsJavac() }
}
```

Use the consumer's normal Gradle plugin declarations for Kotlin, KSP, Shadow and platform tooling. The Qavlen plugin does not apply them automatically.

## Shadow and relocation

Apply Shadow yourself. `shadow { relocate(from, to) }` records validated Java package names and applies them to `shadowJar` when the Shadow plugin is present. The plugin enables service-file merging and processes Kotlin module metadata using targeted duplicate handling. Platform APIs should remain `compileOnly` and must not be shaded.

```kotlin
plugins {
    id("com.gradleup.shadow") version "9.6.1"
}

qavlen {
    platform("velocity")
    modules { commands() }
    shadow {
        relocate("de.quadrixyt.qavlen", "example.plugin.internal.qavlen")
    }
}
```

## Metadata

`projectVersion` supplies the version written to generated metadata and defaults to the consuming project's Gradle version. Metadata generation is opt-in. When enabled for the selected platform, the plugin wires the generated file into `processResources`.

### Paper

```kotlin
qavlen {
    platform("paper")
    paper {
        name.set("Example")
        mainClass.set("example.Plugin")
        apiVersion.set("26.3")
        authors.add("Example Author")
        dependencies.add("LuckPerms")
        generateMetadata.set(true)
    }
}
```

Paper settings: `name`, `description`, `authors`, `website`, `prefix`, `load` (`STARTUP` or `POSTWORLD`), `dependencies`, `softDependencies`, `loadBefore`, `provides`, `libraries`, `mainClass`, `apiVersion`, `foliaSupported`, and `generateMetadata`. The generator validates the plugin name, main class, load enum and coordinates. Put commands and permission sections in a checked-in `plugin.yml` if required.

### Velocity

```kotlin
qavlen {
    platform("velocity")
    velocity {
        id.set("example")
        name.set("Example")
        mainClass.set("example.Plugin")
        authors.add("Example Author")
        generateMetadata.set(true)
    }
}
```

Velocity settings: `id`, `name`, `description`, `url`, `authors`, `mainClass`, `dependencies`, `optionalDependencies`, `provides`, and `generateMetadata`. Use this when you are not relying on Velocity's own annotation processor to produce `velocity-plugin.json`.

## Development and diagnostic tasks

- `qavlenInfo` prints the selected version, platform and modules.
- `qavlenCheck` validates module, platform, dependency-scope and processor selection.
- `qavlenDoctor` reports common configuration problems and the local Java version used by Qavlen run tasks.
- `qavlenDependencies` lists selected modules and dependency scopes.
- `qavlenGenerateMetadata` and `qavlenGenerateVelocityMetadata` generate requested platform metadata.
- `qavlenVerifyJar` builds and checks the JAR for required metadata and accidentally bundled platform APIs. It checks `shadowJar` when Shadow is applied.
- `qavlenPaperRun` runs a Paper server JAR you provide. Defaults are `run/paper/server.jar`, `run/paper`, and `nogui`.
- `qavlenMinestomRun` is registered when Gradle's `application` plugin is applied. Set `minestomMainClass` to the application's entry point.

`developmentJavaVersion` controls only Qavlen's local Paper and Minestom launch tasks; it defaults to 25 and does not configure compilation or the consumer toolchain. Other options are `paperServerJar`, `paperServerDirectory`, `paperServerArguments`, `minestomArguments`, and `minestomMainClass`.

## Multi-module projects

Apply the plugin only to the subprojects that need Qavlen. Each subproject can select its own platform and modules. With a shared convention plugin, centralize the plugin version there and configure each project with its own `qavlen {}` block. The Qavlen library dependencies are added to the project where the plugin is applied; they are not added to the root project automatically.

## Configuration cache

The plugin declares Configuration Cache compatibility in its Plugin Portal metadata. TestKit runs representative diagnostics, dependency-selection, metadata-generation and JAR-verification tasks with `--configuration-cache`; it also checks cache reuse for configuration and metadata scenarios. This does not claim that every third-party plugin in a consumer build is compatible.

## Manual installation

If the plugin ID/version is not listed in the Plugin Portal, add JitPack and the BOM manually. Use the version of a published Git tag, including its leading `v`; see [Installation](Installation) for Maven coordinates and platform API repositories.
