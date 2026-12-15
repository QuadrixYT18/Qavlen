# Getting Started

Use this guide to run a standalone Java or Kotlin application that reads a YAML file. For a Minecraft server plugin, go directly to the [Paper quickstart](Paper-Quickstart). You need JDK 25 and a Gradle wrapper. If you have Gradle installed, generate the wrapper with `gradle wrapper --gradle-version 9.9.1`.

## 1. Configure Gradle

In `settings.gradle.kts`, name the project and declare the repositories:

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

rootProject.name = "qavlen-config-example"
```

In `build.gradle.kts`, select the configuration module and set the JVM entry point:

```kotlin
plugins {
    kotlin("jvm") version "2.4.21"
    application
    id("io.github.quadrixyt18.qavlen") version "0.5.9"
}

kotlin { jvmToolchain(25) }

qavlen {
    platform("standalone")
    modules { config() }
}

application { mainClass.set("example.MainKt") }
```

## 2. Read a YAML value

Save this as `src/main/kotlin/example/Main.kt`:

```kotlin
package example

import de.quadrixyt.qavlen.config.YamlConfig
import java.nio.file.Path

fun main() {
    val config = YamlConfig.load(Path.of("config.yml"))
    println("Starting " + config.getString("server.name", "lobby"))
}
```

Add `config.yml` in the project directory:

```yaml
server:
  name: test-server
```

Run `.\gradlew.bat run` on Windows or `./gradlew run` on Linux or macOS. The example prints `Starting test-server` and uses `lobby` when `server.name` is missing.

## Java and other setups

For Java, replace the Kotlin plugin declaration with `java`, use `java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }`, and point `application.mainClass` at the class with your `public static void main(String[] args)` method. Use the same `YamlConfig.load(Path.of("config.yml"))` API.

See [Java usage](Java-Usage), [the runnable Kotlin consumer](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/consumer/plugin-smoke), or [manual Maven and Gradle installation](Installation).
