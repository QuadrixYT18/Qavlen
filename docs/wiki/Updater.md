# Updates

**Deutsch** · [English](Updater-EN.md)

Der Updater prüft Releases von GitHub, Modrinth, Hangar oder einer eigenen Quelle. Downloads und Installation sind optional. Paper kann geprüfte Dateien im Update-Verzeichnis bereitstellen. Andere Plattformen benötigen für die Installation einen externen Launcher.

## Releases prüfen

`UpdateChecker` liefert Metadaten ohne Änderung der Installation. Wähle die Quelle und die installierte Version. Für regelmäßige Prüfungen und Downloads nutze `UpdateWorkflow`.

### Installation

Wähle im Gradle-Plugin `updater()`. Das Modul verwendet den HTTP-Client von Qavlen. Schließe Checker und Workflow beim Herunterfahren.

```kotlin
repositories { mavenCentral(); maven("https://jitpack.io") }
dependencies {
    implementation(platform("com.github.QuadrixYT18.Qavlen:qavlen-bom:v0.6.5"))
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-updater")
}
```

### Verwendung

Auf Paper liefert `pluginMeta.version` die installierte Version. Erzeuge den Checker mit der passenden Factory und prüfe asynchron, wenn der Aufrufer ein Serverthread ist.

```kotlin
val checker = UpdateChecker.modrinth("my-plugin", pluginMeta.version) {
    platform("paper")
    minecraftVersion("26.3")
}

checker.checkAsync().thenAccept { result ->
    when (result) {
        is UpdateResult.Available -> logger.info("Update ${result.latestVersion}: ${result.releaseUrl}")
        is UpdateResult.UpToDate -> logger.info("Up to date")
        is UpdateResult.Failed -> logger.warning("Update check failed: ${result.reason}")
    }
}

// in onDisable
checker.close()
```

```java
UpdateChecker checker = UpdateChecker.modrinth("my-plugin", getPluginMeta().getVersion(),
    UpdateOptions.builder().platform("paper").minecraftVersion("26.3").build());

checker.checkAsync().thenAccept(result -> {
    if (result instanceof UpdateResult.Available update) {
        getLogger().info("Update " + update.getLatestVersion() + ": " + update.getReleaseUrl());
    } else if (result instanceof UpdateResult.Failed failed) {
        getLogger().warning("Update check failed: " + failed.getReason());
    }
});
```

### Quellen

`github` erwartet `owner/repo`, `modrinth` eine Projekt-ID oder einen Slug, `hangar` einen Projektnamen. Mit `http` kannst du einen vertrauenswürdigen HTTPS-Feed verwenden, der ein Release-Array oder ein Objekt mit `releases` liefert. Jede Version benötigt `version` und `releaseUrl`. Für Downloads kommen `downloadUrl` und `artifactName` hinzu. `provider` bindet eine eigene Quelle ein. Bei mehreren JARs wähle das passende Artefakt über ein Muster.

| Anbieter | Factory | Projekt | Endpunkt |
| --- | --- | --- | --- |
| Modrinth | `UpdateChecker.modrinth(projectId, version)` | Slug (`my-plugin`) oder ID | `GET https://api.modrinth.com/v2/project/{id}/version` |
| GitHub Releases | `UpdateChecker.github(repository, version)` | `owner/repo` | `GET https://api.github.com/repos/{owner}/{repo}/releases` |
| Hangar | `UpdateChecker.hangar(project, version)` | `owner/slug` oder Slug | `GET https://hangar.papermc.io/api/v1/projects/{project}/versions` |
| HTTP-Release-Feed | `UpdateChecker.http(uri, version)` | Vertrauenswürdige HTTPS-URL | Eigener Release-Feed |
| Eigener Code | `UpdateChecker.provider(provider, version)` | Implementierung von `UpdateProvider` | Von der Anwendung bereitgestellt |

### Versionsvergleich

`SemanticVersion` vergleicht numerisch, sodass 1.10.0 nach 1.9.0 kommt. Ein führendes v und Build-Metadaten werden ignoriert. Vorabversionen werden von Snapshot über Alpha, Beta und RC bis zur finalen Version sortiert. Unvergleichbare Versionen ergeben einen Fehler, sofern die Texte nicht identisch sind.

```kotlin
SemanticVersion.compare("1.10.0", "1.9.0")   // 1
SemanticVersion.compare("1.2.0-rc.1", "1.2.0") // negative
SemanticVersion.compare("latest", "1.0.0")   // null
```

### Kanäle und Kompatibilität

Standardmäßig werden stabile Releases berücksichtigt. `BETA` schließt Vorabversionen ein, `ALPHA` zusätzlich Alpha und Snapshots. Mit Plattform und Minecraft-Version filterst du unterstützte Releases, sofern die Quelle diese Angaben bereitstellt. GitHub liefert keine Minecraft-Metadaten. Setze einen aussagekräftigen User-Agent und passende Zeitlimits.

| Option | Standard | Wirkung |
| --- | --- | --- |
| `channel(UpdateChannel.STABLE)` | `STABLE` | `BETA` ergänzt Betas und Release-Kandidaten, `ALPHA` zusätzlich Alphas und Snapshots. Die Versionsbezeichnung zählt auch bei abweichender Einstufung des Anbieters. |
| `platform("paper")` | Beliebig | Unterstützt Paper, Purpur, Folia, Spigot, Bukkit, Velocity, Waterfall und BungeeCord. Paper akzeptiert auch Spigot und Bukkit, Purpur auch Paper und Waterfall auch BungeeCord. |
| `minecraftVersion("26.3")` | Beliebig | Nur Versionen mit genau dieser Angabe. |
| `cacheDuration(Duration)` | 30 Minuten | Dauer der Wiederverwendung erfolgreicher Ergebnisse. |
| `timeout(Duration)` | 10 Sekunden | Pro Anfrage. |
| `userAgent(String)` | Nennt Qavlen und das Projekt | Identifiziere dein Plugin, etwa `MyPlugin/1.0 (contact@example.com)`. |

