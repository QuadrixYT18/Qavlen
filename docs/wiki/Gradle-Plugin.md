# Gradle Plugin

Apply `io.github.quadrixyt18.qavlen` in settings to configure repositories and in a JVM project to select platform and library dependencies. The release version here is `0.6.2`. See the [Paper quickstart](Paper-Quickstart.md) for a complete application layout and build.

## Repository management

```kotlin
// settings.gradle.kts
plugins { id("io.github.quadrixyt18.qavlen") version "0.6.2" }

// Keep your existing mode and repository definitions here.
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
}
```

The settings plugin appends JitPack for the Qavlen group, Maven Central for runtime dependencies, and Paper's repository for Paper/Velocity dependencies. It preserves any existing repositories and their order, including repositories at matching URLs. Platform repositories only serve their relevant groups. The Gradle Plugin Portal is for resolving the Gradle plugin itself.

| Repository mode | How Gradle resolves dependencies |
| --- | --- |
| `PREFER_PROJECT` (default) | Projects with no repositories use the settings list. If a Qavlen-enabled project declares its own repositories, Qavlen appends missing entries to that list because Gradle prefers it. |
| `PREFER_SETTINGS` | Qavlen adds its repositories in settings. Project repositories remain subject to Gradle's settings preference. |
| `FAIL_ON_PROJECT_REPOS` | Apply Qavlen in settings. The project plugin uses the central list without adding project repositories. |

For projects that keep repositories in `build.gradle.kts`, applying only the project plugin can add JitPack, Maven Central and the repository for the selected platform. Apply the settings plugin when the build manages its repositories centrally so automation runs before Gradle locks that configuration.

For an organization-managed mirror, set `qavlenRepositories { libraryRepository.set("https://maven.example.org/qavlen") }` in settings. For a build that manages everything itself, set `qavlen.manageRepositories=false` in `gradle.properties`. The settings DSL also exposes `qavlenRepositories { enabled.set(false) }`. In a project-only setup, use `qavlen { manageRepositories.set(false) }` to opt out per project.

## Select a platform and features

```kotlin
// build.gradle.kts (Qavlen version declared in settings)
plugins {
    java
    id("io.github.quadrixyt18.qavlen")
}

qavlen {
    platform("paper")
    modules {
        config()
        menu()
    }
}
```

`platform("folia")` selects the same Qavlen adapter as `paper`. The other values are `velocity`, `minestom`, `jda`, and `standalone`. A project selects one platform. Paper, Velocity and JDA select their adapter, and `game()` or `menu()` add a matching adapter where one exists. Declare the actual platform API separately.

| Selector | Library artifact | Use |
| --- | --- | --- |
| `core()` | `qavlen-core` | JVM utilities and scheduling |
| `config()` | `qavlen-config` | Path-based and typed configuration, serialization and translations |
| `commands()` | `qavlen-commands` | Command definitions and Brigadier bridge |
| `network()` | `qavlen-network` | HTTP and JSON clients |
| `storage()` | `qavlen-storage` | Pooled JDBC and migrations |
| `storageSqlite()` | `qavlen-storage-sqlite` | Embedded SQLite, WAL and snapshots |
| `storageMongodb()` | `qavlen-storage-mongodb` | MongoDB collections and transactions |
| `cache()` | `qavlen-cache` | In-process cache |
| `redis()` | `qavlen-cache-redis` | Redis cache |
| `updater()` | `qavlen-updater` | Release checks, downloads and optional Paper staging |
| `processors { commands() }` | `qavlen-commands-processor` | Generate command bindings for Kotlin or Java |
| `platform("paper")` | `qavlen-paper` | Paper and Folia adapter |
| `platform("velocity")` | `qavlen-velocity` | Velocity adapter |
| `platform("jda")` | `qavlen-jda` | JDA adapter |
| `game()` | `qavlen-game-api`, plus `qavlen-game-paper` or `qavlen-game-minestom` | Games, arenas and rounds |
| `menu()` | `qavlen-menu`, plus `qavlen-menu-paper` or `qavlen-menu-minestom` | Menu definitions, sessions and inventory views |

