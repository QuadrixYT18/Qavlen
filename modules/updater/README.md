# Qavlen Updater

**Deutsch** · [English](README.en.md)

Der Updater prüft Releases von GitHub, Modrinth und Hangar. Eigene Quellen lassen sich über die Update-API anbinden. Für Paper und Folia stellt Qavlen geprüfte JARs im nativen Update-Ordner bereit. Bei Velocity, Minestom und JDA übernimmt ein externer Launcher die Installation nach dem Ende der JVM.

## Einbinden

Wähle im Qavlen-Gradle-Plugin im Block `modules` den Eintrag `updater()`. Für Paper genügt zusätzlich `platform("paper", "26.3")`. Die [Updater-Anleitung](../../docs/gitbook/de/module/updater.md) beschreibt Quellen, Prüfung und Wiederherstellung.

## Lokales Paper-Update

Ein vertrauenswürdiges lokales JAR kann ohne Upload bereitgestellt werden. Pluginname und Hauptklasse müssen zum installierten Plugin passen. Die Version muss höher sein. Qavlen prüft die JAR-Datei und sichert die installierte Version, bevor es das Update in Papers konfigurierten Update-Ordner legt.

```kotlin
val staged = PaperUpdates.stageLocal(plugin, Path.of("releases", "Example.jar"))
plugin.logger.info("Update für den nächsten Start bereit: ${staged.file}")
```

```java
StagedUpdate staged = PaperUpdates.stageLocal(plugin, Path.of("releases", "Example.jar"));
plugin.getLogger().info("Update für den nächsten Start bereit: " + staged.getFile());
```

Der Aufruf führt synchrone Dateioperationen aus. Starte ihn außerhalb des Server-Threads und verwende ausschließlich JARs aus vertrauenswürdiger Quelle. Paper installiert beim nächsten regulären Start. Bei deaktiviertem Update-Ordner oder einer Kollision schlägt der Aufruf fehl.

## Externer Launcher

Konfiguriere `UpdateWorkflowOptions` mit der installierten JAR-Datei, einem getrennten Bereitstellungsverzeichnis und einem expliziten Manifestpfad. Der Launcher muss nach dem Ende der Anwendung auf demselben Host und im selben PID-Namespace laufen. Halte Installations- und Update-Verzeichnis für fremde Prozesse schreibgeschützt.

Ein Linux- oder macOS-Launcher kann so aussehen, wenn die Anwendung `app.jar`, die Installer-Abhängigkeiten unter `lib/` und das Manifest unter `updates/my-app.properties` liegen.

```sh
#!/bin/sh
set -u
java -jar ./app.jar "$@"
app_status=$?
if [ -f ./updates/my-app.properties ]; then
    java -cp './lib/*' de.quadrixyt.qavlen.updater.UpdateInstallerMain \
        ./updates/my-app.properties . ./app.jar || exit "$?"
fi
exit "$app_status"
```

Unter Windows gilt derselbe Ablauf mit PowerShell.

```powershell
& java -jar .\app.jar @args
$appStatus = $LASTEXITCODE
if (Test-Path -LiteralPath '.\updates\my-app.properties' -PathType Leaf) {
    & java -cp '.\lib\*' de.quadrixyt.qavlen.updater.UpdateInstallerMain '.\updates\my-app.properties' '.' '.\app.jar'
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}
exit $appStatus
```

Der Installer prüft Prozesszustand und Prüfsummen. Starte die neue Version anschließend über deinen normalen Launcher. Die [Updater-Anleitung](../../docs/gitbook/de/module/updater.md) erklärt die Rückgabecodes und die Wiederherstellung aus Sicherungen.
