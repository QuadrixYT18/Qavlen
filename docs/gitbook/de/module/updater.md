---
icon: arrows-rotate
---

# Updater

`qavlen-updater` prüft **Modrinth, GitHub Releases, Hangar** oder eine eigene Release-Quelle auf neue Versionen. Es läuft in jeder JVM-Anwendung. Download und Staging sind **optional**: Nichts wird heruntergeladen oder installiert, solange du es nicht konfigurierst.

## Installation

{% tabs %}
{% tab title="build.gradle.kts" %}
```kotlin
qavlen {
    modules { updater() }
}
```
{% endtab %}

{% tab title="build.gradle" %}
```groovy
qavlen {
    modules { updater() }
}
```
{% endtab %}

{% tab title="pom.xml" %}
```xml
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-updater</artifactId>
</dependency>
```
{% endtab %}
{% endtabs %}

Das Modul nutzt [`qavlen-network`](network.md) für HTTP und JSON. Seine öffentliche API verwendet nur JDK-Typen.

## Nach Updates suchen

Nutze `UpdateChecker` für reine Prüfung.

{% tabs %}
{% tab title="Kotlin" %}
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
{% endtab %}

{% tab title="Java" %}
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
{% endtab %}
{% endtabs %}

Die installierte Version ist ein einfacher String: Auf Paper nimmst du `pluginMeta.version`, auf Velocity die Version aus `@Plugin`, sonst die Version deines Builds.

## Anbieter

| Anbieter | Factory | Projekt |
| --- | --- | --- |
| Modrinth | `UpdateChecker.modrinth(projectId, version)` | Slug (`my-plugin`) oder ID |
| GitHub Releases | `UpdateChecker.github(repository, version)` | `owner/repo` |
| Hangar | `UpdateChecker.hangar(project, version)` | `owner/slug` oder Slug |
| HTTP-Release-Feed | `UpdateChecker.http(uri, version)` | vertrauenswürdige HTTPS-URL |
| Eigener | `UpdateChecker.provider(provider, version)` | dein `UpdateProvider` |

{% hint style="info" %}
**GitHub-Ratenlimit:** 60 Anfragen pro Stunde und Adresse. Für mehr, oder für private Repositories, übergibst du ein Token mit `githubToken { System.getenv("MY_PLUGIN_GITHUB_TOKEN") }`.
{% endhint %}

- **Modrinth:** Nur gelistete Versionen zählen. `version_type` (`release`, `beta`, `alpha`) bestimmt den Kanal.
- **GitHub:** Der Tag (`v1.2.0`) ist die Version. Entwürfe werden übersprungen, Vorabversionen zählen als Beta. `minecraftVersion` wird ignoriert.
- **Hangar:** Nur öffentliche Versionen zählen. Kanalnamen mit `alpha`, `snapshot`, `dev` oder `nightly` gelten als Alpha.

## Versionsvergleich

`SemanticVersion` vergleicht Versionen nach ihren Zahlen, nie als Text. `1.10.0` ist also neuer als `1.9.0`.

## Automatische Updates auf Paper und Folia

`PaperUpdates` ist der **einfache Weg**, ein Paper- oder Folia-Plugin aktuell zu halten. Es nimmt die installierte Version aus deiner `plugin.yml`, findet die eigene JAR deines Plugins und nutzt Papers normalen Update-Ordner. Du musst also nie Dateien von Hand austauschen.

{% hint style="info" %}
Wähle `platform("paper")` und `modules { updater() }` (Gradle) oder füge `qavlen-updater` hinzu (Maven). `PaperUpdates` liegt im Paket `de.quadrixyt.qavlen.updater.paper`.
{% endhint %}

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
class MyPlugin : JavaPlugin() {
    private var updates: UpdateWorkflow? = null

    override fun onEnable() {
        val checkerOptions = UpdateOptions.builder()
            .assetPattern("""MyPlugin-.+\.jar""")   // welche Release-Datei das Plugin ist
            .build()

        updates = PaperUpdates.github(this, "owner/my-plugin", checkerOptions) { options ->
            options.autoDownload(true)                  // neue Releases herunterladen
                .installOnRestart(true)                 // für den nächsten Neustart bereitstellen
                .checkInterval(Duration.ofMinutes(30))
                .backupDirectory(dataPath.resolve("update-backups"), 3)
        }.also(UpdateWorkflow::start)
    }

    override fun onDisable() {
        updates?.close()
        updates = null
    }
}
```
{% endtab %}

{% tab title="Java" %}
```java
public final class MyPlugin extends JavaPlugin {
    private UpdateWorkflow updates;