Use `gameApi()` for game definitions without adapter selection, or `module("menu")` with the standalone platform for neutral menus. `module(name, configuration)` supports direct selection using the artifact name without the `qavlen-` prefix. The BOM follows the selected dependency scopes.

## Platform quickstarts

Use the settings plugin above and JDK 25. Each build declares its own platform API. The Paper and Velocity snippets select dependencies; for deployment, also provide plugin metadata and use Shadow to package Qavlen.

### Paper

```kotlin
plugins {
    java
    id("io.github.quadrixyt18.qavlen")
}

qavlen { platform("paper"); modules { config() } }

dependencies { compileOnly("io.papermc.paper:paper-api:26.3.build.256-stable") }
```

### Velocity

```kotlin
plugins {
    java
    id("io.github.quadrixyt18.qavlen")
}

qavlen { platform("velocity"); modules { commands() } }

dependencies { compileOnly("com.velocitypowered:velocity-api:4.3.1") }
```

### Minestom

```kotlin
plugins {
    kotlin("jvm") version "2.4.21"
    application
    id("io.github.quadrixyt18.qavlen")
}

qavlen { platform("minestom"); modules { game() } }

dependencies { implementation("net.minestom:minestom:2026.12.07b-26.3") }
application { mainClass.set("example.MainKt") }
```

### JDA

```kotlin
plugins {
    java
    application
    id("io.github.quadrixyt18.qavlen")
}

qavlen { platform("jda") }

dependencies { implementation("net.dv8tion:JDA:6.7.0") }
application { mainClass.set("example.Bot") }
```

### Standalone JVM

```kotlin
plugins {
    kotlin("jvm") version "2.4.21"
    application
    id("io.github.quadrixyt18.qavlen")
}

qavlen { platform("standalone"); modules { config() } }
application { mainClass.set("example.MainKt") }
```

For Java, apply `java` or `application` and set `mainClass` to the fully qualified Java class name. KSP is only needed for annotated Kotlin commands; Java annotated commands use `annotationProcessor`. The examples above do not enable command processing.

## Dependency scopes and BOM

Module selectors add dependencies to `implementation` by default. The `module(name, configuration)` method supports `api`, `implementation`, `compileOnly`, `compileOnlyApi`, `runtimeOnly`, `testImplementation`, `testCompileOnly`, `testRuntimeOnly`, `annotationProcessor`, and `ksp`. `api` and `compileOnlyApi` require `java-library`; `annotationProcessor` requires `java`.

Convenience methods are available for each scope: `api(name)`, `implementation(name)`, `compileOnly(name)`, `compileOnlyApi(name)`, `runtimeOnly(name)`, `testImplementation(name)`, `testCompileOnly(name)`, `testRuntimeOnly(name)`, `annotationProcessor(name)` and `ksp(name)`. The equivalent generic form is `module("config", "implementation")`.

`game(configuration)` selects `game-api` and the matching Paper or Minestom adapter in the same scope. The no-argument `game()` form uses `implementation`.

```kotlin
plugins {
    `java-library`
    id("io.github.quadrixyt18.qavlen")
}

qavlen {
    platform("standalone")
    module("core", "api")
}
```

For every configuration used by selected modules, the plugin adds `qavlen-bom` as a Gradle platform. Module dependencies do not specify individual versions. If you do not use the plugin, import the BOM manually; the JitPack version is the release tag:

```kotlin
dependencies {
    implementation(platform("com.github.QuadrixYT18.Qavlen:qavlen-bom:v0.6.2"))
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-config")
}
```

## Command processors

Use `processors { commands() }` to select the processor automatically. Kotlin JVM selects KSP and Java selects javac. The explicit selectors are available when the project needs to choose:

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
    id("io.github.quadrixyt18.qavlen")
}

