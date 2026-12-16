# Getting Started

**English** · [Deutsch am Ende der Seite](#deutsch)

Use this guide to run a standalone Java or Kotlin application that reads a YAML file. For a Minecraft server plugin, go directly to the [Paper quickstart](Paper-Quickstart.md). You need JDK 25 and a Gradle wrapper. If you have Gradle installed, generate the wrapper with `gradle wrapper --gradle-version 9.9.1`.

## 1. Configure Gradle

In `settings.gradle.kts`, apply Qavlen so it configures repositories:

```kotlin
plugins { id("io.github.quadrixyt18.qavlen") version "0.6.2" }
rootProject.name = "qavlen-config-example"
```

In `build.gradle.kts`, select the configuration module and set the JVM entry point:

```kotlin
plugins {
    kotlin("jvm") version "2.4.21"
    application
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

## Java version

The settings plugin applies Qavlen to the project automatically. A Java project
needs only its Java and application plugins in `build.gradle`; the Qavlen
extension is already available:

```groovy
// settings.gradle
plugins {
    id 'io.github.quadrixyt18.qavlen' version '0.6.2'
}
rootProject.name = 'qavlen-config-example'
```

```groovy
// build.gradle
plugins {
    id 'java'
    id 'application'
}

java { toolchain.languageVersion = JavaLanguageVersion.of(25) }
qavlen {
    platform 'standalone'
    modules { config() }
}
application { mainClass = 'example.Main' }
```

Save as `src/main/java/example/Main.java`:

```java
package example;

import de.quadrixyt.qavlen.config.YamlConfig;
import java.nio.file.Path;

public final class Main {
    public static void main(String[] args) {
        var config = YamlConfig.load(Path.of("config.yml"));
        System.out.println("Starting " + config.getString("server.name", "lobby"));
    }
}
```

Run `gradlew run` on Windows or `./gradlew run` on Linux and macOS. For Kotlin, use the Kotlin Gradle DSL and the earlier `Main.kt` example.

See [Java usage](Java-Usage.md), [the runnable Kotlin consumer](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/consumer/plugin-smoke), or [manual Maven and Gradle installation](Installation.md#manual-installation).

## Deutsch

Diese Anleitung startet eine kleine Java- oder Kotlin-Anwendung, die einen Wert
aus YAML liest. Für ein Paper-Plugin nutze den [Paper-Schnellstart](Paper-Quickstart.md).
Du brauchst JDK 25 und den Gradle-Wrapper. Wende Qavlen einmal in
`settings.gradle.kts` an; das Plugin stellt die `qavlen {}`-Konfiguration im
Projekt automatisch bereit.

Wähle im Build `platform("standalone")` und `modules { config() }`. Danach liest
`YamlConfig.load(Path.of("config.yml"))` die Datei. Fehlt `server.name`, greift
der angegebene Standardwert. Der Java- und Kotlin-Code steht oben; für Java
kannst du Groovy-Gradle-Syntax verwenden.
