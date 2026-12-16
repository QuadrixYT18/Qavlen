# Qavlen

**Deutsch** · [English](README.en.md)

Qavlen bietet optionale Java- und Kotlin-Bibliotheken für Konfiguration, Befehle, Menüs, Spiele, Datenbanken und Updates. Für Paper/Folia, Velocity, Minestom und JDA gibt es Plattformintegrationen.

[![Build](https://github.com/QuadrixYT18/Qavlen/actions/workflows/ci.yml/badge.svg?branch=master)](https://github.com/QuadrixYT18/Qavlen/actions/workflows/ci.yml) [![License](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)

## Einstieg mit dem Gradle-Plugin

Verwende JDK 25 und den Gradle Wrapper. Wende Qavlen einmal in den Settings an.

```kotlin
// settings.gradle.kts
plugins {
    id("io.github.quadrixyt18.qavlen") version "0.6.3"
}
rootProject.name = "example-paper"
```

```kotlin
// build.gradle.kts
plugins { java }

version = "1.0.0"
java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }

qavlen {
    platform("paper", "26.3")
    modules { config(); menu() }
    paper { mainClass.set("example.ExamplePlugin") }
}
```

Qavlen ergänzt Repositories, BOM, Paper-API und Shadow. Die Hauptklasse wird in die generierte `plugin.yml` eingetragen. Mit `./gradlew assemble qavlenVerifyJar` baust und prüfst du das Plugin. Kopiere das Shadow-JAR nach `plugins/`.

## Anleitungen

| Ziel | Anleitung |
| --- | --- |
| Paper- oder Folia-Plugin erstellen | [Paper-Schnellstart](docs/wiki/Paper-Quickstart.md) |
| Eigenständige Anwendung starten | [Erste Schritte](docs/wiki/Getting-Started.md) |
| Plattformen, Module und Shadow konfigurieren | [Gradle-Plugin](docs/wiki/Gradle-Plugin.md) |
| Einzelne Module manuell einbinden | [Installation über JitPack](docs/wiki/Installation.md#manuelle-installation) |
| Von 0.5.9 wechseln | [Migration](docs/wiki/Migration-Guides.md) |

Die aktuelle veröffentlichte Version ist [0.6.3](https://github.com/QuadrixYT18/Qavlen/releases/tag/v0.6.3). Entwicklungsfunktionen in diesem Checkout benötigen einen entsprechend gebauten Plugin- und Bibliotheksstand.

## Funktionen

- [Konfiguration und Serialisierung](docs/wiki/Configuration.md) · [Befehle](docs/wiki/Commands.md)
- [Inventare und Menüs](docs/wiki/Inventory-and-Menus.md) · [Spiele](docs/wiki/Game-Framework.md)
- [JDBC, SQLite, MongoDB und Cache](docs/wiki/Storage.md)
- [HTTP und JSON](docs/wiki/Networking.md) · [Updates](docs/wiki/Updater.md)

## Repository

Die Bibliotheken liegen unter `modules/`. Die [Moduldefinition](gradle/library-modules.txt) ordnet Gradle-Projektpfade und Artefakt-IDs den Verzeichnissen zu. [Beispiele](examples/README.md) und [unabhängige Projekte](examples/consumer/README.md) zeigen die Nutzung. Die Quellen des [GitHub-Wikis](https://github.com/QuadrixYT18/Qavlen/wiki) liegen unter `docs/wiki/`.

Für Entwicklung und Prüfungen siehe [Mitwirken](CONTRIBUTING.md). Qavlen steht unter der [Apache-Lizenz 2.0](LICENSE).
