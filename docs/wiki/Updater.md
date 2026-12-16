# Updater

**English** · [Deutsch am Ende der Seite](#deutsch)

Qavlen’s updater checks release sources and can optionally download or stage an update. The API is usable in JVM applications, but installation is platform-dependent: Paper can use its update folder; other launchers install the staged file after the application process exits. Nothing downloads or installs unless you configure that workflow.

## Check releases

`qavlen-updater` checks for new releases on Modrinth, GitHub Releases, Hangar, or a release source supplied by the application. It runs in any JVM application. It also offers opt-in downloads, staging and the Paper integration.

Use `UpdateChecker` for check-only behavior. Enable download or staging explicitly through `UpdateWorkflow`.

### Installation

```kotlin
repositories { mavenCentral(); maven("https://jitpack.io") }
dependencies {
    implementation(platform("com.github.QuadrixYT18.Qavlen:qavlen-bom:v0.6.2"))
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-updater")
}
```

The module uses `qavlen-network` for HTTP and JSON. Its public API only uses JDK types.

### Usage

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

The installed version is a plain string. On Paper use `pluginMeta.version`, on Velocity the version from `@Plugin`, and elsewhere your build's version.

### Providers

| Provider | Factory | Project | Endpoint |
| --- | --- | --- | --- |
| Modrinth | `UpdateChecker.modrinth(projectId, version)` | slug (`my-plugin`) or id | `GET https://api.modrinth.com/v2/project/{id}/version` |
| GitHub Releases | `UpdateChecker.github(repository, version)` | `owner/repo` | `GET https://api.github.com/repos/{owner}/{repo}/releases` |
| Hangar | `UpdateChecker.hangar(project, version)` | `owner/slug` or slug | `GET https://hangar.papermc.io/api/v1/projects/{project}/versions` |
| HTTP release feed | `UpdateChecker.http(uri, version)` | Trusted HTTPS URL | Your release feed |
| Custom code | `UpdateChecker.provider(provider, version)` | `UpdateProvider` implementation | Supplied by your application |

Each factory also takes `UpdateOptions` (Java) or a configuration block (Kotlin).

An HTTP feed responds with a JSON array, or an object containing a `releases` array. Every release has `version` and `releaseUrl`. Include `downloadUrl` and `artifactName` for installable releases, and optionally `channel`, `publishedAt`, `releaseNotes`, `sha256`, `platforms`, and `minecraftVersions`. Serve the feed and download over HTTPS.

**Modrinth.**
- **Versions:** only listed versions count. `version_type` (`release`, `beta`, `alpha`) decides the channel.
- **Filters:** the platform and Minecraft version are sent as the `loaders` and `game_versions` filters and checked again on each version.
- **Links:** the release page is the version page on modrinth.com; the download is the primary file.
- **Release notes:** the version's changelog.

**GitHub Releases.**
- **Versions:** the tag (`v1.2.0`) is the version. Drafts are skipped; pre-releases count as betas.
- **Links:** the release page is the release on github.com. Use a filename pattern to identify the intended download artifact when a release contains multiple builds.
- **Release notes:** the release body.
- **No Minecraft filter:** GitHub releases carry no Minecraft metadata, so `minecraftVersion` is ignored.
- **Rate limit:** GitHub allows 60 requests per hour and address. For more, or for private repositories, pass a token: `githubToken { System.getenv("MY_PLUGIN_GITHUB_TOKEN") }`. It is read for each request and never stored, logged or included in results.

**Hangar.**
- **Versions:** only public versions count. Versions are read page by page (25 per page, at most 4 pages) until one of the configured channel appears.
- **Channels:** they are named by the author. Names containing `alpha`, `snapshot`, `dev` or `nightly` count as alphas; names containing `beta`, `rc` or `pre`, and channels flagged unstable, count as betas; all others count as stable.
- **Platforms:** Hangar knows `PAPER`, `VELOCITY` and `WATERFALL`. The Minecraft version is checked against the version list Hangar keeps per platform; for Velocity those are Velocity versions such as `3.4`.
- **Project names:** with only a slug, the owner is looked up once to build links to version pages.

### Version comparison

`SemanticVersion` compares versions by their numbers, never as text, so `1.10.0` is newer than `1.9.0`:

- **Prefix and build metadata:** a leading `v` and build metadata after `+` are ignored. Missing numbers count as `0` (`1.2` equals `1.2.0`).
- **Pre-release markers:** `snapshot`, `dev`, `nightly` < `alpha` (`a`) < `beta` (`b`) < `pre`, `preview` < `rc`, `cr` < release. A number may follow each marker: `1.2.0-SNAPSHOT` < `1.2.0-beta.1` < `1.2.0-beta.2` < `1.2.0-rc.1` < `1.2.0`.
- **Other labels:** platform suffixes such as `5.5.71-velocity` or `2.0.0-paper` do not change the order. `5.5.71-velocity` equals `5.5.71`.
- **Not comparable:** versions that do not start with a number, such as `latest` or a commit hash.

When the installed or the newest published version cannot be compared, the check reports `UpdateResult.Failed` with both versions in the reason, never `UpToDate`. If both texts are identical, it is up to date.

```kotlin
SemanticVersion.compare("1.10.0", "1.9.0")   // 1
SemanticVersion.compare("1.2.0-rc.1", "1.2.0") // negative
SemanticVersion.compare("latest", "1.0.0")   // null
```

### Release channels and compatibility

| Option | Default | Effect |
| --- | --- | --- |
| `channel(UpdateChannel.STABLE)` | `STABLE` | `BETA` adds betas and release candidates, `ALPHA` adds alphas and snapshots. A version whose name marks a pre-release (`2.0.0-beta.1`) counts as one even if the provider calls it a release. |
| `platform("paper")` | any | `paper`, `purpur`, `folia`, `spigot`, `bukkit`, `velocity`, `waterfall` or `bungeecord`. Paper also accepts versions for Spigot and Bukkit, Purpur those for Paper, Waterfall those for BungeeCord. |
| `minecraftVersion("26.3")` | any | Only versions that list exactly this version. |
| `cacheDuration(Duration)` | 30 minutes | How long a successful result is reused. |
| `timeout(Duration)` | 10 seconds | Per request. |
| `userAgent(String)` | names Qavlen and the project | Identify your plugin, as Modrinth asks: `MyPlugin/1.0 (contact@example.com)`. |

The newest version is the highest comparable version that passes the filters. If none passes, the result is `UpToDate` with `latestVersion = null`.

### Asynchronous checks

- **Non-blocking:** `checkAsync()` never blocks. Requests run on the HTTP client's threads, and so do callbacks; switch to the server thread before touching players or worlds. `check()` waits for the result and must not run on a server's main thread.
- **Shared requests:** concurrent checks share one request. Cancelling a returned future stops only that caller's wait.
- **No exceptions:** the future never completes exceptionally. Every problem is an `UpdateResult.Failed`.
- **Closing:** call `close()` when the plugin is disabled.

### Caching and rate limits

- **Result cache:** a successful result is reused for `cacheDuration`, so running a command often does not send requests. `invalidate()` forgets it.
- **Revalidation:** responses with an `ETag` (GitHub, Hangar) are requested again with `If-None-Match`. An unchanged list comes back as `304 Not Modified` and is reused.
- **Rate limits:** a `429`, or GitHub's `403` without remaining requests, becomes `Failed` with `retryAfter`, read from `Retry-After` or `X-RateLimit-Reset`. Until then the checker sends no request and returns that failure. Waits are capped at one day.
- **Retries:** server errors `502`, `503` and `504` are retried once. Other failures are not retried and not cached.

### Results and errors

| Result | Meaning |
| --- | --- |
| `Available(currentVersion, latestVersion, channel, releaseUrl, downloadUrl, releaseNotes, publishedAt)` | A newer suitable version exists. `releaseUrl` is the page for people; `downloadUrl` is the file, or `null`. |
| `UpToDate(currentVersion, latestVersion)` | The installed version is the newest, or newer (for example a development build). |
| `Failed(currentVersion, reason, cause, retryAfter)` | Network error, timeout, unknown project (`404`), rejected token, rate limit, unexpected response or versions that cannot be compared. |

Network errors are never reported as up to date. Reasons name the provider and project but never contain headers or tokens.

### Security

- **Provider requests:** official providers send requests to their API hosts over HTTPS. Configure a trusted endpoint when supplying your own provider.
- **Bounded responses:** responses larger than 8 MiB are rejected. Links in results are `https` URLs or absent.
- **Untrusted release notes:** they are third-party text, often Markdown. Show them as plain text and never parse them as MiniMessage, HTML or commands.
- **Check-only:** results contain metadata and links. Showing an update message leaves the installation untouched.

### Download and stage a release

A check can be followed by `download()` and `stage(downloaded)`, or you can opt in to periodic checks and staging:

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

In the examples, `dataDirectory` and `loadedJar` are application-owned paths. Close the workflow on shutdown and close a check-only checker when its owner shuts down. Use `pendingUpdate()` to inspect the staged release and `installedUpdate()` or `verifyInstallation(...)` after startup to check which release is running.

Use a release asset selector if a repository publishes multiple JARs. Configure a trusted SHA-256 digest or a signature validator when the publisher provides one. For a detached signature, pass `UpdateArtifactValidator.detachedSignature(trustedPublicKey, signatureBytes)` to `validator(...)`. The digest recorded for a download detects modifications between staging and installation. Use a release validator to enforce your platform's plugin identity and version.

Load provider settings, the opt-in flags, artifact selector, and check interval from Qavlen Config or your application's existing configuration. For commands, use `check()` or `pendingUpdate()` and present their result through your own command permissions and Adventure messages. Schedule Bukkit or Folia player and world interactions on the appropriate scheduler before acting on an update callback.

### Paper and Folia

Select `platform("paper")` and `modules { updater() }`, or add `qavlen-updater` directly. The adapter stages the validated release under Paper's configured `settings.update-folder` and verifies the installed release when the plugin starts again.

Paper 26.3 build 256 matches the staged JAR by plugin descriptor name. It copies the update over the installed artifact during server startup and uses the staged filename for the installed artifact. If `plugins/LandClaim-1.1.0.jar` and `plugins/update/LandClaim-1.2.0.jar` exist, the expected result after a regular restart is `plugins/LandClaim-1.2.0.jar`. Qavlen checks the destination for a conflicting sibling before staging. See the [Paper and Folia updater demos](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/consumer/updater).

### Velocity, Minestom and JDA

The workflow writes a stage manifest. By default it is `<artifactName>.qavlen-update.properties` in the staging directory. In your launcher, run the installer as a separate Java process **after the JVM running the application exits** and before starting it again. The installer classpath must contain `qavlen-updater` and its runtime dependencies.

```text
java -cp "<updater-classpath>" de.quadrixyt.qavlen.updater.UpdateInstallerMain "<manifest>" "<installation-root>" "<expected-target>"
```

Use the path separator for your OS in the Java classpath. Launch with the same Java requirement as the library. Keep the staging, backup, target, and manifest in locations writable by your deployment user. If the deployment uses immutable Docker images or a read-only filesystem, keep the workflow check-only and deploy a new image with the desired version. See the [launcher integration guide](https://github.com/QuadrixYT18/Qavlen/blob/master/modules/updater/README.md) for POSIX shell and Windows examples, exit codes, and recovery.

## Deutsch

Der Updater prüft Releases von Modrinth, GitHub, Hangar oder einer eigenen Quelle. Updates werden nicht automatisch heruntergeladen oder installiert: Nutze `UpdateChecker` nur für Versionsprüfungen und aktiviere Downloads oder Staging ausdrücklich über `UpdateWorkflow`. Die API ist JVM-weit nutzbar, die Installation hängt aber von der Plattform ab. Paper kann geprüfte JARs in seinen Update-Ordner legen. Bei Velocity, Minestom oder eigenen Launchern muss ein separater Prozess die Datei nach dem Beenden der Anwendung installieren und anschließend neu starten. Bewahre Manifest, Backup und Zielverzeichnis in beschreibbaren Pfaden auf und prüfe Downloads per Digest oder Signatur, wenn der Herausgeber dies unterstützt. Für unveränderliche Docker-Images solltest du die Anwendung aktualisieren und ein neues Image deployen.
