# GitHub-Updates für Paper und Folia

**Deutsch** · [English](README.en.md)

Die eigenständigen Java- und Kotlin-Projekte verwenden das Qavlen-Gradle-Plugin, YAML, Paper-Befehle und Shadow. Baue sie mit JDK 25 aus diesem Verzeichnis.

```powershell
..\..\..\gradlew.bat -p . build
```

## Ersten Stand installieren

1. Kopiere `paper-kotlin/build/libs/QavlenUpdaterKotlin-1.0.0.jar` oder `paper-java/build/libs/QavlenUpdaterJava-1.0.0.jar` nach `plugins/`. Verwende das JAR ohne `-unshaded`.
2. Starte den Server einmal und setze `github.repository` in der erzeugten Konfiguration. Für private Repositories kann der Serverprozess `QAVLEN_GITHUB_TOKEN` mit einem Lesetoken erhalten.
3. Baue den nächsten Stand mit `..\..\..\gradlew.bat -p . -PdemoVersion=1.1.0 build`. Hänge das Shadow-JAR derselben Sprache an ein GitHub-Release mit Tag `v1.1.0`. Pluginname und Hauptklasse müssen gleich bleiben. Die Version der Metadaten muss zum Tag passen. Bei mehreren passenden Dateien grenze `github.asset-pattern` ein.
4. Setze `auto-download: true` und `install-on-restart: true` bewusst in der Konfiguration. Nach dem Neustart zeigt `/qupdatestatus` mit der Berechtigung `qavlen.updater.demo.status` den Stand. `READY_TO_INSTALL` bedeutet, dass Paper das JAR beim nächsten regulären Start übernehmen kann.

## Update-Ordner und Wiederherstellung

Paper findet das Update über den Namen im Plugin-Deskriptor. Der Name der bereitgestellten Datei wird zum Namen des installierten JARs. Der Ordner wird aus `settings.update-folder` in `bukkit.yml` ermittelt. Ein leerer Wert deaktiviert diese Funktion. Qavlen prüft Kollisionen und sichert standardmäßig bis zu drei frühere JARs im Datenordner.

Stoppe bei einem fehlgeschlagenen Start den Server, deaktiviere die Installation, entferne das fehlerhafte JAR und den bereitgestellten Kandidaten. Kopiere die geprüfte Sicherung zurück. Archiviere bei Bedarf `.qavlen-updates/pending.properties` im Plugin-Datenordner. Bei schreibgeschützten Verzeichnissen aktualisiere das Deployment auf dem Host.

Für ein lokales JAR ohne Upload kann dein Plugin `PaperUpdates.stageLocal(plugin, path)` aufrufen. Die Datei muss aus einer vertrauenswürdigen Quelle stammen. Der Aufruf prüft und kopiert sie synchron in den Update-Ordner.

- [Paper-Update-Dokumentation](https://docs.papermc.io/paper/updating/)
- [Paper-Quellcode zur Installation](https://github.com/PaperMC/Paper/blob/1eda666f33904ba17fd5c14973a3ea62eca10b0c/paper-server/src/main/java/io/papermc/paper/plugin/provider/source/FileProviderSource.java)
