# Migration von 0.5.9 auf 0.6.0

**Deutsch** · [English](Migration-Guides-EN.md)

Aktualisiere das Gradle-Plugin und alle Qavlen-Bibliotheken gemeinsam. Für neue Projekte beginne mit der [Installation](Installation.md). Die folgenden Änderungen betreffen den Wechsel von 0.5.9 auf 0.6.0.

## Alte Artefakte ersetzen

Ersetze die unten aufgeführten Koordinaten. Die Java- und Kotlin-Packages bleiben erhalten. Mische keine Generationen, da sonst Klassen doppelt vorkommen können. Für direkt importierte Core-Hilfen wähle `core()` ausdrücklich.

| Artefakte 0.5.9 | Artefakt 0.6.0 | Gradle-Selektor |
| --- | --- | --- |
| `qavlen-core`, `qavlen-scheduler` | `qavlen-core` | `core()` |
| `qavlen-config`, `qavlen-serialization`, `qavlen-language` | `qavlen-config` | `config()` |
| `qavlen-commands`, `qavlen-brigadier` | `qavlen-commands` | `commands()` |
| `qavlen-menu-api`, `qavlen-menu-core` | `qavlen-menu` | `menu()` mit Plattform, `module("menu")` mit `platform("standalone")` für die gemeinsame API |
| `qavlen-updater`, `qavlen-updater-paper` | `qavlen-updater` | `updater()` |

## Gradle-Repositories und Paketierung

Wende Qavlen einmal in den Settings an. Bestehende Repository-Modi bleiben erhalten. Für Paper wird Shadow automatisch konfiguriert. Prüfe das Ergebnis mit `qavlenVerifyJar`.

## Factories und Dateien

Öffne SQLite mit `SQLiteDatabase.open(settings)` und MongoDB mit `MongoStorage.connect(settings)`. Die zugehörigen Builder erstellen die Einstellungen. JSON verwendet einheitlich Jackson und lehnt doppelte Schlüssel sowie nachfolgende Daten ab. Für annotierte Befehle richtet die Plattform KSP oder javac automatisch ein.
