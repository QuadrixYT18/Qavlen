# Gradle Plugin

The public plugin uses the ID `de.quadrixyt.qavlen`. It adds selected published Qavlen dependencies to the project's `implementation` configuration. It does not add Paper, Velocity, JDA, or Minestom server APIs to the application runtime; the host project must declare the API it compiles against.

The plugin itself resolves from the Gradle Plugin Portal. Qavlen libraries and the BOM currently resolve from JitPack, so add JitPack to the repositories used by the project. If settings define their own repository lists, configure both resolution paths. When settings enforce `FAIL_ON_PROJECT_REPOS`, put JitPack under dependency resolution instead of the project build file:

```kotlin
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        maven("https://jitpack.io")
    }
}
```

## Kotlin DSL

```kotlin
plugins {
    id("org.jetbrains.kotlin.jvm") version "2.4.21"
    id("com.google.devtools.ksp") version "2.3.14"
    id("com.gradleup.shadow") version "9.6.1"
    application
    id("de.quadrixyt.qavlen") version "0.5.5"
}

qavlen {
    version.set("0.5.5")
    projectVersion.set("1.0.0") // version written to plugin metadata
    platform("minestom")
    modules {
        core()
        commands()
        game()
    }
    processors { commandsKsp() }
    shadow { relocate("de.quadrixyt.qavlen.internal", "example.plugin.internal.qavlen") }
}
```

```kotlin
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
```

`platform` accepts `paper`, `velocity`, `minestom`, `jda`, and `standalone`. Selecting `game()` adds `qavlen-game-api` and, for Paper or Minestom, the matching game adapter. Selecting `game()` without a server platform adds only the shared API. Selecting Minestom does not add its server API: declare the API yourself as shown above. The Paper game adapter uses Paper's global, region, and entity schedulers; on Folia, dynamic world loading and unloading are unavailable, so game worlds must be preloaded. `projectVersion` is the version written to mod/plugin metadata; `version` selects the Qavlen library release.

Every selected Qavlen module is version-aligned through `qavlen-bom`. The plugin does not change the Java toolchain of the consuming project. Its optional local run tasks use Java 25 by default; set `developmentJavaVersion.set(21)` (or the version your server needs) in `qavlen { }` to change only those launch tasks. `commandsKsp()` puts the Qavlen command processor on the `ksp` configuration; apply the KSP plugin in a Kotlin project to run it. `commandsJavac()` uses `annotationProcessor` for Java sources. `shadow { relocate(from, to) }` configures the `shadowJar` task when the Shadow plugin is applied.

Available module selectors are `core`, `config`, `language`, `commands`, `commandsProcessor`, `serialization`, `storage`, `cache`, `redis`, `network`, `scheduler`, `updater`, `brigadier`, and `game`. Use `module("game-api")`, `module("game-paper")`, or `module("game-minestom")` for individual artifacts. Modules can be assigned to `api`, `implementation`, `compileOnly`, `compileOnlyApi`, `runtimeOnly`, `testImplementation`, `testCompileOnly`, `testRuntimeOnly`, `annotationProcessor`, or `ksp`; for example `modules { compileOnly("paper") }`. A platform selection adds its Qavlen integration dependency and the matching game adapter when `game()` is selected.

## Groovy DSL

```groovy
plugins {
    id 'java'
    id 'de.quadrixyt.qavlen' version '0.5.5'
}

repositories {
    mavenCentral()
    maven { url = 'https://jitpack.io' }
    maven { url = 'https://repo.papermc.io/repository/maven-public/' }
}

dependencies {
    compileOnly 'io.papermc.paper:paper-api:26.3.build.256-stable'
}

qavlen {
    version.set('0.5.5')
    platform 'paper'
    modules {
        core()
        game()
    }
}
```

Both `processors { commandsKsp() }` and `processors { commandsJavac() }` are available in Groovy projects. Apply `com.google.devtools.ksp` in a Kotlin project before selecting `commandsKsp()`; Java projects apply the Gradle `java` plugin to use `commandsJavac()`. `qavlenCheck` and `qavlenDoctor` report a missing processing plugin instead of silently leaving a processor dependency unused.

## Tasks

- `qavlenInfo` prints the selected version, platform, and modules.
- `qavlenCheck` fails when the version is missing or no Qavlen module has been selected.
- `qavlenPaperRun` starts `run/paper/server.jar` with `developmentJavaVersion` (25 by default); set `paperServerJar`, `paperServerDirectory`, `paperServerArguments`, or `developmentJavaVersion` in `qavlen { }` to change those defaults.
- `qavlenMinestomRun` is registered when the Gradle `application` plugin is present; set `qavlen.minestomMainClass` to the server entry point.
- `qavlenGenerateMetadata` writes `plugin.yml` when `paper.generateMetadata` is true; configure `paper.mainClass`, `paper.apiVersion`, and `projectVersion`. The generated file is automatically included in `processResources`.
- `qavlenGenerateVelocityMetadata` writes `velocity-plugin.json` when `velocity.generateMetadata` is true; configure `velocity.id`, `velocity.name`, `velocity.mainClass`, and optional `description`, `url`, `authors`, required `dependencies`, `optionalDependencies`, and `provides`. Dependency entries are emitted in Velocity's metadata object format. The file is included in `processResources`.
- `qavlenVerifyJar` builds and checks the JAR (or `shadowJar` when Shadow is applied) for accidentally bundled platform APIs and required Paper/Velocity metadata.

The Paper task runs a server JAR you provide; it does not download one. Keep the server files in the configured run directory so they stay separate from the plugin JAR. `qavlenCheck` and `qavlenDoctor` validate platform/adapter combinations, while `qavlenDependencies` lists every selected module and dependency scope.

Paper metadata also accepts `description`, `authors`, `website`, `prefix`, `load` (`STARTUP` or `POSTWORLD`), `dependencies`, `softDependencies`, `loadBefore`, `provides`, `libraries`, `foliaSupported`, and `apiVersion`. For example:

```kotlin
qavlen {
    platform("paper")
    paper {
        name.set("Example")
        mainClass.set("example.Plugin")
        apiVersion.set("26.3")
        authors.add("Andre")
        dependencies.add("LuckPerms")
        softDependencies.add("PlaceholderAPI")
        generateMetadata.set(true)
    }
}
```

The generator validates plugin IDs, the Paper plugin name and main class, and enum values, then quotes YAML strings including metadata supplied by user properties. It generates the conventional top-level plugin fields; declare commands and permissions in a checked-in `plugin.yml` when those nested sections are needed.

Velocity metadata supports the platform's `id`, `name`, `version`, `main`, `dependencies`, `description`, `url`, and `authors` fields:

```kotlin
qavlen {
    platform("velocity")
    velocity {
        id.set("example")
        name.set("Example")
        description.set("An example Velocity plugin")
        url.set("https://example.org")
        authors.add("Andre")
        mainClass.set("example.Plugin")
        dependencies.add("luckperms")
        optionalDependencies.add("placeholderapi")
        provides.add("example-alias")
        generateMetadata.set(true)
    }
}
```

## BOM

Use the platform independently from the plugin when only version alignment is needed:

```kotlin
dependencies {
    implementation(platform("com.github.QuadrixYT18.Qavlen:qavlen-bom:0.5.5"))
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-game-api")
}
```

The release workflow publishes the plugin marker to the Gradle Plugin Portal after the release build passes. The repository must have the publisher credentials `GRADLE_PUBLISH_KEY` and `GRADLE_PUBLISH_SECRET` configured as GitHub Actions secrets. JitPack publishes the library and BOM artifacts separately.
