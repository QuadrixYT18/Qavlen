---
icon: screwdriver-wrench
---

# Setting up

This page describes how to add Qavlen to your own project, using Gradle or Maven. Pick your build file in the tabs below.

{% hint style="success" %}
**Recommendation:** use the Gradle plugin (`build.gradle.kts` or `build.gradle`). It sets up repositories, the BOM, the platform API, command processing, `plugin.yml` and Shadow packaging for you. With Maven you do these steps yourself.
{% endhint %}

## Adding Qavlen to your project

Current version: **0.6.3** · You need **JDK 25**.

{% tabs %}
{% tab title="pom.xml" %}
There is no Qavlen Maven plugin. You import the **BOM** and declare the modules you want. All artifacts come from **JitPack**.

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
      <version>v0.6.3</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>

<dependencies>
  <!-- Add your specific platform module here -->
  <dependency>
    <groupId>com.github.QuadrixYT18.Qavlen</groupId>
    <artifactId>qavlen-[PLATFORM]</artifactId>
  </dependency>

  <!-- Add the modules you need -->
  <dependency>
    <groupId>com.github.QuadrixYT18.Qavlen</groupId>
    <artifactId>qavlen-[MODULE]</artifactId>
  </dependency>
</dependencies>
```

The module artifacts take their version from the BOM, so only the BOM carries `v0.6.3` (the JitPack tag).
{% endtab %}

{% tab title="build.gradle" %}
Apply the plugin **once** in `settings.gradle`:

```groovy
plugins { id 'io.github.quadrixyt18.qavlen' version '0.6.3' }
rootProject.name = 'my-project'
```

Then select a platform and modules in `build.gradle`:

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

{% tab title="build.gradle.kts" %}
Apply the plugin **once** in `settings.gradle.kts`:

```kotlin
plugins {
    id("io.github.quadrixyt18.qavlen") version "0.6.3"
}

rootProject.name = "my-project"
```

Then select a platform and modules in `build.gradle.kts`:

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
{% endtabs %}

Where `[PLATFORM]` is any of the following:

| Platform | Gradle | Maven artifact | Details |
| --- | --- | --- | --- |
| Paper | `platform("paper")` | `qavlen-paper` | [Paper and Folia](paper.md) |
| Folia | `platform("folia")` | `qavlen-paper` | Same adapter as Paper |
| Velocity | `platform("velocity")` | `qavlen-velocity` | [Velocity](velocity.md) |
| Minestom | `platform("minestom")` | `qavlen-menu-minestom` / `qavlen-game-minestom` | [Minestom](minestom.md) |
| JDA | `platform("jda")` | `qavlen-jda` | [JDA](jda.md) |
| Standalone JVM | `platform("standalone")` | none | Plain JVM application |

And `[MODULE]` is any of the following (details on the [module overview](modules.md)):

| Gradle | Maven artifact | What it does |
| --- | --- | --- |
| `core()` | `qavlen-core` | Utilities, services, tasks |
| `config()` | `qavlen-config` | Config files, translations, JSON |
| `commands()` | `qavlen-commands` | Commands and annotations |
| `storage("mariadb")` | `qavlen-storage` | JDBC and migrations |
| `storageSqlite()` | `qavlen-storage-sqlite` | Embedded SQLite |
| `storageMongodb()` | `qavlen-storage-mongodb` | MongoDB |
| `cache()` | `qavlen-cache` | Local cache |
| `redis()` | `qavlen-cache-redis` | Redis cache |
| `network()` | `qavlen-network` | HTTP/JSON client |
| `updater()` | `qavlen-updater` | Update checks |
| `menu()` | `qavlen-menu` (+ adapter) | Inventory menus |
| `game()` | `qavlen-game-api` (+ adapter) | Games and arenas |

{% hint style="info" %}
With Gradle the **adapters** for menus and games (`qavlen-menu-paper`, `qavlen-game-minestom`, ...) are picked **automatically** from your platform. In Maven you add the matching adapter yourself.
{% endhint %}

## Platform APIs

Qavlen does not bundle server APIs. Gradle adds Paper and Velocity as `compileOnly` for you. In Maven, or for Minestom and JDA, you declare them yourself:

{% tabs %}
{% tab title="pom.xml" %}
```xml
<!-- Paper / Folia -->
<dependency>
  <groupId>io.papermc.paper</groupId>
  <artifactId>paper-api</artifactId>
  <version>26.3.build.256-stable</version>
  <scope>provided</scope>
