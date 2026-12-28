# Unabhängige Projekte

**Deutsch** · [English](README.en.md)

Diese Gradle-Builds prüfen Qavlen wie in einer externen Anwendung. Sie benötigen JDK 25 und verwenden standardmäßig die veröffentlichten Koordinaten von 0.6.1.

| Projekt | Prüfung |
| --- | --- |
| `manual-jvm` | Manuelle Einbindung mit der JitPack-BOM |
| `plugin-smoke` | Gradle-Plugin, automatische Repositories und Kotlin-Konfiguration |
| [menus](menus/README.md) | Java und Kotlin auf Paper/Folia und Minestom mit zentralen Repositories |
| [updater](updater/README.md) | Paper-Plugins mit Shadow und `PREFER_SETTINGS` |
| [minestom-updater](minestom-updater/README.md) | Minestom-Server, der sich mit `StandaloneUpdates` und dem `UpdateLauncher` selbst aktualisiert |

## Lokale Veröffentlichung prüfen

Führe unter Windows im Repository-Verzeichnis aus.

```powershell
$repo = Join-Path ([System.IO.Path]::GetTempPath()) ([Guid]::NewGuid().ToString())
.\gradlew.bat publishToMavenLocal -x test "-Dmaven.repo.local=$repo"
.\gradlew.bat -p examples/consumer/plugin-smoke run "-PqavlenVerificationRepository=$repo" "-PqavlenVerificationVersion=0.6.1"
.\gradlew.bat -p examples/consumer/menus build :paper-java:qavlenVerifyJar :paper-kotlin:qavlenVerifyJar "-PqavlenVerificationRepository=$repo" "-PqavlenVerificationVersion=0.6.1"
```

Für einen aktuellen Entwicklungsstand verwende dessen tatsächliche Veröffentlichungsversion. Unter Linux und macOS nutze `./gradlew`. Das Skript `scripts/check-consumers.sh` prüft die unabhängigen Builds und die BOM.
