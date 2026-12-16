---
description: Add Qavlen to a Gradle or Maven project, with or without the Gradle plugin.
icon: screwdriver-wrench
---

# Setting up

This page shows how to add Qavlen to your own project. There are **two ways**. Pick one, then pick your build file in the tabs.

|                                  | Option A: Gradle plugin                       | Option B: without the plugin         |
| -------------------------------- | --------------------------------------------- | ------------------------------------ |
| Build tool                       | Gradle (`build.gradle.kts` or `build.gradle`) | Gradle or Maven (`pom.xml`)          |
| Effort                           | Very low: a few lines                         | More: you wire everything yourself   |
| Repositories, BOM, platform API  | Added for you                                 | You add them                         |
| Command processing (annotations) | Automatic                                     | You add the processor                |
| `plugin.yml` and Shadow jar      | Generated for you                             | You provide and build them           |
| Best for                         | New projects (**recommended**)                | Existing builds, Maven, full control |

Current version: **0.6.5** · You need **JDK 25**.

## Option A: with the Gradle plugin

Apply the plugin **once** in the settings file. It adds the repositories, imports the BOM, adds the platform API and the matching menu and game adapters, and sets up command processing, `plugin.yml` and Shadow packaging.

{% tabs %}
{% tab title="build.gradle.kts" %}
`settings.gradle.kts`

```kotlin
plugins {
    id("io.github.quadrixyt18.qavlen") version "0.6.5"
}

rootProject.name = "my-project"
```

`build.gradle.kts`

```kotlin
plugins {
    java
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }

qavlen {
    platform("paper", "26.3")   // [PLATFORM]
    modules {
        config()               // [MODULE]
        commands()
    }
}
```
{% endtab %}

{% tab title="build.gradle" %}
`settings.gradle`

```groovy
plugins { id 'io.github.quadrixyt18.qavlen' version '0.6.5' }
rootProject.name = 'my-project'
```

`build.gradle`

```groovy
plugins {
    id 'java'
}

java { toolchain.languageVersion = JavaLanguageVersion.of(25) }

qavlen {
    platform 'paper', '26.3'   // [PLATFORM]
    modules {
        config()               // [MODULE]
        commands()
    }
}
```
{% endtab %}
{% endtabs %}

That is all. Run `./gradlew assemble` and deploy the `-all.jar`.

Where `[PLATFORM]` is any of the following:

| Platform       | Gradle                   | Details                                  |
| -------------- | ------------------------ | ---------------------------------------- |
| Paper          | `platform("paper")`      | [Paper and Folia](../platforms/paper.md) |
| Folia          | `platform("folia")`      | Same adapter as Paper                    |
| Velocity       | `platform("velocity")`   | [Velocity](../platforms/velocity.md)     |
| Minestom       | `platform("minestom")`   | [Minestom](../platforms/minestom.md)     |
| JDA            | `platform("jda")`        | [JDA](../platforms/jda.md)               |
| Standalone JVM | `platform("standalone")` | Plain JVM application                    |

And `[MODULE]` is any of the following (see the [module overview](modules.md)):

| Gradle                | What it does                                                             |
| --------------------- | ------------------------------------------------------------------------ |
| `core()`              | Utilities, services, tasks                                               |
| `config()`            | Config files, translations, JSON                                         |
| `commands()`          | Commands and annotations                                                 |
| `storage("mariadb")`  | JDBC and migrations (`postgresql`, `sqlite`, `h2`, `none` also possible) |
| `storageSqlite()`     | Embedded SQLite                                                          |
| `storageMongodb()`    | MongoDB                                                                  |
| `cache()` / `redis()` | Local cache / Redis cache                                                |
| `network()`           | HTTP/JSON client                                                         |
| `updater()`           | Update checks and Paper auto updates                                     |
| `menu()`              | Inventory menus                                                          |
| `game()`              | Games and arenas                                                         |

For Kotlin, replace `java` with `kotlin("jvm") version "2.4.21"` (Groovy: `id 'org.jetbrains.kotlin.jvm' version '2.4.21'`). You do **not** add a KSP plugin; Qavlen applies its tested version for you.

### Useful options

