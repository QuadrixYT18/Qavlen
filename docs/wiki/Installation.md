# Installation

Use JDK 25 and the Gradle wrapper. The repository uses Gradle 9.9.1. The examples below use `0.6.2`. For development builds, use an [isolated local publication](Examples.md#independent-consumers).

## Install with the Gradle plugin

This is the recommended setup for new Gradle projects. Use the manual instructions below only when you cannot use the plugin.

In `settings.gradle.kts`, apply the plugin at settings level:

```kotlin
plugins {
    id("io.github.quadrixyt18.qavlen") version "0.6.2"
}

rootProject.name = "example"
```

In `build.gradle.kts`, apply it again to select the libraries your project uses:

```kotlin
plugins {
    java
    id("io.github.quadrixyt18.qavlen")
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }

qavlen {
    platform("standalone")
    modules { config() }
}
```

Gradle obtains the Qavlen plugin from the [Gradle Plugin Portal](https://plugins.gradle.org/plugin/io.github.quadrixyt18.qavlen). The plugin configures dependency repositories and imports the BOM, so `config()` needs no individual library version. Add your platform API where required. The [Gradle plugin reference](Gradle-Plugin.md#repository-management) describes central settings, repository precedence, custom mirrors and disabling automation.

## Manual installation

Qavlen libraries resolve from JitPack under `com.github.QuadrixYT18.Qavlen`. Direct library coordinates use the tag `v0.6.2`. The Gradle plugin's own version uses `0.6.2`.

### Gradle

Add JitPack to the effective dependency repositories, normally in `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        maven("https://jitpack.io") {
            content { includeGroup("com.github.QuadrixYT18.Qavlen") }
        }
    }
}
```

Then select libraries in `build.gradle.kts`:

```kotlin
dependencies {
    implementation(platform("com.github.QuadrixYT18.Qavlen:qavlen-bom:v0.6.2"))
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-config")
}
```

### Maven

Add JitPack and import the BOM through dependency management:

```xml
<repositories>
  <repository>
    <id>jitpack.io</id>
    <url>https://jitpack.io</url>
  </repository>
</repositories>
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>com.github.QuadrixYT18.Qavlen</groupId>
      <artifactId>qavlen-bom</artifactId>
      <version>v0.6.2</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>
<dependencies>
  <dependency>
    <groupId>com.github.QuadrixYT18.Qavlen</groupId>
    <artifactId>qavlen-config</artifactId>
  </dependency>
</dependencies>
```

## Platform APIs

| Project | Declare separately |
| --- | --- |
| Paper or Folia | `paper-api` as `compileOnly`, from Paper's Maven repository |
| Velocity | `velocity-api` as `compileOnly`, from Paper's Maven repository |
| Minestom | Minestom as `implementation` |
| JDA | JDA as `implementation` |
| Standalone JVM | No platform API needed |

With Maven, use `provided` where a server supplies its API. Use [Shadow](Paper-Quickstart.md#2-configure-the-build) to bundle the runtime libraries inside a Paper or Velocity plugin. See [Annotations](Annotations.md) for Kotlin KSP and Java annotation processing.
