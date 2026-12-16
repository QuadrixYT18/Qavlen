# Gradle Plugin

**English** · [Deutsch](Gradle-Plugin.md)

Apply `io.github.quadrixyt18.qavlen` in settings to configure repositories and in a JVM project to select platform and library dependencies. The release version here is `0.6.4`. See the [Paper quickstart](Paper-Quickstart-EN.md) for a complete application layout and build.

Apply Qavlen once in `settings.gradle(.kts)`. The settings plugin automatically
applies the project plugin to each project, so `qavlen { ... }` is available
without a second Qavlen plugin declaration.

## Repository management

```kotlin
// settings.gradle.kts
plugins { id("io.github.quadrixyt18.qavlen") version "0.6.4" }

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

For builds using centralized repositories, the settings plugin configures them
before Gradle locks the settings. In project-only setups, apply Qavlen directly
in the project; the plugin configures project repositories where Gradle permits.

For an organization-managed mirror, set `qavlenRepositories { libraryRepository.set("https://maven.example.org/qavlen") }` in settings. For a build that manages everything itself, set `qavlen.manageRepositories=false` in `gradle.properties`. The settings DSL also exposes `qavlenRepositories { enabled.set(false) }`. In a project-only setup, use `qavlen { manageRepositories.set(false) }` to opt out per project.

## Select a platform and features

```kotlin
// build.gradle.kts (Qavlen version declared in settings)
plugins {
    java
}

qavlen {
    platform("paper")
    modules {
        config()
        menu()
    }
}
```

`platform("folia")` selects the same Qavlen adapter as `paper`. The other values are `velocity`, `minestom`, `jda`, and `standalone`. A project selects one platform. Paper, Velocity and JDA select their adapter, and `game()` or `menu()` add a matching adapter where one exists. Qavlen manages the matching platform API as `compileOnly`.

| Selector | Library artifact | Use |
| --- | --- | --- |
| `core()` | `qavlen-core` | JVM utilities and scheduling |
| `config()` | `qavlen-config` | File configuration, typed settings, JSON and translations |
| `commands()` | `qavlen-commands` | Cross-platform command definitions and annotations |

Selecting Paper, Velocity or JDA enables command discovery. Java uses javac;
Kotlin uses the KSP version managed by Qavlen. You do not need to add the KSP
plugin yourself. See [Commands](Commands-EN.md#automatic-discovery).

For Paper, `platform("paper", "26.3")` also sets the metadata API version and
enables `plugin.yml` generation. Set the entry point with
`paper { mainClass.set("de.example.ExamplePlugin") }`. The Gradle project name
and version supply the default plugin name and version.

| `network()` | `qavlen-network` | HTTP and JSON clients |
| `storage()` | `qavlen-storage` | Pooled JDBC and migrations |
| `storageSqlite()` | `qavlen-storage-sqlite` | Embedded SQLite, WAL and snapshots |
| `storageMongodb()` | `qavlen-storage-mongodb` | MongoDB collections and transactions |
| `updater()` | `qavlen-updater` | Release checks, downloads and optional Paper staging |
| `processors { commands() }` | `qavlen-commands-processor` | Generate command bindings for Kotlin or Java |
| `platform("paper")` | `qavlen-paper` | Paper and Folia adapter |
| `platform("velocity")` | `qavlen-velocity` | Velocity adapter |
| `platform("jda")` | `qavlen-jda` | JDA adapter |
| `game()` | `qavlen-game-api`, plus `qavlen-game-paper` or `qavlen-game-minestom` | Games, arenas and rounds |
| `menu()` | `qavlen-menu`, plus `qavlen-menu-paper` or `qavlen-menu-minestom` | Menu definitions, sessions and inventory views |

Use `gameApi()` for game definitions without adapter selection, or `module("menu")` with the standalone platform for neutral menus. `module(name, configuration)` supports direct selection using the artifact name without the `qavlen-` prefix. The BOM follows the selected dependency scopes.

Storage also includes optional local caching and Redis-backed caching. Select
`cache()` for an in-process cache and add `redis()` only when cache entries
must be shared between processes.

## Platform quickstarts

Use the settings plugin above and JDK 25. Qavlen manages the Paper and Velocity
APIs, and applies Shadow for Paper. Minestom and JDA applications declare their
own runtime dependencies; application distributions can use `installDist`.

### Paper

```kotlin
plugins {
    java
}

qavlen { platform("paper", "26.3"); modules { config() } }
```

### Velocity

```kotlin
plugins {
    java
}

qavlen { platform("velocity"); modules { commands() } }
```

### Minestom

```kotlin
plugins {
    kotlin("jvm") version "2.4.21"
    application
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
}

