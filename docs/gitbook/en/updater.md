---
icon: arrows-rotate
---

# Updater

`qavlen-updater` checks for new releases on **Modrinth, GitHub Releases, Hangar** or a release source you provide. It runs in any JVM application. Downloading and staging are **opt-in**: nothing is downloaded or installed unless you configure it.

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

The module uses [`qavlen-network`](network.md) for HTTP and JSON. Its public API only uses JDK types.

## Check for updates

Use `UpdateChecker` for check-only behavior.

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

The installed version is a plain string: on Paper use `pluginMeta.version`, on Velocity the version from `@Plugin`, elsewhere your build's version.

## Providers

| Provider | Factory | Project |
| --- | --- | --- |
| Modrinth | `UpdateChecker.modrinth(projectId, version)` | slug (`my-plugin`) or id |
| GitHub Releases | `UpdateChecker.github(repository, version)` | `owner/repo` |
| Hangar | `UpdateChecker.hangar(project, version)` | `owner/slug` or slug |
| HTTP release feed | `UpdateChecker.http(uri, version)` | trusted HTTPS URL |
| Custom | `UpdateChecker.provider(provider, version)` | your `UpdateProvider` |

{% hint style="info" %}
**GitHub rate limit:** 60 requests per hour and address. For more, or for private repositories, pass a token with `githubToken { System.getenv("MY_PLUGIN_GITHUB_TOKEN") }`.
{% endhint %}

- **Modrinth:** only listed versions count. `version_type` (`release`, `beta`, `alpha`) decides the channel.
- **GitHub:** the tag (`v1.2.0`) is the version. Drafts are skipped and pre-releases count as betas. `minecraftVersion` is ignored.
- **Hangar:** only public versions count. Channel names containing `alpha`, `snapshot`, `dev` or `nightly` count as alphas.

## Version comparison

`SemanticVersion` compares versions by their numbers, never as text, so `1.10.0` is newer than `1.9.0`.

## Automatic updates on Paper and Folia

`PaperUpdates` is the **easy way** to keep a Paper or Folia plugin up to date. It takes the installed version from your `plugin.yml`, finds your plugin's own JAR and uses Paper's normal update folder, so you never have to replace files by hand.

{% hint style="info" %}
Select `platform("paper")` and `modules { updater() }` (Gradle) or add `qavlen-updater` (Maven). `PaperUpdates` lives in the package `de.quadrixyt.qavlen.updater.paper`.
{% endhint %}

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
class MyPlugin : JavaPlugin() {
    private var updates: UpdateWorkflow? = null

    override fun onEnable() {
        val checkerOptions = UpdateOptions.builder()
            .assetPattern("""MyPlugin-.+\.jar""")   // which release file is the plugin
            .build()

        updates = PaperUpdates.github(this, "owner/my-plugin", checkerOptions) { options ->
            options.autoDownload(true)                  // download new releases
                .installOnRestart(true)                 // stage them for the next restart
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
            .assetPattern("MyPlugin-.+\\.jar")        // which release file is the plugin
            .build();

        updates = PaperUpdates.github(this, "owner/my-plugin", checkerOptions, options -> {
            options.autoDownload(true)                  // download new releases
                .installOnRestart(true)                 // stage them for the next restart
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

### What happens

1. **Check:** every `checkInterval` the workflow asks GitHub Releases for a newer version than the one in your `plugin.yml`.
2. **Download:** with `autoDownload(true)` the matching release file (`assetPattern`) is downloaded into your plugin's data folder (`.qavlen-updates`).
3. **Validate:** before anything is staged, the file is checked to be a plugin JAR for **this** plugin, for the version and the server it runs on (including Folia).
4. **Stage:** with `installOnRestart(true)` the JAR is copied into Paper's update folder (`settings.update-folder`). The log says `Staged an update for the next regular server start`.
5. **Replace:** on the **next regular restart** Paper replaces the old JAR with the new one. Nobody has to touch `plugins/`.
6. **Verify:** after the restart Qavlen confirms the new version is installed (`Verified installed update ...`). A copy of the replaced JAR stays in the backup folder, here the last 3.

{% hint style="warning" %}
**Nothing happens by default.** Without `autoDownload(true)` and `installOnRestart(true)` the workflow only checks. The update is applied at the next regular restart, never while the server runs. If Paper's update folder is disabled (`settings.update-folder`), staging fails with a clear error.
{% endhint %}

### Other sources and your own JAR

- Use `PaperUpdates.workflow(plugin, checker) { ... }` with any other [provider](#providers) (Modrinth, Hangar, HTTP feed). The checker's version must match your installed plugin version.
- `PaperUpdates.stageLocal(plugin, jar)` validates a JAR you already have on disk and stages it for the next restart. It does disk I/O right away and you must trust the source of the file.

### Checking only

If you only want to tell admins that an update exists, use `UpdateChecker` from above and do not enable `autoDownload`.

## Other platforms

Velocity, Minestom and JDA have no Paper update folder. The workflow writes a **stage manifest** (`<artifactName>.qavlen-update.properties` in the staging directory). Run the installer from your launcher as a **separate Java process after the JVM has exited** and before it starts again:

```text
java -cp "<updater-classpath>" de.quadrixyt.qavlen.updater.UpdateInstallerMain "<manifest>" "<installation-root>" "<expected-target>"
```

Use the path separator of your operating system in the classpath, and keep staging, backup, target and manifest in locations your deployment user can write. Immutable Docker images need a launcher or volume that survives restarts.
