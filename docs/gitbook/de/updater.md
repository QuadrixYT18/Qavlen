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

## Updates installieren

Auf **Paper und Folia** wird der native Update-Ordner beim Neustart genutzt. **Velocity, Minestom und JDA** brauchen einen Launcher, der die bereitgestellte Datei nach dem Ende der JVM installiert. Aktiviere Downloads und Staging ausdrücklich über `UpdateWorkflow`.
