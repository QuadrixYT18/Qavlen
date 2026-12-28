---
icon: cubes
---

# Modulübersicht

Qavlen besteht aus **17 Modulen**. Jedes ist optional, dein Plugin oder deine Anwendung enthält also nur, was wirklich genutzt wird. Menüs und Spiele bringen ihre **Paper- und Minestom-Adapter automatisch** mit, sobald du eine Plattform wählst. Diese Adapter wählst du nie von Hand.

{% hint style="success" %}
**Faustregel:** Wähle eine Plattform, starte mit `config()` und füge weitere Module hinzu, wenn du sie brauchst. Die BOM allein bringt keinen Laufzeitcode mit.
{% endhint %}

## Auf einen Blick

| Bereich         | Module                                                                                                                                                 | In einem Satz                                                        |
| --------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------ | -------------------------------------------------------------------- |
| **Grundlagen**  | [Core](../module/core.md), [Config](../module/config.md)                                                                                               | Hilfsfunktionen, Scheduling, Konfigurationsdateien und Übersetzungen |
| **Befehle**     | [Commands](../module/commands.md)                                                                                                                      | Befehle einmal definieren, auf jeder Plattform ausführen             |
| **Daten**       | [Storage](../module/storage.md), [Cache](../module/cache.md)                                                                                           | Datenbanken (SQL, SQLite, MongoDB) und Caching (lokal, Redis)        |
| **Netzwerk**    | [Network](../module/network.md), [Updater](../module/updater.md)                                                                                       | HTTP/JSON-Clients und Update-Prüfung                                 |
| **Oberfläche**  | [Menu](../module/menu.md)                                                                                                                              | Inventar-Menüs                                                       |
| **Spiele**      | [Game-Framework](../module/game.md)                                                                                                                    | Matches, Arenen, Teams und Runden                                    |
| **Plattformen** | [Paper / Folia](../plattformen/paper.md), [Velocity](../plattformen/velocity.md), [Minestom](../plattformen/minestom.md), [JDA](../plattformen/jda.md) | Integrationen für Server, Proxys und Discord                         |
| **Extras**      | [Dienste und Erkennung](../module/services.md)                                                                                                         | Automatische Verdrahtung von Diensten, Befehlen und Listenern        |

## Plattformen

Ein Projekt wählt **eine Plattform**. Sie bestimmt, welche Adapter Qavlen für Menüs und Spiele hinzufügt.

| Plattform  | Selektor                 | Das bekommst du                                                             |
| ---------- | ------------------------ | --------------------------------------------------------------------------- |
| Paper      | `platform("paper")`      | Paper-Adapter, Brigadier-Befehle, Plugin-Metadaten, Menü- und Spiel-Adapter |
| Folia      | `platform("folia")`      | Gleicher Adapter wie Paper, mit Folia-sicheren Voreinstellungen             |
| Velocity   | `platform("velocity")`   | Velocity-Adapter und Brigadier-Befehle                                      |
| Minestom   | `platform("minestom")`   | Minestom-Befehle, Menü- und Spiel-Adapter (Minestom fügst du selbst hinzu)  |
| JDA        | `platform("jda")`        | Discord-Slash-Commands (JDA fügst du selbst hinzu)                          |
| Standalone | `platform("standalone")` | Normale JVM-Anwendung, keine Plattform-API                                  |

## Alle Module im Detail

### Grundlagen

| Modul                         | Artefakt        | Selektor   | Was es macht                                                                                                           |
| ----------------------------- | --------------- | ---------- | ---------------------------------------------------------------------------------------------------------------------- |
| [Core](../module/core.md)     | `qavlen-core`   | `core()`   | Ressourcenverwaltung, Dienste, Datei-Helfer, Zeitspannen und Aufgaben. Keine Minecraft- oder Datenbank-Abhängigkeiten. |
| [Config](../module/config.md) | `qavlen-config` | `config()` | YAML/JSON/TOML-Dateien, typisierte Einstellungen, Serialisierung und Übersetzungen.                                    |

### Befehle

