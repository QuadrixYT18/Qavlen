# Installation

**English** · [Deutsch](Installation.md)

Use JDK 25 and the Gradle wrapper. The repository uses Gradle 9.9.1. The examples below use `0.6.4`. For development builds, use an [isolated local publication](Examples-EN.md#independent-consumers).

## Install with the Gradle plugin

This is the recommended setup for new Gradle projects. Use the manual instructions below only when you cannot use the plugin.

Apply the plugin once in `settings.gradle.kts`:

```kotlin
plugins {
    id("io.github.quadrixyt18.qavlen") version "0.6.4"
}

rootProject.name = "example"
```

In `build.gradle.kts`, apply your language plugin and select the Qavlen features.
The settings plugin automatically applies Qavlen's project plugin, so there is
no second Qavlen plugin line:

```kotlin
plugins {
    java
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }

qavlen {
    platform("standalone")
    modules { config() }
}
```

Gradle obtains the Qavlen plugin from the [Gradle Plugin Portal](https://plugins.gradle.org/plugin/io.github.quadrixyt18.qavlen). It configures dependency repositories, imports the BOM and manages Paper/Velocity `compileOnly` APIs, so `config()` needs no individual library version. Minestom and JDA remain application runtime dependencies. The [Gradle plugin reference](Gradle-Plugin-EN.md#repository-management) describes repository policies and optional overrides.

The same applies to Java or Kotlin projects: settings handles repository setup,
and the project block selects libraries. Java projects can use Groovy Gradle DSL:

```groovy
// settings.gradle
plugins { id 'io.github.quadrixyt18.qavlen' version '0.6.4' }
rootProject.name = 'example'
```

```groovy
// build.gradle
plugins {
    id 'java'
}

java { toolchain.languageVersion = JavaLanguageVersion.of(25) }
qavlen {
    platform 'standalone'
    modules { config() }
}
```

## Manual installation

Qavlen libraries resolve from JitPack under `com.github.QuadrixYT18.Qavlen`. Direct library coordinates use the tag `v0.6.4`. The Gradle plugin's own version uses `0.6.4`.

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
    implementation(platform("com.github.QuadrixYT18.Qavlen:qavlen-bom:v0.6.4"))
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
      <version>v0.6.4</version>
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

## Platform APIs for manual builds

| Project | Declare separately |
| --- | --- |
| Paper or Folia | `paper-api` as `compileOnly`, from Paper's Maven repository |
| Velocity | `velocity-api` as `compileOnly`, from Paper's Maven repository |
| Minestom | Minestom as `implementation` |
| JDA | JDA as `implementation` |
| Standalone JVM | No platform API needed |

With Maven, use `provided` where a server supplies its API. Use the Gradle plugin's [Paper packaging](Paper-Quickstart-EN.md#2-configure-the-build) for shaded plugin JARs. See [Commands](Commands-EN.md) for annotated command setup.