| Goal                                         | Setting                                                                                        |
| -------------------------------------------- | ---------------------------------------------------------------------------------------------- |
| Use your own Maven mirror                    | `qavlenRepositories { libraryRepository.set("https://maven.example.org/qavlen") }` in settings |
| Manage repositories yourself                 | `qavlen.manageRepositories=false` in `gradle.properties`                                       |
| Package the jar yourself                     | `qavlen { autoShadow.set(false) }`                                                             |
| Different Paper API build                    | `platformApi.set("io.papermc.paper:paper-api:YOUR_VERSION")` before `platform(...)`            |
| Turn off automatic command discovery         | `automaticDiscovery.set(false)` before `platform(...)`                                         |
| Dependency scope other than `implementation` | `module("core", "api")` (needs `java-library`)                                                 |

### Useful tasks

| Task                                               | What it does                     |
| -------------------------------------------------- | -------------------------------- |
| `./gradlew assemble`                               | Builds the (shaded) plugin jar   |
| `./gradlew qavlenCheck`                            | Checks your Qavlen configuration |
| `./gradlew qavlenVerifyJar`                        | Inspects the built jar           |
| `./gradlew runServer` / `runFolia` / `runVelocity` | Starts a local server or proxy   |

## Option B: without the Gradle plugin

You import the **BOM** and declare the modules as normal dependencies. All Qavlen artifacts come from **JitPack** under the group `com.github.QuadrixYT18.Qavlen`. The BOM carries the version (`v0.6.5`, the JitPack tag), so the modules themselves need no version.

{% tabs %}
{% tab title="build.gradle.kts" %}
`settings.gradle.kts`

```kotlin
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        maven("https://jitpack.io") {
            content { includeGroup("com.github.QuadrixYT18.Qavlen") }
        }
        maven("https://repo.papermc.io/repository/maven-public/") // Paper / Velocity
    }
}
```

`build.gradle.kts`

```kotlin
plugins {
    java
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }

dependencies {
    implementation(platform("com.github.QuadrixYT18.Qavlen:qavlen-bom:v0.6.5"))

    // [PLATFORM] and [MODULE]: artifact names without a version
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-paper")
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-config")
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-commands")

    // Platform API: the server provides it at runtime
    compileOnly("io.papermc.paper:paper-api:26.3.build.256-stable")

    // Command annotations (Java). Never as implementation.
    annotationProcessor("com.github.QuadrixYT18.Qavlen:qavlen-commands-processor:v0.6.5")
}
```
{% endtab %}

{% tab title="build.gradle" %}
`settings.gradle`

```groovy
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        maven {
            url 'https://jitpack.io'
            content { includeGroup 'com.github.QuadrixYT18.Qavlen' }
        }
        maven { url 'https://repo.papermc.io/repository/maven-public/' } // Paper / Velocity
    }
}
```

`build.gradle`

```groovy
plugins {
    id 'java'
}

java { toolchain.languageVersion = JavaLanguageVersion.of(25) }

dependencies {
    implementation platform('com.github.QuadrixYT18.Qavlen:qavlen-bom:v0.6.5')

    // [PLATFORM] and [MODULE]: artifact names without a version
    implementation 'com.github.QuadrixYT18.Qavlen:qavlen-paper'
    implementation 'com.github.QuadrixYT18.Qavlen:qavlen-config'
    implementation 'com.github.QuadrixYT18.Qavlen:qavlen-commands'

    // Platform API: the server provides it at runtime
    compileOnly 'io.papermc.paper:paper-api:26.3.build.256-stable'

    // Command annotations (Java). Never as implementation.
    annotationProcessor 'com.github.QuadrixYT18.Qavlen:qavlen-commands-processor:v0.6.5'
}
```
{% endtab %}

