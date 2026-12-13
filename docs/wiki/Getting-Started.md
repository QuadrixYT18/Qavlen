# Getting Started

This guide creates a small JVM application using Qavlen's configuration module. Qavlen 0.5.7 requires Java 25 or newer. The Gradle plugin's first public listing is awaiting Plugin Portal approval. The examples use the upcoming `v0.5.7` library tag, which is not published yet; use `v0.5.6` until the release is available. The Plugin Portal listing is also awaiting its initial approval. Use the manual dependency setup below until the plugin is listed.

## 1. Add the dependency

In `build.gradle.kts`:

```kotlin
repositories {
    mavenCentral()
    maven("https://jitpack.io")
}

dependencies {
    implementation(platform("com.github.QuadrixYT18.Qavlen:qavlen-bom:v0.5.7"))
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-config")
}
```

## 2. Load a configuration

```kotlin
import de.quadrixyt.qavlen.config.YamlConfig
import java.nio.file.Path

fun main() {
    val config = YamlConfig.load(Path.of("config.yml"))
    val serverName = config.getString("server.name", "lobby")
    println("Starting $serverName")
}
```

On the first run, Qavlen creates the YAML file when needed. The fallback value is used when `server.name` is absent.

## 3. Run it

Apply Gradle's `application` plugin and set the main class, then run `./gradlew run`. For Kotlin, use the `main` function's generated class name (for example `example.MainKt`); for Java, use the fully qualified class name.

## Choose a platform

For Paper or Velocity, add the platform API as `compileOnly` and the matching Qavlen adapter. For Minestom or JDA applications, add that API as `implementation`. Qavlen does not supply these platform APIs. See [Installation](Installation), then follow the relevant [platform guide](Home#platforms).

Kotlin annotated commands need the Kotlin JVM and KSP plugins, with `commandsKsp()` selected in the Qavlen plugin. Java annotated commands use `java` and `commandsJavac()`. See [Annotations](Annotations) for a complete command example.

The Gradle plugin uses ID `io.github.quadrixyt18.qavlen`. Confirm the ID and version are listed in the Gradle Plugin Portal before using its plugin DSL; the [Gradle Plugin guide](Gradle-Plugin) documents its configuration.