### Asynchrone Prüfungen

`checkAsync()` blockiert den Aufrufer nicht. Rückrufe laufen auf HTTP-Threads. Wechsle vor Zugriff auf Spieler oder Welten zum zuständigen Plattform-Scheduler. Gleichzeitige Prüfungen teilen sich eine Anfrage. Fehler werden als `UpdateResult.Failed` geliefert.

### Cache und Anfragelimits

Erfolgreiche Ergebnisse bleiben standardmäßig 30 Minuten im Cache. `invalidate()` leert ihn. ETags ermöglichen bedingte Anfragen. Bei einem Limit wird bis `retryAfter` nicht erneut angefragt. Temporäre Serverfehler 502, 503 und 504 werden einmal wiederholt.

### Ergebnisse und Fehler

`Available` enthält die neuere Version und Links, `UpToDate` den aktuellen Stand. `Failed` enthält den Grund und gegebenenfalls den Zeitpunkt für einen erneuten Versuch. Behandle Netzwerkfehler getrennt von einem aktuellen Stand.

| Ergebnis | Bedeutung |
| --- | --- |
| `Available(currentVersion, latestVersion, channel, releaseUrl, downloadUrl, releaseNotes, publishedAt)` | Eine neuere passende Version ist verfügbar. `releaseUrl` führt zur Seite, `downloadUrl` zur Datei oder ist `null`. |
| `UpToDate(currentVersion, latestVersion)` | Die installierte Version ist aktuell oder neuer, etwa ein Entwicklungsbuild. |
| `Failed(currentVersion, reason, cause, retryAfter)` | Netzwerkfehler, Zeitüberschreitung, unbekanntes Projekt, abgelehntes Token, Limit, unerwartete Antwort oder unvergleichbare Versionen. |

### Sicherheit

Verwende vertrauenswürdige HTTPS-Quellen und prüfe nach Möglichkeit SHA-256 oder eine Signatur. Release-Texte sind fremde Daten und sollten als Klartext angezeigt werden. Tokens gehören in die Umgebung. Antworten sind größenbegrenzt.

### Release herunterladen und bereitstellen

`download()` lädt ein ausgewähltes Release, `stage()` legt es für den nächsten Start bereit. Aktiviere `autoDownload` und `installOnRestart` nur bewusst. Die Beispiele verwenden anwendungseigene Verzeichnisse. Prüfe bei mehreren Artefakten das Auswahlmuster. `pendingUpdate()` zeigt den bereitgestellten Stand, `verifyInstallation()` überprüft ihn nach dem Neustart.

```kotlin
val checker = UpdateChecker.github("QuadrixYT18/LandClaim", "1.1.0") {
    assetPattern("""LandClaim-[0-9.]+\.jar""")
}
val updates = updater(checker) {
    artifactName("LandClaim.jar")
    temporaryDirectory(dataDirectory.resolve("download"))
    installDirectory(dataDirectory.resolve("pending"))
    installedArtifact(loadedJar)
    backupDirectory(dataDirectory.resolve("backup"))
    checkInterval(Duration.ofMinutes(30))
    autoDownload(true)
    installOnRestart(true)
}
updates.start()
```

```java
var checker = UpdateChecker.github("QuadrixYT18/LandClaim", "1.1.0",
    UpdateOptions.builder().assetPattern("LandClaim-[0-9.]+\\.jar").build());
var options = UpdateWorkflowOptions.builder()
    .artifactName("LandClaim.jar")
    .temporaryDirectory(dataDirectory.resolve("download"))
    .installDirectory(dataDirectory.resolve("pending"))
    .installedArtifact(loadedJar)
    .backupDirectory(dataDirectory.resolve("backup"), 3)
    .checkInterval(Duration.ofMinutes(30))
    .autoDownload(true)
    .installOnRestart(true)
    .build();
var updates = new UpdateWorkflow(checker, options);
updates.start();
```

### Paper und Folia

Wähle `updater()`. `PaperUpdates.stageLocal(plugin, path)` nimmt auch eine bereits lokal vorhandene JAR-Datei an. Die Methode prüft Pluginname, Hauptklasse, höhere Version, Java- und API-Kompatibilität sowie gegebenenfalls Folia-Unterstützung. Sie sichert die installierte Datei und schreibt in den konfigurierten Paper-Update-Ordner. Der Aufruf führt Dateioperationen synchron aus. Paper ersetzt das Plugin beim nächsten regulären Start. Die Quelle der Datei muss vertrauenswürdig sein. Eine direkte manuelle Installation über `plugins/update` ist ebenfalls möglich.

### Velocity, Minestom und JDA

Der Workflow schreibt ein Manifest. Starte `UpdateInstallerMain` als eigenen Prozess, nachdem die Anwendung beendet wurde und bevor sie neu startet. Der Klassenpfad benötigt den Updater und seine Laufzeitabhängigkeiten. Verwende beschreibbare Verzeichnisse und sichere den bisherigen Stand. Bei unveränderlichen Container-Images empfiehlt sich eine reine Prüfung und ein neues Deployment. Die [Launcher-Anleitung](https://github.com/QuadrixYT18/Qavlen/blob/master/modules/updater/README.md) beschreibt Wiederherstellung und Exitcodes.

```text
java -cp "<updater-classpath>" de.quadrixyt.qavlen.updater.UpdateInstallerMain "<manifest>" "<installation-root>" "<expected-target>"
```