{% tab title="pom.xml" %}
```xml
<properties>
  <maven.compiler.release>25</maven.compiler.release>
</properties>

<repositories>
  <repository>
    <id>jitpack.io</id>
    <url>https://jitpack.io</url>
  </repository>
  <!-- Only for Paper / Velocity -->
  <repository>
    <id>papermc</id>
    <url>https://repo.papermc.io/repository/maven-public/</url>
  </repository>
</repositories>

<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>com.github.QuadrixYT18.Qavlen</groupId>
      <artifactId>qavlen-bom</artifactId>
      <version>v0.6.5</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>

<dependencies>
  <!-- [PLATFORM] and [MODULE]: no version needed, the BOM provides it -->
  <dependency>
    <groupId>com.github.QuadrixYT18.Qavlen</groupId>
    <artifactId>qavlen-paper</artifactId>
  </dependency>
  <dependency>
    <groupId>com.github.QuadrixYT18.Qavlen</groupId>
    <artifactId>qavlen-config</artifactId>
  </dependency>
  <dependency>
    <groupId>com.github.QuadrixYT18.Qavlen</groupId>
    <artifactId>qavlen-commands</artifactId>
  </dependency>

  <!-- Platform API: the server provides it at runtime -->
  <dependency>
    <groupId>io.papermc.paper</groupId>
    <artifactId>paper-api</artifactId>
    <version>26.3.build.256-stable</version>
    <scope>provided</scope>
  </dependency>
</dependencies>

<build>
  <plugins>
    <!-- Command annotations (Java). Never as a normal dependency. -->
    <plugin>
      <groupId>org.apache.maven.plugins</groupId>
      <artifactId>maven-compiler-plugin</artifactId>
      <configuration>
        <annotationProcessorPaths>
          <path>
            <groupId>com.github.QuadrixYT18.Qavlen</groupId>
            <artifactId>qavlen-commands-processor</artifactId>
            <version>v0.6.5</version>
          </path>
        </annotationProcessorPaths>
      </configuration>
    </plugin>
  </plugins>
</build>
```
{% endtab %}
{% endtabs %}

### What you do yourself without the plugin

| Task                        | What to do                                                                                                                                                                        |
| --------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Platform API                | Paper and Velocity: `compileOnly` / Maven `provided`. Minestom and JDA: normal dependency. See the table below.                                                                   |
| Menu and game adapters      | Add the adapter for your platform yourself: `qavlen-menu-paper`, `qavlen-menu-minestom`, `qavlen-game-paper`, `qavlen-game-minestom`.                                             |
| Database drivers            | Add the JDBC driver (for example MariaDB or PostgreSQL) yourself.                                                                                                                 |
| `plugin.yml`                | Write it in `src/main/resources`.                                                                                                                                                 |
| Packaging                   | Bundle Qavlen into your jar (Shadow for Gradle, Maven Shade for Maven), relocate it and deploy that jar.                                                                          |
| Command processing (Kotlin) | The processor runs with KSP, which is set up with Gradle (`ksp("...qavlen-commands-processor:v0.6.5")`). With Maven, [register commands in code](../modules/commands.md) instead. |

### Platform APIs

| Platform      | Maven coordinates                                  | Scope                      |
| ------------- | -------------------------------------------------- | -------------------------- |
| Paper / Folia | `io.papermc.paper:paper-api:26.3.build.256-stable` | `compileOnly` / `provided` |
| Velocity      | `com.velocitypowered:velocity-api:4.3.1`           | `compileOnly` / `provided` |
| Minestom      | `net.minestom:minestom:2026.12.07b-26.3`           | `implementation` / compile |
| JDA           | `net.dv8tion:JDA:6.7.0`                            | `implementation` / compile |

With the plugin (Option A) Paper and Velocity are added for you. Minestom and JDA you always declare yourself.

## Example

A minimal Paper plugin using Qavlen, valid for both options:

{% tabs %}
{% tab title="Java" %}
```java
public final class MyPlugin extends QavlenPaperPlugin {
}

@Command(name = "hello")
public final class HelloCommand {

    @Execute
    public void hello(CommandSource source) {
        source.sendMessage("Hello!");
    }
}
```
{% endtab %}

{% tab title="Kotlin" %}
```kotlin
class MyPlugin : QavlenPaperPlugin()

@Command("hello")
class HelloCommand {

    @Execute
    fun hello(source: CommandSource) {
        source.sendMessage("Hello!")
    }
}
```
{% endtab %}
{% endtabs %}

Next: [Quickstart: Paper plugin](quickstart.md) for a complete walkthrough, or the [module overview](modules.md).

## Common problems

| Symptom                                 | Likely cause                                                                    |
| --------------------------------------- | ------------------------------------------------------------------------------- |
| `UnsupportedClassVersionError`          | Use JDK 25 for build and run                                                    |
| `Unresolved reference: org.bukkit...`   | Add `paper-api` as `compileOnly` / `provided`                                   |
| Command bindings missing                | The processor is not set up (Option B) or automatic discovery is off (Option A) |
| `NoClassDefFoundError` after deployment | Deploy the shaded `-all.jar`, not the thin jar                                  |
| Dependency `qavlen-...` not found       | JitPack repository missing, or the BOM tag has no `v` in front (`v0.6.5`)       |