qavlen {
    platform("standalone")
    modules { commands() }
    processors { commandsKsp() }
}
```

Groovy uses the same plugin ID and settings extension:

```groovy
// settings.gradle
plugins { id 'io.github.quadrixyt18.qavlen' version '0.6.2' }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
}
```

In `build.gradle`:

```groovy
plugins {
    id 'java'
    id 'io.github.quadrixyt18.qavlen'
}

qavlen {
    platform 'paper'
    modules { core(); commands() }
    processors { commands() }
}
```

Use the consumer's normal Gradle plugin declarations for Kotlin, KSP, Shadow and platform tooling. The Qavlen plugin does not apply them automatically.

## Shadow and relocation

Apply Shadow alongside Qavlen. Use `qavlen { shadow { relocate("de.quadrixyt.qavlen", "example.internal.qavlen") } }` to relocate Qavlen. The plugin configures service-file merging and preserves inputs to Kotlin metadata transformation. `qavlenVerifyJar` checks the shaded artifact when Shadow is applied. See the [Paper quickstart](Paper-Quickstart.md#2-configure-the-build) for the full build.

Keep server APIs on `compileOnly`. Bundle your runtime dependencies, merge service files, preserve Kotlin module metadata, and relocate Qavlen into a namespace unique to your plugin. Keep the SQLite driver's package and native assets intact when using that module.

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
- `qavlenVerifyJar` verifies the shaded JAR with Shadow or the ordinary JAR otherwise. It checks plugin metadata and rejects accidentally bundled platform APIs.
- `qavlenPaperRun` runs a Paper server JAR you provide. Defaults are `run/paper/server.jar`, `run/paper`, and `nogui`.
- `qavlenMinestomRun` is registered when Gradle's `application` plugin is applied. Set `minestomMainClass` to the application's entry point.

`developmentJavaVersion` controls only Qavlen's local Paper and Minestom launch tasks; it defaults to 25 and does not configure compilation or the consumer toolchain. Other options are `paperServerJar`, `paperServerDirectory`, `paperServerArguments`, `minestomArguments`, and `minestomMainClass`.

### Extension properties

| Property | Default | Purpose |
| --- | --- | --- |
| `version` | Plugin implementation version | Version of Qavlen libraries and BOM. Numeric release versions map to a JitPack `v` tag. |
| `projectVersion` | Gradle `project.version` | Version written into generated Paper or Velocity metadata. |
| `developmentJavaVersion` | `25` | Java toolchain used by local server launch tasks only. |
| `paperServerJar` | `run/paper/server.jar` | JAR run by `qavlenPaperRun`. |
| `paperServerDirectory` | `run/paper` | Working directory for the Paper run task. |
| `paperServerArguments` | `nogui` | Arguments passed after `-jar`. |
| `minestomMainClass` | unset | Main class for `qavlenMinestomRun`; set this when using Gradle's `application` plugin. |
| `minestomArguments` | empty | Arguments passed to the Minestom application's main class. |

`version` and `projectVersion` are Gradle `Property` values; set them with `version.set("...")` and `projectVersion.set("...")` inside `qavlen {}`. The nested `paper {}` and `velocity {}` blocks expose the metadata fields listed above.

## Multi-module projects

Apply the plugin only to the subprojects that need Qavlen. Each subproject can select its own platform and modules. With a shared convention plugin, centralize the plugin version there and configure each project with its own `qavlen {}` block. The Qavlen library dependencies are added to the project where the plugin is applied; they are not added to the root project automatically.

## Configuration cache

The plugin declares Configuration Cache compatibility in its Plugin Portal metadata. TestKit covers diagnostics, dependency selection, metadata generation and JAR verification with `--configuration-cache`, including cache reuse. Compatibility of other plugins in a consumer build depends on those plugins.

## Manual installation

For Maven or a Gradle build that declares its dependencies directly, see [Installation](Installation.md). The BOM and library coordinates use the JitPack tag `v0.6.2`.
