# Upgrade from Qavlen 0.5.9 to 0.6.0

**English** · [Deutsch am Ende der Seite](#deutsch)

Upgrade the Gradle plugin and all Qavlen libraries together. The plugin version is `0.6.0` and direct JitPack dependencies use `v0.6.0`. For new projects, use [Installation](Installation.md) for the current release.

## Replace retired artifacts

| 0.5.9 artifacts | 0.6.0 artifact | Gradle selector |
| --- | --- | --- |
| `qavlen-core`, `qavlen-scheduler` | `qavlen-core` | `core()` |
| `qavlen-config`, `qavlen-serialization`, `qavlen-language` | `qavlen-config` | `config()` |
| `qavlen-commands`, `qavlen-brigadier` | `qavlen-commands` | `commands()` |
| `qavlen-menu-api`, `qavlen-menu-core` | `qavlen-menu` | `menu()` for platform selection, `module("menu")` with `platform("standalone")` for the shared code |
| `qavlen-updater`, `qavlen-updater-paper` | `qavlen-updater` | `updater()` |

The Java and Kotlin packages are unchanged. Remove the retired coordinates even if your project still resolves them from an older cache. Mixing generations can load duplicate classes. Keep Paper and Velocity APIs on `compileOnly`. When using Brigadier on a different platform, declare the Brigadier API your runtime provides.

Declare `core()` or `qavlen-core` explicitly if your code imports Qavlen's core helpers or scheduler. The config and commands modules now keep core off their public compile classpath.

## Gradle repositories and packaging

Apply the Qavlen plugin once in `settings.gradle.kts`; it configures repositories and makes the project DSL available in consuming projects. Keep any existing `repositoriesMode` and repositories. If your build manages repositories itself, disable repository automation with the supported Qavlen setting and keep the JitPack entry.

For Paper, the plugin configures Shadow and the `shadowJar` task automatically. Disable `autoShadow` only if your build owns packaging. Verify the resulting JAR with `qavlenVerifyJar`. Optional generated metadata still uses `paper { ... }` or `velocity { ... }`.

## Factory and file changes

- Create SQLite databases with `SQLiteDatabase.open(settings)` or the Kotlin `SQLiteDatabase.open { ... }` DSL. `SQLiteSettings.builder()` continues to create settings.
- Create MongoDB clients with `MongoStorage.connect(settings)` or `MongoStorage.connect { ... }`. `MongoSettings.builder()` continues to create settings.
- MongoDB transaction and non-transactional migration callbacks use Java functional interfaces. Java lambdas use normal return types, and Kotlin trailing lambdas still work.
- Path-based JSON configuration now uses the same Jackson dependency as typed JSON. Valid configuration files load as before. Duplicate keys and trailing JSON still fail, and high-precision values remain exact. Formatting of rewritten files may change.

For Paper, Velocity and JDA, annotated command discovery chooses KSP or javac automatically. Standalone projects can select a processor explicitly with `processors { commands() }`; do not add a separate KSP plugin declaration when using Qavlen-managed processing.

## Deutsch

Dieser Leitfaden beschreibt ausschließlich den Wechsel von 0.5.9 auf 0.6.0. Ersetze stillgelegte Artefakte durch die neuen Koordinaten und verwende die BOM beziehungsweise das Gradle-Plugin für abgestimmte Versionen und Repositories. Prüfe insbesondere geänderte Factories, Datei-APIs und Packaging: Paper-Abhängigkeiten bleiben `compileOnly`, während benötigte Laufzeitbibliotheken im Plugin-JAR enthalten sein müssen. Übertrage Konfigurationsdateien und bestehende Daten vor dem Update und baue alle Adapter separat. Für aktuelle Installationen nutze stattdessen die normalen Installationsseiten; dieser Abschnitt ist nur für Migrationen.
