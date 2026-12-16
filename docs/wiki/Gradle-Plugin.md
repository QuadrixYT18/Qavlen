# Gradle-Plugin

**Deutsch** · [English](Gradle-Plugin-EN.md)

Das Plugin `io.github.quadrixyt18.qavlen` wird einmal in `settings.gradle.kts` oder `settings.gradle` angewendet. Es konfiguriert die Projekt-DSL automatisch. Wähle im Build deine Plattform und die benötigten Funktionen. Die Beispiele verwenden die veröffentlichte Version 0.6.3.

## Repository-Verwaltung

Das Settings-Plugin ergänzt JitPack für Qavlen, Maven Central und bei Bedarf das Paper-Repository. Bestehende Repositories und ihre Reihenfolge bleiben erhalten. Bei `PREFER_PROJECT` verwendet ein Projekt mit eigenen Repositories diese Liste, Qavlen ergänzt fehlende Einträge dort. Bei `PREFER_SETTINGS` gilt die zentrale Liste. Bei `FAIL_ON_PROJECT_REPOS` wird ausschließlich in den Settings ergänzt. Mit `qavlenRepositories { enabled.set(false) }` oder `qavlen.manageRepositories=false` deaktivierst du die Automatik. Über `libraryRepository` kannst du einen eigenen Maven-Spiegel angeben.

```kotlin
// settings.gradle.kts
plugins { id("io.github.quadrixyt18.qavlen") version "0.6.3" }

// Keep your existing mode and repository definitions here.
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
}
```

| Repository-Modus | Auflösung durch Gradle |
| --- | --- |
| `PREFER_PROJECT` (Standard) | Ohne eigene Repositories gilt die Settings-Liste. Bei eigenen Repositories ergänzt Qavlen dort fehlende Einträge. |
| `PREFER_SETTINGS` | Qavlen ergänzt die Settings. Gradle bevorzugt die zentrale Liste. |
| `FAIL_ON_PROJECT_REPOS` | Wende Qavlen in den Settings an. Das Projekt-Plugin ergänzt keine Projekt-Repositories. |

## Plattform und Funktionen wählen

Wähle genau eine Plattform. `platform("paper", "26.3")` setzt auch die API-Version der Metadaten. `folia` nutzt denselben Adapter mit aktivierter Folia-Kennzeichnung. Paper, Velocity und JDA ergänzen ihren Adapter. `game()` und `menu()` wählen für Paper und Minestom den passenden Adapter. `config()`, `core()`, `commands()`, `storage(...)`, `network()` und `updater()` ergänzen nur die ausgewählten Funktionen. Für eigene Zusammenstellungen verwende `module(name, configuration)`. Die vollständigen Artefaktnamen stehen in der Modulübersicht der Installation.

```kotlin
// build.gradle.kts (Qavlen version declared in settings)
plugins {
    java
}

qavlen {
    platform("paper")
    modules {
        config()
        menu()
    }
}
```

| Selektor | Bibliotheksartefakt | Verwendung |
| --- | --- | --- |
| `core()` | `qavlen-core` | JVM-Hilfen und Aufgabenplanung |
| `config()` | `qavlen-config` | Dateien, typisierte Einstellungen, JSON und Übersetzungen |
| `commands()` | `qavlen-commands` | Plattformübergreifende Befehle und Annotationen |

| `network()` | `qavlen-network` | HTTP- und JSON-Clients |
| `storage()` | `qavlen-storage` | JDBC-Pool und Migrationen |
| `storageSqlite()` | `qavlen-storage-sqlite` | SQLite, WAL und Sicherungen |
| `storageMongodb()` | `qavlen-storage-mongodb` | MongoDB-Collections und Transaktionen |
| `updater()` | `qavlen-updater` | Release-Prüfung, Downloads und Paper-Update-Ordner |
| `processors { commands() }` | `qavlen-commands-processor` | Erzeugt Befehlsbindungen für Kotlin oder Java |
| `platform("paper")` | `qavlen-paper` | Paper- und Folia-Adapter |
| `platform("velocity")` | `qavlen-velocity` | Velocity-Adapter |
| `platform("jda")` | `qavlen-jda` | JDA-Adapter |
| `game()` | `qavlen-game-api` und `qavlen-game-paper` oder `qavlen-game-minestom` | Spiele, Arenen und Runden |
| `menu()` | `qavlen-menu` und `qavlen-menu-paper` oder `qavlen-menu-minestom` | Menüs, Sitzungen und Inventare |

## Plattformbeispiele

Verwende JDK 25. Die folgenden Beispiele zeigen die minimale Auswahl für jede Laufzeit. Paper und Velocity stellen ihre API bereit, Minestom und JDA benötigen die Laufzeitabhängigkeit deiner Anwendung.

### Paper

Die angegebene Minecraft-Version bestimmt die Paper-API. Setze die Hauptklasse im `paper`-Block, damit `plugin.yml` entsteht. Shadow wird automatisch eingerichtet.

```kotlin
plugins {
    java
}

qavlen { platform("paper", "26.3"); modules { config() } }
```

### Velocity

Die Proxy-API liegt auf dem Compile-Klassenpfad. Konfiguriere die Plugin-Metadaten mit `velocity` und verwende die Initialisierung aus der Velocity-Anleitung.

```kotlin
plugins {
    java
}

qavlen { platform("velocity"); modules { commands() } }
```

### Minestom

Minestom läuft als eigenständige Anwendung. Füge die Minestom-Laufzeit selbst hinzu und setze für lokale Startaufgaben die Hauptklasse.

```kotlin
plugins {
    kotlin("jvm") version "2.4.21"
    application
}

qavlen { platform("minestom"); modules { game() } }

dependencies { implementation("net.minestom:minestom:2026.12.07b-26.3") }
application { mainClass.set("example.MainKt") }
```

