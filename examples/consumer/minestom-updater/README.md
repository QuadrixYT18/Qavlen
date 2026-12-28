# Minestom-Server, der sich selbst aktualisiert

Ein kleiner Minestom-Server mit `/version` und `/update check|restart`. Er zeigt die komplette Einrichtung von `StandaloneUpdates` und dem `UpdateLauncher`: eine ausführbare Server-JAR, ein getrennter Ordner mit dem Starter und ein Neustart, der ein bereitgestelltes Update installiert.

## Bauen

```shell
./gradlew shadowJar qavlenLauncherJars
```

- `build/libs/minestom-updater-1.0.0-all.jar` ist der Server als eine ausführbare JAR. Das Qavlen-Gradle-Plugin wendet für Minestom Shadow an und nimmt die `Main-Class` aus `application { mainClass }`.
- `build/qavlen/launcher/` enthält den Updater und seine Bibliotheken.

`./gradlew verifyBundle` baut beides und prüft es. Die Qavlen-CI führt es gegen die veröffentlichten Artefakte aus.

## Starten

Kopiere die JAR als `server.jar` und den Ordner `launcher` nebeneinander und starte dann über den Starter statt mit `java -jar`:

```shell
java -cp "launcher/*" de.quadrixyt.qavlen.updater.launcher.UpdateLauncher --app server.jar --jvm -Xmx1G
```

Vor jedem Start installiert der Starter ein bereitgestelltes Update. Gelingt das nicht, startet er die Version, die du hast. Halte den Ordner `launcher` getrennt von `server.jar`, denn unter Windows verhindert eine JVM, die die JAR geöffnet hat, das Ersetzen.

## Ausprobieren

1. Setze `REPOSITORY` in `Main.kt` auf ein GitHub-Repository, dessen Releases die Server-JAR enthalten (`owner/name`), und gib einem Release einen höheren Versions-Tag als `version` in `build.gradle.kts`.
2. In der Server-Konsole findet `update check` das Release, lädt es und stellt es bereit. Spieler können `/update` nicht nutzen, denn Minestom hat standardmäßig keine Berechtigungen, und Qavlen vertraut nur der Konsole.
3. `update restart` beendet den Server sauber mit Exit-Code 75. Der Starter installiert das Update in `server.jar`, legt die alte JAR in `.qavlen-updates/backups` ab und startet die neue Version. `/version` zeigt sie.

Läuft der Server aus einer IDE, gibt es keine JAR. Updates sind dann mit einer Meldung abgeschaltet, alles andere funktioniert.
