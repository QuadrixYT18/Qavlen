# Gradle Plugin

The Gradle plugin selects Qavlen modules, imports the matching BOM and adds platform adapters. Server and service APIs remain the consumer project's responsibility.

The plugin ID is `io.github.quadrixyt18.qavlen`. Use `0.5.9` in `plugins {}`. Imports in Java and Kotlin use `de.quadrixyt.qavlen`. For a complete project with a deployable JAR, follow the [Paper quickstart](Paper-Quickstart).

| Where | What to set |
| --- | --- |
| `settings.gradle.kts` → `pluginManagement` | Gradle Plugin Portal for the build plugin |
| `settings.gradle.kts` → `dependencyResolutionManagement` | JitPack for Qavlen and the repositories needed by your other dependencies |
| `build.gradle.kts` → `plugins` | Java or Kotlin, Qavlen, and Shadow if packaging a server plugin |
| `build.gradle.kts` → `qavlen` | Platform and the Qavlen modules your code uses |

## Configure Gradle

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
    id("io.github.quadrixyt18.qavlen") version "0.5.9"
}

qavlen {
    platform("paper")
    modules { config() }
}
```

The plugin JAR carries its own version and uses it for Qavlen libraries by default. To select a different library version, set the extension property:

```kotlin
qavlen {
    version.set("0.5.9")
    platform("standalone")
    modules { config() }
}
```

A plain semantic version such as `0.5.9` maps to JitPack tag `v0.5.9`. A value already beginning with `v`, a commit ID or a branch version is passed to JitPack as written. Set this override only when your project deliberately uses a different library version from the build plugin.

The plugin does not change the consumer's Java toolchain and does not add Paper, Velocity, Minestom or JDA APIs. Qavlen 0.5.9 requires Java 25.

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
| `storageSqlite()` | `qavlen-storage-sqlite` (0.5.9+) |
| `storageMongodb()` | `qavlen-storage-mongodb` (0.5.9+) |
| `cache()` | `qavlen-cache` |
| `redis()` | `qavlen-cache-redis` |
| `network()` | `qavlen-network` |
| `scheduler()` | `qavlen-scheduler` |
| `updater()` | `qavlen-updater`; also `qavlen-updater-paper` when selecting Paper with the 0.5.9+ plugin |
| `brigadier()` | `qavlen-brigadier` |
| `game()` | `qavlen-game-api`, plus `qavlen-game-paper` on Paper or `qavlen-game-minestom` on Minestom |
| `gameApi()` | `qavlen-game-api` only |
| `gamePaper()` / `gameMinestom()` | The selected adapter; `game-api` must also be selected |
| `menu()` | `qavlen-menu-api` and `qavlen-menu-core`, plus `qavlen-menu-paper` on Paper/Folia or `qavlen-menu-minestom` on Minestom |
| `menuApi()` / `menuCore()` | Shared menu API or runtime only |
| `menuPaper()` / `menuMinestom()` | A platform adapter; use `menu()` for automatic selection |
| `module(name)` | Select any artifact by its key |

Additional module keys are `commands-processor`, `paper`, `velocity`, `jda`, `game-api`, `game-paper`, `game-minestom`, `menu-api`, `menu-core`, `menu-paper`, and `menu-minestom`. Both `game()` and `menu()` follow the selected platform even when `platform(...)` is called after the module selector. The menu adapter is available for Paper/Folia and Minestom; standalone and other platform projects can select the neutral menu API and runtime. `paper()`, `velocity()`, `jda()`, `minestom()` and `standalone()` inside `modules {}` are aliases for `platform(...)`.

With the 0.5.9 plugin, use `updater("api")` to expose the workflow API from a Java Library project. The Paper adapter follows the updater's scope whether Paper is selected before or after it. Use `module("updater-paper")` for direct selection.

```groovy
qavlen {
    platform('paper')
    modules {
        storageSqlite()
        module('storage-mongodb', 'runtimeOnly')
        updater()
    }
}
```

Use the MongoDB runtime-only scope only if your project does not import the MongoDB API. With Shadow, keep the SQLite driver package, native resources and driver service metadata. Use the same runtime dependencies as in an unshaded distribution and validate the resulting JAR on the deployment OS.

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

## Platform quickstarts

Use the repositories above and JDK 25. Each build declares its own platform API. The Paper and Velocity snippets select dependencies; for deployment, also provide plugin metadata and use Shadow to package Qavlen.

### Paper

```kotlin
plugins {
    java
    id("io.github.quadrixyt18.qavlen") version "0.5.9"
}

qavlen { platform("paper"); modules { config() } }

dependencies { compileOnly("io.papermc.paper:paper-api:26.3.build.256-stable") }
```

### Velocity

```kotlin
plugins {
    java
    id("io.github.quadrixyt18.qavlen") version "0.5.9"
}

qavlen { platform("velocity"); modules { commands() } }

dependencies { compileOnly("com.velocitypowered:velocity-api:4.3.1") }
```

### Minestom

```kotlin
plugins {
    kotlin("jvm") version "2.4.21"
    application
    id("io.github.quadrixyt18.qavlen") version "0.5.9"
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
    id("io.github.quadrixyt18.qavlen") version "0.5.9"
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
    id("io.github.quadrixyt18.qavlen") version "0.5.9"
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
    id("io.github.quadrixyt18.qavlen") version "0.5.9"
}

qavlen {
    platform("standalone")
    module("core", "api")
}
```

For every configuration used by selected modules, the plugin adds `qavlen-bom` as a Gradle platform. Module dependencies do not specify individual versions. If you do not use the plugin, import the BOM manually; the JitPack version is the release tag:

```kotlin
dependencies {
    implementation(platform("com.github.QuadrixYT18.Qavlen:qavlen-bom:v0.5.9"))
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
    id("io.github.quadrixyt18.qavlen") version "0.5.9"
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
    id 'io.github.quadrixyt18.qavlen' version '0.5.9'
}

qavlen {
    platform 'paper'
    modules { core(); commands() }
    processors { commandsJavac() }
}
```

Use the consumer's normal Gradle plugin declarations for Kotlin, KSP, Shadow and platform tooling. The Qavlen plugin does not apply them automatically.

## Shadow and relocation

With Qavlen 0.5.9 and Shadow 9.6.1, applying both plugins directly can fail while Gradle creates `shadowJar`. Use the [standalone Shadow task in the Paper quickstart](Paper-Quickstart#2-configure-the-build) to keep the Qavlen DSL, or use the [manual Qavlen BOM](Installation#gradle) with an existing Shadow build.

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
- `qavlenVerifyJar` checks the ordinary JAR for required metadata and accidentally bundled platform APIs. When you register a standalone Shadow task as in the quickstart, inspect its separate output before deploying it.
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

For Maven or a Gradle build that declares its dependencies directly, see [Installation](Installation). The BOM and library coordinates use the JitPack tag `v0.5.9`.