### JDA

Ein Discord-Bot benötigt JDA zur Laufzeit. Halte den Bot-Token außerhalb des Quellcodes und lade ihn aus der Umgebung.

```kotlin
plugins {
    java
    application
}

qavlen { platform("jda") }

dependencies { implementation("net.dv8tion:JDA:6.7.0") }
application { mainClass.set("example.Bot") }
```

### Eigenständige JVM

Verwende das Java- oder Anwendungsplugin. Bei Java setzt du den vollständigen Namen der Hauptklasse. Ohne Plattformadapter wählst du den Prozessor für annotierte Befehle ausdrücklich.

```kotlin
plugins {
    kotlin("jvm") version "2.4.21"
    application
}

qavlen { platform("standalone"); modules { config() } }
application { mainClass.set("example.MainKt") }
```

## Abhängigkeitsbereiche und BOM

Standardmäßig fügt ein Selektor `implementation` hinzu. `module(name, configuration)` unterstützt unter anderem `api`, `compileOnly`, `runtimeOnly` und die Test-Konfigurationen. Für `api` wird `java-library` benötigt. Qavlen importiert die BOM in jeden verwendeten Bereich. Dadurch brauchen einzelne Bibliotheken keine Versionsnummer. Bei manueller Einbindung importierst du die BOM selbst.

```kotlin
plugins {
    `java-library`
}

qavlen {
    platform("standalone")
    module("core", "api")
}
```

```kotlin
dependencies {
    implementation(platform("com.github.QuadrixYT18.Qavlen:qavlen-bom:v0.6.3"))
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-config")
}
```

## Befehlsprozessoren

Paper, Velocity und JDA richten die Verarbeitung automatisch ein. Für eigenständige Projekte kannst du `processors { commands() }` wählen. Kotlin erhält KSP, Java javac. Die Prozessordependenz gehört in `ksp` beziehungsweise `annotationProcessor`. Das Sprachplugin für Kotlin oder Java bleibt deine Wahl.

Für die automatische KSP-Einrichtung wendest du Qavlen in den Settings an. Das Settings-Plugin stellt die mit Qavlen getestete KSP-Version für Projekte mit einem `src/*/kotlin`-Verzeichnis bereit. Im Projekt genügt das Kotlin-JVM-Plugin. Bei eigenen Quellverzeichnissen kannst du die Bereitstellung mit `qavlen.manageKspClasspath=true` erzwingen. Mit `false` schaltest du sie ab. Die Eigenschaft steht in `gradle.properties`. Wenn du Qavlen ausschließlich im Projekt anwendest, musst du KSP bei Kotlin selbst im `plugins`-Block anwenden.

```kotlin
qavlen {
    processors { commandsKsp() } // Kotlin sources
    // processors { commandsJavac() } // Java sources
}
```

## Kotlin- und Groovy-DSL

Beide Gradle-Sprachen verwenden dieselbe Plugin-ID und die gleichen Auswahlmöglichkeiten. Wende Qavlen in den Settings an und das Sprachplugin im Projekt. Die folgenden Beispiele zeigen die jeweilige Schreibweise.

```kotlin
plugins {
    kotlin("jvm") version "2.4.21"
}

qavlen {
    platform("standalone")
    modules { commands() }
    // Optional for standalone projects; platform adapters select this automatically.
    processors { commandsKsp() }
}
```

```groovy
// settings.gradle
plugins { id 'io.github.quadrixyt18.qavlen' version '0.6.3' }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
}
```

```groovy
plugins {
    id 'java'
}

qavlen {
    platform 'paper'
    modules { core(); commands() }
}
```

## Shadow und Dateiname

Bei Paper und Velocity richtet Qavlen Shadow, die Relokation und Service-Dateien automatisch ein. Mit `qavlen { jarFileName.set("MyPlugin.jar") }` legst du den vollständigen Namen des Shadow-JARs fest. `assemble` erstellt es, `qavlenVerifyJar` prüft die Verpackung. Über `autoShadow.set(false)` übernimmst du die Verpackung selbst. Plattform-APIs gehören auf `compileOnly`.

## Lokalen Server starten

Für Paper, Folia und Velocity registriert Qavlen automatisch einen Gradle-Task. `./gradlew runServer`, `runFolia` oder `runVelocity` baut das Plugin, kopiert das JAR in den jeweiligen `plugins`-Ordner und startet den Server. Ist Shadow aktiv, wird dessen JAR verwendet. Die Serverdatei wird bei Bedarf von PaperMC geladen und mit SHA-256 geprüft.

```kotlin
qavlen {
    platform("paper", "26.3")
    paper { mainClass.set("example.ExamplePlugin") }
    runDirectory.set(layout.projectDirectory.dir("run/local-paper"))
    runJvmArgs.set(listOf("-Xmx2G"))
}
```

Die Standardordner sind `run/paper`, `run/folia` und `run/velocity`. Bei Paper musst du die EULA nach dem ersten Start selbst in `eula.txt` akzeptieren. Die heruntergeladene Datei liegt unter `build/qavlen/servers`. Mit `./gradlew qavlenDownloadServer --refresh` holst du den neuesten stabilen Build erneut. Offline kann Qavlen eine bereits vorhandene Datei verwenden.

Mit `autoRun.set(false)` deaktivierst du Start und Download. `runVersion.set("26.3")` überschreibt die aus der Plattform abgeleitete Version. Falls nur Vorabversionen verfügbar sind, kannst du sie bewusst mit `runAllowUnstable.set(true)` erlauben. Die Java-Version folgt `developmentJavaVersion`. Der bestehende Task `qavlenPaperRun` bleibt für eigene lokale Server-JARs verfügbar.
