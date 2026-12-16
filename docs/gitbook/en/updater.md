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

## Installing updates

On **Paper and Folia** the native restart update folder is used. **Velocity, Minestom and JDA** need a launcher that installs the staged file after the JVM exits. Enable downloads and staging explicitly through `UpdateWorkflow`.
