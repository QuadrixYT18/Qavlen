# Erstes Paper-Plugin

**Deutsch** · [English](Paper-Quickstart-EN.md)

Dieses Beispiel erstellt mit JDK 25, Paper 26.3 und Qavlen 0.6.4 ein Plugin, das YAML lädt. Verwende den Gradle Wrapper. Die neuen Funktionen zur Übersetzung und zum Dateinamen erfordern einen Build von Qavlen mit diesen Änderungen.

## 1. Qavlen in den Settings anwenden

Erstelle `settings.gradle.kts`. Das Plugin ergänzt die benötigten Maven-Repositories. Du kannst `FAIL_ON_PROJECT_REPOS` beibehalten.

```kotlin
plugins { id("io.github.quadrixyt18.qavlen") version "0.6.4" }
rootProject.name = "example-paper"
```

## 2. Build konfigurieren

Erstelle `build.gradle.kts`. `platform("paper", "26.3")` ergänzt Paper als `compileOnly` und aktiviert Metadaten und Shadow. Im `paper`-Block gibst du die Hauptklasse an. Die Projektversion wird zur Plugin-Version. Für einen festen JAR-Namen nutze `qavlen { jarFileName.set("ExamplePaper.jar") }`. Für Folia verwende `platform("folia", "26.3")` und Folia-sicheren Code.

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

## 3. Plugin-Klasse hinzufügen

Lege die Java- oder Kotlin-Klasse im passenden Quellordner ab. Dieses Beispiel verwendet Papers `JavaPlugin`. Für automatisch entdeckte Dienste und Listener kannst du im Entwicklungsstand 0.6.4-SNAPSHOT `QavlenPaperPlugin` mit `onQavlenEnable` und `onQavlenDisable` verwenden.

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

Lege außerdem `src/main/resources/config.yml` an. Beim ersten Start kopiert Qavlen die Datei in den Datenordner des Plugins.

```yaml
server:
  name: lobby
```

## 4. Bauen und installieren

Führe `assemble` und `qavlenVerifyJar` aus. Kopiere das Shadow-JAR aus `build/libs` nach `plugins/` und starte Paper. Im Log erscheint der konfigurierte Servername. Die Datei wird unter `plugins/ExamplePaper/config.yml` angelegt.

```powershell
.\gradlew.bat qavlenCheck qavlenDependencies assemble qavlenVerifyJar
```

## Weitere Funktionen

Ergänze nur die benötigten Selektoren in `modules`. `menu()` aktiviert Inventare, `commands()` Befehle, `storageSqlite()` SQLite, `storageMongodb()` MongoDB und `updater()` die Update-Funktionen. Die verlinkten Kapitel erklären jeweils die Nutzung.

| Ziel | Im Block `modules { ... }` ergänzen | Nächster Schritt |
| --- | --- | --- |
| Inventarmenü | `menu()` | [Menübeispiele](Inventory-and-Menus.md) |
| Annotierte Befehle | `commands()` | [Befehle in Java oder Kotlin](Commands.md) |
| Lokales SQLite | `storageSqlite()` | [Verbindung und Paketierung](Storage.md) |
| MongoDB | `storageMongodb()` | [Client und Verbindungseinstellungen](Storage.md) |
| Plugin-Updates prüfen oder bereitstellen | `updater()` | [Updater zur Laufzeit konfigurieren](Updater.md) |
