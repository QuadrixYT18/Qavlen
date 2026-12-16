---
icon: rocket
---

# Schnellstart: Paper-Plugin

In vier Schritten hast du ein fertiges Paper-Plugin, das eine YAML-Konfiguration liest und eine Meldung ins Log schreibt. Du brauchst **JDK 25** und den Gradle Wrapper.

## 1. Qavlen in den Settings anwenden

`settings.gradle.kts`

```kotlin
plugins { id("io.github.quadrixyt18.qavlen") version "0.6.4" }
rootProject.name = "example-paper"
```

Das Settings-Plugin richtet die Repositories ein (JitPack, Maven Central, Paper) und wendet das Projekt-Plugin automatisch an.

## 2. Build konfigurieren

`build.gradle.kts`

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

Damit wird der Paper-Adapter gewählt, die Paper-API als `compileOnly` hinzugefügt, die `plugin.yml` erzeugt und das Plugin mit Shadow verpackt.

## 3. Plugin-Klasse schreiben

{% tabs %}
{% tab title="Java" %}
`src/main/java/example/ExamplePlugin.java`

```java
package example;

import de.quadrixyt.qavlen.config.YamlConfig;
import org.bukkit.plugin.java.JavaPlugin;

public final class ExamplePlugin extends JavaPlugin {
    @Override
    public void onEnable() {
        var config = YamlConfig.load(getDataFolder().toPath().resolve("config.yml"), ExamplePlugin.class);
        var name = config.getString("server.name", "lobby");
        getLogger().info("Server name: " + name);
    }
}
```
{% endtab %}

{% tab title="Kotlin" %}
Verwende `kotlin("jvm") version "2.4.21"` statt `java` im `plugins`-Block und lege `src/main/kotlin/example/ExamplePlugin.kt` an:

```kotlin
package example

import de.quadrixyt.qavlen.config.YamlConfig
import org.bukkit.plugin.java.JavaPlugin

class ExamplePlugin : JavaPlugin() {
    override fun onEnable() {
        val config = YamlConfig.load(dataFolder.toPath().resolve("config.yml"), ExamplePlugin::class.java)
        val name = config.getString("server.name", "lobby")
        logger.info("Server name: $name")
    }
}
```
{% endtab %}
{% endtabs %}

Lege `src/main/resources/config.yml` an. Beim ersten Start kopiert Qavlen sie in den Datenordner des Plugins:

```yaml
server:
  name: lobby
```

## 4. Bauen und installieren

```bash
./gradlew qavlenCheck qavlenDependencies assemble qavlenVerifyJar
```

Unter Windows nutzt du `.\gradlew.bat` mit denselben Tasks. Kopiere `build/libs/example-paper-1.0.0-all.jar` in den Ordner `plugins/` deines Servers und starte ihn. Im Log erscheint `Server name: lobby`.

Zum lokalen Testen: `./gradlew runServer` (oder `runFolia`, nachdem du `platform("folia")` gewählt hast).

## Mehr Funktionen hinzufügen

| Ziel | In `modules { ... }` ergänzen |
| --- | --- |
| Inventar-GUI | `menu()` |
| Annotierte Befehle | `commands()` |
| Eingebettetes SQLite | `storageSqlite()` |
| MongoDB | `storageMongodb()` |
| Update-Prüfung | `updater()` |

Was jedes Modul kann, steht in der [Modulübersicht](modules.md).