qavlen { platform("standalone"); modules { config() } }
application { mainClass.set("example.MainKt") }
```

For Java, apply `java` or `application` and set `mainClass` to the fully qualified Java class name. Qavlen configures Java annotation processing and Kotlin KSP when automatic command discovery is enabled.

For automatic KSP setup, apply Qavlen in settings. The settings plugin supplies the tested KSP version for projects with a `src/*/kotlin` directory, so the project only needs the Kotlin JVM plugin. For custom source directories, set `qavlen.manageKspClasspath=true` in `gradle.properties` to force setup. Set it to `false` to disable setup. If you apply Qavlen only to the project, apply KSP in the Kotlin project's `plugins` block yourself.

## Dependency scopes and BOM

Module selectors add dependencies to `implementation` by default. The `module(name, configuration)` method supports `api`, `implementation`, `compileOnly`, `compileOnlyApi`, `runtimeOnly`, `testImplementation`, `testCompileOnly`, `testRuntimeOnly`, `annotationProcessor`, and `ksp`. `api` and `compileOnlyApi` require `java-library`; `annotationProcessor` requires `java`.

Convenience methods are available for each scope: `api(name)`, `implementation(name)`, `compileOnly(name)`, `compileOnlyApi(name)`, `runtimeOnly(name)`, `testImplementation(name)`, `testCompileOnly(name)`, `testRuntimeOnly(name)`, `annotationProcessor(name)` and `ksp(name)`. The equivalent generic form is `module("config", "implementation")`.

`game(configuration)` selects `game-api` and the matching Paper or Minestom adapter in the same scope. The no-argument `game()` form uses `implementation`.

```kotlin
plugins {
    `java-library`
}

qavlen {
    platform("standalone")
    module("core", "api")
}
```

For every configuration used by selected modules, the plugin adds `qavlen-bom` as a Gradle platform. Module dependencies do not specify individual versions. If you do not use the plugin, import the BOM manually; the JitPack version is the release tag:

```kotlin
dependencies {
    implementation(platform("com.github.QuadrixYT18.Qavlen:qavlen-bom:v0.6.4"))
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-config")
}
```

## Command processors

For Paper, Velocity and JDA, command discovery is enabled by default when
you select the platform and `commands()` module. Qavlen chooses javac or KSP
for the language plugin already in use. Select a processor explicitly only
for a standalone command project or when you disable automatic discovery:

```kotlin
qavlen {
    processors { commandsKsp() } // Kotlin sources
    // processors { commandsJavac() } // Java sources
}
```

They add `qavlen-commands`, add `qavlen-commands-processor` to `ksp` or
`annotationProcessor`, and include the BOM in those configurations. Qavlen does
not apply the Kotlin or Java language plugin.

## Kotlin and Groovy DSL

Kotlin DSL:

```kotlin
plugins {
    kotlin("jvm") version "2.4.21"
}

qavlen {
    platform("standalone")
    modules { commands() }
    // Optional for standalone projects; platform adapters select this automatically.
    processors { commandsKsp() }
}
```

Groovy uses the same plugin ID and settings extension:

```groovy
// settings.gradle
plugins { id 'io.github.quadrixyt18.qavlen' version '0.6.4' }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
}
```

In `build.gradle`:

```groovy
plugins {
    id 'java'
}

qavlen {
    platform 'paper'
    modules { core(); commands() }
}
```

Apply the language plugin for your sources (Java or Kotlin). Qavlen applies
KSP when Kotlin command processing is needed. Selecting Paper also applies and
configures Shadow automatically. Platform APIs are managed as `compileOnly`.

## Shadow and relocation

Selecting `platform("paper")` applies Shadow, relocates Qavlen into a
project-specific package, merges service files and preserves Kotlin metadata.
`assemble` builds the shaded jar and `qavlenVerifyJar` checks it. Turn off the
automatic setup with `qavlen.autoShadow=false` or
`qavlen { autoShadow.set(false) }` if packaging is managed elsewhere. See the
[Paper quickstart](Paper-Quickstart-EN.md#2-configure-the-build).

Keep server APIs on `compileOnly`. Qavlen's Paper setup bundles runtime dependencies, merges service files, preserves Kotlin metadata and relocates Qavlen automatically. The default relocation does not affect the SQLite driver's package or native assets.
## Run a local server

Qavlen registers a Gradle task for Paper, Folia and Velocity. Run `./gradlew runServer`, `runFolia` or `runVelocity` to build the plugin, copy its JAR into the platform's `plugins` directory and start the server. When Shadow is active, Qavlen uses its JAR. The server download comes from PaperMC and is verified with SHA-256.

```kotlin
qavlen {
    platform("paper", "26.3")
    paper { mainClass.set("example.ExamplePlugin") }
    runDirectory.set(layout.projectDirectory.dir("run/local-paper"))
    runJvmArgs.set(listOf("-Xmx2G"))
}
```

The default directories are `run/paper`, `run/folia` and `run/velocity`. After the first Paper start, accept the EULA yourself in `eula.txt`. The downloaded JAR is stored under `build/qavlen/servers`. Use `./gradlew qavlenDownloadServer --refresh` to fetch the latest stable build again. Offline runs can reuse a cached file.

Set `autoRun.set(false)` to disable the run and download tasks. Use `runVersion` to override the version derived from the platform. If only prerelease builds are available, opt in with `runAllowUnstable.set(true)`. The Java version follows `developmentJavaVersion`. The existing `qavlenPaperRun` task remains available for a manually supplied server JAR.
