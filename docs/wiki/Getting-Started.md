# Erste Schritte

**Deutsch** · [English](Getting-Started-EN.md)

Dieses Beispiel liest eine YAML-Datei in einer eigenständigen Anwendung. Für Minecraft-Plugins nutze den [Paper-Schnellstart](Paper-Quickstart.md). Du benötigst JDK 25 und den Gradle Wrapper. Falls nötig, erstelle ihn mit `gradle wrapper --gradle-version 9.9.1`.

## 1. Gradle konfigurieren

Wende Qavlen in den Settings an und wähle im Projekt `config()`. Das Sprachplugin stellt die Kompilierung bereit. Qavlen ergänzt Repositories und die BOM.

```kotlin
plugins { id("io.github.quadrixyt18.qavlen") version "0.6.5" }
rootProject.name = "qavlen-config-example"
```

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

## 2. YAML-Wert lesen

Speichere die Kotlin-Datei unter `src/main/kotlin/example/Main.kt` und die Konfiguration als `config.yml` im Projektverzeichnis. Starte unter Windows mit `.\gradlew.bat run`, unter Linux und macOS mit `./gradlew run`. Das Beispiel gibt den Servernamen aus und verwendet bei fehlendem Wert `lobby`.

```kotlin
package example

import de.quadrixyt.qavlen.config.YamlConfig
import java.nio.file.Path

fun main() {
    val config = YamlConfig.load(Path.of("config.yml"))
    println("Starting " + config.getString("server.name", "lobby"))
}
```

```yaml
server:
  name: test-server
```

## Java-Version

Für Java verwende das Java- und Anwendungsplugin. Speichere die Klasse unter `src/main/java/example/Main.java` und setze sie als Hauptklasse. Starte sie ebenfalls mit der Aufgabe `run`.

```groovy
// settings.gradle
plugins {
    id 'io.github.quadrixyt18.qavlen' version '0.6.5'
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