    @Override
    public void onEnable() {
        UpdateOptions checkerOptions = UpdateOptions.builder()
            .assetPattern("MyPlugin-.+\\.jar")        // welche Release-Datei das Plugin ist
            .build();

        updates = PaperUpdates.github(this, "owner/my-plugin", checkerOptions, options -> {
            options.autoDownload(true)                  // neue Releases herunterladen
                .installOnRestart(true)                 // für den nächsten Neustart bereitstellen
                .checkInterval(Duration.ofMinutes(30))
                .backupDirectory(getDataPath().resolve("update-backups"), 3);
        });
        updates.start();
    }

    @Override
    public void onDisable() {
        if (updates != null) {
            updates.close();
            updates = null;
        }
    }
}
```
{% endtab %}
{% endtabs %}

### Was passiert

1. **Prüfen:** Alle `checkInterval` fragt der Workflow GitHub Releases nach einer neueren Version als der in deiner `plugin.yml`.
2. **Herunterladen:** Mit `autoDownload(true)` wird die passende Release-Datei (`assetPattern`) in den Datenordner deines Plugins geladen (`.qavlen-updates`).
3. **Validieren:** Bevor etwas bereitgestellt wird, wird geprüft, dass die Datei eine Plugin-JAR für **dieses** Plugin ist, passend zur Version und zum Server, auf dem sie läuft (auch Folia).
4. **Bereitstellen:** Mit `installOnRestart(true)` wird die JAR in Papers Update-Ordner (`settings.update-folder`) kopiert. Im Log steht `Staged an update for the next regular server start`.
5. **Ersetzen:** Beim **nächsten regulären Neustart** ersetzt Paper die alte JAR durch die neue. Niemand muss `plugins/` anfassen.
6. **Prüfen:** Nach dem Neustart bestätigt Qavlen, dass die neue Version installiert ist (`Verified installed update ...`). Eine Kopie der ersetzten JAR bleibt im Backup-Ordner, hier die letzten 3.

{% hint style="warning" %}
**Standardmäßig passiert nichts.** Ohne `autoDownload(true)` und `installOnRestart(true)` prüft der Workflow nur. Das Update wird beim nächsten regulären Neustart angewendet, nie während der Server läuft. Ist Papers Update-Ordner deaktiviert (`settings.update-folder`), schlägt das Bereitstellen mit einer klaren Fehlermeldung fehl.
{% endhint %}

### Andere Quellen und eigene JAR

- Nutze `PaperUpdates.workflow(plugin, checker) { ... }` mit jedem anderen [Anbieter](#anbieter) (Modrinth, Hangar, HTTP-Feed). Die Version des Checkers muss zur installierten Plugin-Version passen.
- `PaperUpdates.stageLocal(plugin, jar)` validiert eine JAR, die du schon auf der Platte hast, und stellt sie für den nächsten Neustart bereit. Es schreibt sofort auf die Platte, und du musst der Quelle der Datei vertrauen.

### Nur prüfen

Willst du Admins nur mitteilen, dass es ein Update gibt, nutzt du den `UpdateChecker` von oben und aktivierst `autoDownload` nicht.

## Automatische Updates für Minestom und andere Anwendungen

`StandaloneUpdates` ist der einfache Weg, eine Anwendung zu aktualisieren, die aus **ihrer eigenen JAR** läuft, etwa einen Minestom-Server oder einen Discord-Bot. Eine laufende JVM kann ihre eigene JAR nicht ersetzen, deshalb liefert Qavlen einen kleinen **Starter** mit, den `UpdateLauncher`. Er installiert ein bereitgestelltes Update, startet deine Anwendung und startet sie auf Wunsch neu.

{% hint style="info" %}
Wähle `modules { updater() }` (Gradle) oder füge `qavlen-updater` hinzu (Maven). Beide Klassen liegen in `de.quadrixyt.qavlen.updater`: `standalone.StandaloneUpdates` und `launcher.UpdateLauncher`. Deine Anwendung muss eine ausführbare JAR mit `Main-Class` sein („Fat JAR“). Das Qavlen-Gradle-Plugin baut sie für Minestom.
{% endhint %}

### 1. In deiner Anwendung

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
fun main() {
    val server = MinecraftServer.init()

    val updates = StandaloneUpdates.github(
        Main::class.java, "owner/my-server", BuildInfo.VERSION,
        onEvent = { event ->
            if (event.state == UpdateState.READY_TO_INSTALL) println("Update ${event.detail} ist bereit, starte neu zum Installieren")
        },
    ) { options ->
        options.autoDownload(true).installOnRestart(true).checkInterval(Duration.ofHours(1))
    }
    updates.start()

    server.start("0.0.0.0", 25565)
}

// wenn du ein bereitgestelltes Update anwenden willst, zum Beispiel aus einem /update-Befehl
fun restartToUpdate() {
    MinecraftServer.stopCleanly()
    exitProcess(UpdateLauncher.RESTART_EXIT_CODE)
}
```
{% endtab %}