</dependency>

<!-- Velocity -->
<dependency>
  <groupId>com.velocitypowered</groupId>
  <artifactId>velocity-api</artifactId>
  <version>4.3.1</version>
  <scope>provided</scope>
</dependency>

<!-- Minestom / JDA: normal compile scope -->
<dependency>
  <groupId>net.minestom</groupId>
  <artifactId>minestom</artifactId>
  <version>2026.12.07b-26.3</version>
</dependency>
<dependency>
  <groupId>net.dv8tion</groupId>
  <artifactId>JDA</artifactId>
  <version>6.7.0</version>
</dependency>
```
{% endtab %}

{% tab title="build.gradle" %}
```groovy
dependencies {
    // Paper and Velocity are added by Qavlen as compileOnly.
    // Minestom and JDA you declare yourself:
    implementation 'net.minestom:minestom:2026.12.07b-26.3'
    implementation 'net.dv8tion:JDA:6.7.0'
}
```
{% endtab %}

{% tab title="build.gradle.kts" %}
```kotlin
dependencies {
    // Paper and Velocity are added by Qavlen as compileOnly.
    // Minestom and JDA you declare yourself:
    implementation("net.minestom:minestom:2026.12.07b-26.3")
    implementation("net.dv8tion:JDA:6.7.0")
}
```
{% endtab %}
{% endtabs %}

## Optional: Kotlin and command processing

Commands use annotations that are checked at build time. With the Gradle plugin this is automatic (javac for Java, Qavlen's managed KSP for Kotlin), and you **do not add a KSP plugin yourself**.

{% tabs %}
{% tab title="pom.xml" %}
For Java, add the processor to the compiler plugin. Never as a normal dependency.

```xml
<plugin>
  <groupId>org.apache.maven.plugins</groupId>
  <artifactId>maven-compiler-plugin</artifactId>
  <configuration>
    <annotationProcessorPaths>
      <path>
        <groupId>com.github.QuadrixYT18.Qavlen</groupId>
        <artifactId>qavlen-commands-processor</artifactId>
        <version>v0.6.3</version>
      </path>
    </annotationProcessorPaths>
  </configuration>
</plugin>
```
{% endtab %}

{% tab title="build.gradle" %}
```groovy
plugins {
    id 'org.jetbrains.kotlin.jvm' version '2.4.21' // instead of 'java', for Kotlin
}
```
{% endtab %}

{% tab title="build.gradle.kts" %}
```kotlin
plugins {
    kotlin("jvm") version "2.4.21" // instead of java, for Kotlin
}
```
{% endtab %}
{% endtabs %}

## Example

A minimal Paper plugin using Qavlen:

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

## Useful options (Gradle)

| Goal | Setting |
| --- | --- |
| Use your own Maven mirror | `qavlenRepositories { libraryRepository.set("https://maven.example.org/qavlen") }` in settings |
| Manage repositories yourself | `qavlen.manageRepositories=false` in `gradle.properties` |
| Package the jar yourself | `qavlen { autoShadow.set(false) }` |
| Different Paper API build | `platformApi.set("io.papermc.paper:paper-api:YOUR_VERSION")` before `platform(...)` |
| Turn off automatic command discovery | `automaticDiscovery.set(false)` before `platform(...)` |

## Useful tasks

| Task | What it does |
| --- | --- |
| `./gradlew assemble` | Builds the (shaded) plugin jar |
| `./gradlew qavlenCheck` | Checks your Qavlen configuration |
| `./gradlew qavlenVerifyJar` | Inspects the built jar |
| `./gradlew runServer` / `runFolia` / `runVelocity` | Starts a local server or proxy |

## Common problems

| Symptom | Likely cause |
| --- | --- |
| `UnsupportedClassVersionError` | Use JDK 25 for build and run |
| `Unresolved reference: org.bukkit...` | Add `paper-api` as `compileOnly` / `provided` |
| Command bindings missing | The processor is not set up, see above |
| `NoClassDefFoundError` after deployment | Deploy the shaded `-all.jar`, not the thin jar |