| Modul                             | Artefakt          | Selektor     | Was es macht                                                                                                                                                         |
| --------------------------------- | ----------------- | ------------ | -------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| [Commands](../module/commands.md) | `qavlen-commands` | `commands()` | Plattformunabhängige Befehle und Annotationen (`@Command`, `@Subcommand`). Der Prozessor zur Build-Zeit (`qavlen-commands-processor`) wird automatisch eingerichtet. |

### Daten

| Modul                           | Artefakt                 | Selektor           | Was es macht                                         |
| ------------------------------- | ------------------------ | ------------------ | ---------------------------------------------------- |
| [Storage](../module/storage.md) | `qavlen-storage`         | `storage()`        | JDBC mit Connection-Pool (HikariCP) und Migrationen. |
| Storage SQLite                  | `qavlen-storage-sqlite`  | `storageSqlite()`  | Eingebettetes SQLite mit WAL-Modus und Snapshots.    |
| Storage MongoDB                 | `qavlen-storage-mongodb` | `storageMongodb()` | MongoDB-Collections und Transaktionen.               |
| [Cache](../module/cache.md)     | `qavlen-cache`           | `cache()`          | Cache innerhalb des Prozesses.                       |
| Cache Redis                     | `qavlen-cache-redis`     | `redis()`          | Redis-Cache, der zwischen Prozessen geteilt wird.    |

### Netzwerk

| Modul                           | Artefakt         | Selektor    | Was es macht                                                          |
| ------------------------------- | ---------------- | ----------- | --------------------------------------------------------------------- |
| [Network](../module/network.md) | `qavlen-network` | `network()` | Kleiner JSON-REST-Client auf Basis von `java.net.http`.               |
| [Updater](../module/updater.md) | `qavlen-updater` | `updater()` | Prüft Modrinth, GitHub Releases oder Hangar. Downloads sind optional. |

### Menüs und Spiele

| Modul                               | Artefakt          | Selektor | Was es macht                                                                                                          |
| ----------------------------------- | ----------------- | -------- | --------------------------------------------------------------------------------------------------------------------- |
| [Menu](../module/menu.md)           | `qavlen-menu`     | `menu()` | Menüdefinitionen, Sitzungen, Navigation und Animationen. Den Paper- oder Minestom-Adapter fügt deine Plattform hinzu. |
| [Game-Framework](../module/game.md) | `qavlen-game-api` | `game()` | Spiele, Arenen, Teams und Runden. Den Paper- oder Minestom-Adapter fügt deine Plattform hinzu.                        |

### Plattform-Module

| Modul                                    | Artefakt          | Selektor               | Was es macht                    |
| ---------------------------------------- | ----------------- | ---------------------- | ------------------------------- |
| [Paper / Folia](../plattformen/paper.md) | `qavlen-paper`    | `platform("paper")`    | Adapter für Paper und Folia.    |
| [Velocity](../plattformen/velocity.md)   | `qavlen-velocity` | `platform("velocity")` | Adapter für den Velocity-Proxy. |
| [Minestom](../plattformen/minestom.md)   | `qavlen-minestom` | `platform("minestom")` | Minestom-Befehle.               |
| [JDA](../plattformen/jda.md)             | `qavlen-jda`      | `platform("jda")`      | Discord-Slash-Commands.         |

## Welche Module brauche ich?

| Projektart               | Typische Auswahl                                             |
| ------------------------ | ------------------------------------------------------------ |
| Paper- oder Folia-Plugin | `platform("paper")` + `config()` + `commands()` (+ `menu()`) |
| Velocity-Proxy-Plugin    | `platform("velocity")` + `commands()`                        |
| Discord-Bot              | `platform("jda")` + `commands()`                             |
| Minestom-Server          | `platform("minestom")` + `commands()` / `game()` / `menu()`  |
| Normale JVM-Anwendung    | `platform("standalone")` + `config()`                        |

{% hint style="info" %}
Im Hintergrund deckt die BOM **21 Artefakte** ab: die 17 Module oben plus die vier Adapter `qavlen-menu-paper`, `qavlen-menu-minestom`, `qavlen-game-paper` und `qavlen-game-minestom`. Die Adapter spielen nur bei manueller Installation mit Maven eine Rolle, siehe [Einrichtung](setting-up.md).
{% endhint %}

Weiter: [Build einrichten](setting-up.md).
