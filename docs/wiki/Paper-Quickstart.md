# Build your first Paper plugin with Qavlen

**English** · [Deutsch am Ende der Seite](#deutsch)

This example uses Java 25, Paper 26.3 build 256, and Qavlen 0.6.2. It builds a deployable plugin that loads a YAML config and writes a message to the server log. Use your existing Gradle wrapper or create one with `gradle wrapper --gradle-version 9.9.1` if Gradle is installed.

## 1. Apply Qavlen in settings

Create `settings.gradle.kts`. Qavlen configures JitPack and platform dependency repositories in settings. You can keep a central repository policy such as `FAIL_ON_PROJECT_REPOS`.

```kotlin
plugins { id("io.github.quadrixyt18.qavlen") version "0.6.2" }
rootProject.name = "example-paper"
```

## 2. Configure the build

Create `build.gradle.kts`. The settings plugin already applies Qavlen to the
project. `platform("paper", "26.3")` selects the Paper adapter, adds the Paper
API as `compileOnly`, enables `plugin.yml` generation and configures Shadow packaging.
`config()` adds YAML/JSON support, and Qavlen imports its BOM automatically.

```kotlin
plugins {
    java
}

group = "example"
version = "1.0.0"

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

qavlen {
    platform("paper", "26.3")
    modules { config() }

    paper {
        name.set("ExamplePaper")
        mainClass.set("example.ExamplePlugin")
        generateMetadata.set(true)
    }
}
```

`version = "1.0.0"` is your server plugin's version. The Gradle plugin's `0.6.2` is also the default Qavlen library version, which maps to JitPack's `v0.6.2`. Shadow relocates Qavlen into a project-specific package and packages runtime dependencies into the plugin JAR. Turn off automatic Shadow setup with `qavlen { autoShadow.set(false) }` if your build owns packaging.

The `paper` block generates `plugin.yml`. If your project already has a descriptor in `src/main/resources`, keep that file and omit the generator block. Once your plugin uses Folia-safe scheduling and APIs, select `platform("folia")` to use the Paper adapter and default generated metadata to `folia-supported: true`.

## 3. Add a plugin class

Create `src/main/java/example/ExamplePlugin.java`:

```java
package example;

import de.quadrixyt.qavlen.config.YamlConfig;
import org.bukkit.plugin.java.JavaPlugin;

public final class ExamplePlugin extends JavaPlugin {
    @Override
    public void onEnable() {
        var config = YamlConfig.load(getDataFolder().toPath().resolve("config.yml"));
        var name = config.getString("server.name", "lobby");
        getLogger().info("Server name: " + name);
    }
}
```

For Kotlin, replace `java` in the `plugins` block with `kotlin("jvm") version "2.4.21"`, keep the Java 25 toolchain, and use `src/main/kotlin/example/ExamplePlugin.kt` instead:

```kotlin
package example

import de.quadrixyt.qavlen.config.YamlConfig
import org.bukkit.plugin.java.JavaPlugin

class ExamplePlugin : JavaPlugin() {
    override fun onEnable() {
        val config = YamlConfig.load(dataFolder.toPath().resolve("config.yml"))
        val name = config.getString("server.name", "lobby")
        logger.info("Server name: $name")
    }
}
```

## 4. Build and install

Build the shaded plugin jar from the project directory on Windows:

```powershell
.\gradlew.bat qavlenCheck qavlenDependencies assemble qavlenVerifyJar
```

On Linux or macOS, use `./gradlew` with the same tasks. Copy `build/libs/example-paper-1.0.0-all.jar` into your Paper server's `plugins/` folder and start the server. Look for `Server name: lobby` in the log. Put `server:` with an indented `name: my-server` into `plugins/ExamplePaper/config.yml` to change it for the next start.

You install your own shaded JAR on the server. The Qavlen Gradle plugin runs during the build.

## Add capabilities as needed

| Goal | Add inside `modules { ... }` | Next step |
| --- | --- | --- |
| Inventory GUI | `menu()` | [Menu examples](Inventory-and-Menus.md) |
| Annotated commands | `commands()` | [Define commands in Java or Kotlin](Commands.md) |
| Embedded SQLite | `storageSqlite()` | [Connection and packaging](Storage.md) |
| MongoDB | `storageMongodb()` | [Client and connection settings](Storage.md) |
| Check for or stage plugin updates | `updater()` | [Configure the runtime updater](Updater.md#paper-and-folia) |

[Gradle plugin reference](Gradle-Plugin.md) · [Troubleshooting](Troubleshooting.md)

## Deutsch

Der Schnellstart erstellt ein vollständiges Paper-Plugin. Trage das Qavlen-Plugin einmal in `settings.gradle.kts` ein; es konfiguriert Repositories und wendet sich auf das Projekt an. Im Build-Skript brauchst du nur `java` oder `kotlin("jvm")`, danach wählst du `platform("paper", "26.3")` und die verwendeten Module. Paper-API, `plugin.yml`, Shadow, Relocation und das Einbinden des Prozessoren werden automatisch konfiguriert. Schreibe die Hauptklasse, baue mit `assemble` und kopiere das erzeugte `-all.jar` in den Plugin-Ordner. Kotlin und Java sind oben als vollständige Beispiele enthalten.