{% tab title="Java" %}
```java
public static void main(String[] args) {
    MinecraftServer server = MinecraftServer.init();

    UpdateWorkflow updates = StandaloneUpdates.github(
        Main.class, "owner/my-server", BuildInfo.VERSION,
        UpdateOptions.defaults(),
        event -> {
            if (event.getState() == UpdateState.READY_TO_INSTALL) {
                System.out.println("Update " + event.getDetail() + " ist bereit, starte neu zum Installieren");
            }
        },
        options -> options.autoDownload(true).installOnRestart(true).checkInterval(Duration.ofHours(1)));
    updates.start();

    server.start("0.0.0.0", 25565);
}

// wenn du ein bereitgestelltes Update anwenden willst, zum Beispiel aus einem /update-Befehl
static void restartToUpdate() {
    MinecraftServer.stopCleanly();
    System.exit(UpdateLauncher.RESTART_EXIT_CODE);
}
```
{% endtab %}
{% endtabs %}

Das erste Argument ist irgendeine Klasse deiner Anwendung, daran findet Qavlen deine JAR. `BuildInfo.VERSION` steht für die Version deines Builds, die Gradle zum Beispiel in eine Konstante schreibt.

### 2. Über den Starter starten

Mit dem Qavlen-Gradle-Plugin und `platform("minestom")` baut `./gradlew shadowJar qavlenLauncherJars` beide Teile:

- `build/libs/<Projekt>-all.jar` ist deine Anwendung als eine ausführbare JAR. Das Plugin wendet für Minestom Shadow an und nimmt die `Main-Class` aus `application { mainClass }` (oder `qavlen { minestomMainClass }`).
- `build/qavlen/launcher/` enthält den Updater und seine Bibliotheken. Den Ordner änderst du mit `qavlen { launcherDirectory.set(...) }`.

Kopiere beides auf dem Server nebeneinander, zum Beispiel `server.jar` und `launcher/`. Halte den Starter-Ordner **getrennt von deiner Anwendungs-JAR**, denn eine JVM, die die Anwendungs-JAR geöffnet hat, verhindert unter Windows das Ersetzen. Starte den Server dann mit dem Starter statt mit `java -jar`:

```text
java -cp "launcher/*" de.quadrixyt.qavlen.updater.launcher.UpdateLauncher --app server.jar --jvm -Xmx2G -- --irgendein-app-argument
```

Alles nach `--` geht an deine Anwendung, jedes `--jvm` ist eine Java-Option. Der Starter läuft weiter, solange dein Server läuft. Mit `--java <Befehl>` wählst du eine bestimmte Java-Installation.

Ein vollständiger, lauffähiger Server mit `/version` und `/update check|restart` liegt im Repository: [`examples/consumer/minestom-updater`](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/consumer/minestom-updater).

### Was passiert

1. **Prüfen und laden:** Der Workflow sucht ein neueres Release, lädt die passende Datei und prüft, dass sie eine **neuere Version derselben Anwendung** ist (gleiche `Main-Class`).
2. **Bereitstellen:** Die Datei wird in `updates/` neben deiner JAR kopiert, ein Manifest landet in `.qavlen-updates/`.
3. **Neustart:** Dein Code beendet die Anwendung mit `UpdateLauncher.RESTART_EXIT_CODE` (75).
4. **Installieren:** Der Starter sieht das Manifest, prüft Datei und Hashes, ersetzt `server.jar` und legt die alte in `.qavlen-updates/backups` ab.
5. **Starten:** Der Starter startet die neue Version. Nach dem Start bestätigt `StandaloneUpdates` die installierte Version.

{% hint style="warning" %}
**Der Starter lässt dich nie ohne Server zurück.** Lässt sich ein Update nicht installieren (falscher Hash, veränderte JAR, gesperrte Datei), nennt er den Grund und startet die Version, die du schon hast. Verlangt deine Anwendung fünfmal innerhalb weniger Sekunden einen Neustart, hört der Starter auf, statt endlos zu laufen. In einer IDE gibt es keine JAR, deshalb lehnt `StandaloneUpdates` dort mit einer klaren Meldung ab. Updates funktionieren nur für die gepackte Anwendung.
{% endhint %}

## Andere Plattformen

Velocity und JDA haben keinen Paper-Update-Ordner, und für einen eigenen Launcher arbeitet der Workflow wie oben bei Minestom. Der Workflow schreibt ein **Stage-Manifest** (`<artifactName>.qavlen-update.properties` im Staging-Ordner). Starte den Installer aus deinem Launcher als **eigenen Java-Prozess, nachdem die JVM beendet ist** und bevor sie wieder startet:

```text
java -cp "<updater-classpath>" de.quadrixyt.qavlen.updater.UpdateInstallerMain "<manifest>" "<installation-root>" "<expected-target>"
```

Nutze im Classpath das Pfadtrennzeichen deines Betriebssystems und halte Staging, Backup, Ziel und Manifest an Orten, die dein Deployment-Nutzer beschreiben darf. Unveränderliche Docker-Images brauchen einen Launcher oder ein Volume, das Neustarts überlebt.
