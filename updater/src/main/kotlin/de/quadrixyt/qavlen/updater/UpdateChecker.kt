package de.quadrixyt.qavlen.updater

import java.net.URI
import java.time.Clock
import java.time.Instant
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionException
import java.util.concurrent.atomic.AtomicReference

/**
 * Checks whether a newer version of your plugin or application is published on Modrinth, GitHub Releases or Hangar.
 *
 * ```kotlin
 * val checker = UpdateChecker.modrinth("my-plugin", pluginMeta.version) { platform("paper"); minecraftVersion("26.3") }
 * checker.checkAsync().thenAccept { result ->
 *     if (result is UpdateResult.Available) logger.info("Update available: ${result.latestVersion} ${result.releaseUrl}")
 * }
 * ```
 *
 * Checks run asynchronously on the HTTP client's threads and never block the caller; callbacks run on those threads,
 * so switch to the server thread before touching game objects. A successful result is reused for
 * [UpdateOptions.cacheDuration], and concurrent checks share one request. Failures are not cached, except that no
 * request is sent while a rate limit the provider reported lasts. Unchanged responses are revalidated with `ETag`.
 *
 * Nothing is downloaded or installed: results only contain links. Close the checker when it is no longer needed,
 * for example when the plugin is disabled.
 */
public class UpdateChecker internal constructor(
    private val source: ReleaseSource,
    /** The installed version, compared with the published ones. */
    public val currentVersion: String,
    public val options: UpdateOptions,
    endpoint: URI,
    private val clock: Clock = Clock.systemUTC(),
) : AutoCloseable {
    private val http = UpdateHttp(
        endpoint,
        options.userAgent ?: "Qavlen-Updater (+https://github.com/QuadrixYT18/Qavlen) ${source.description}",
        options.timeout,
        clock,
    )
    private val running = AtomicReference<CompletableFuture<UpdateResult>?>()
    private val selectedReleases = Collections.synchronizedMap(WeakHashMap<UpdateResult.Available, Release>())

    private class Cached(val result: UpdateResult, val until: Instant)

    @Volatile
    private var cached: Cached? = null

    /** A rate limit the provider reported; no request is sent before it ends. */
    @Volatile
    private var limited: UpdateResult.Failed? = null

    /** The result of the last completed check, or `null` before the first one. */
    @Volatile
    public var lastResult: UpdateResult? = null
        private set

    /**
     * Checks for an update. Completes with a cached result when one is still valid, joins a check that is already
     * running, and otherwise asks the provider. The future never completes exceptionally: problems are
     * [UpdateResult.Failed]. Cancelling it only stops waiting for this caller.
     */
    public fun checkAsync(): CompletableFuture<UpdateResult> {
        val now = clock.instant()
        cached?.takeIf { now.isBefore(it.until) }?.let { return CompletableFuture.completedFuture(it.result) }
        limited?.takeIf { now.isBefore(it.retryAfter) }?.let { return CompletableFuture.completedFuture(it) }
        while (true) {
            running.get()?.let { return it.copy() }
            val check = CompletableFuture<UpdateResult>()
            if (running.compareAndSet(null, check)) {
                start(check)
                return check.copy()
            }
        }
    }

    /** Like [checkAsync], but waits for the result. Never call it on a server's main thread. */
    public fun check(): UpdateResult = checkAsync().join()

    /**
     * Forgets the cached result and remembered responses, so the next check asks the provider for everything again.
     * A rate limit the provider reported still applies.
     */
    public fun invalidate() {
        cached = null
        http.forget()
    }

    internal fun downloadMetadata(result: UpdateResult.Available): DownloadMetadata {
        val published = selectedReleases[result] ?: return DownloadMetadata()
        val headers = published.downloadUrl?.let { source.downloadHeaders(it, options) }.orEmpty()
        return DownloadMetadata(headers, published.sha256, published.artifactName)
    }

    private fun start(check: CompletableFuture<UpdateResult>) {
        val result = try {
            source.releases(http, options)
        } catch (exception: RuntimeException) {
            CompletableFuture.failedFuture(exception)
        }
        result.thenApply(::evaluate)
            .whenComplete { evaluated, failure ->
                val outcome = if (failure == null) evaluated else failed(failure)
                if (outcome is UpdateResult.Failed) {
                    if (outcome.retryAfter != null) limited = outcome
                } else {
                    cached = Cached(outcome, clock.instant().plus(options.cacheDuration))
                }
                lastResult = outcome
                running.set(null)
                check.complete(outcome)
            }
    }

    private fun evaluate(releases: List<Release>): UpdateResult {
        val suitable = releases.filter { options.channel.includes(it.effectiveChannel) }
        val latest = newest(suitable) ?: return UpdateResult.UpToDate(currentVersion, null)
        if (normalize(latest.version) == normalize(currentVersion)) return UpdateResult.UpToDate(currentVersion, latest.version)
        val compared = SemanticVersion.compare(latest.version, currentVersion) ?: return UpdateResult.Failed(
            currentVersion,
            "Cannot compare the installed version '$currentVersion' with the published version '${latest.version}' " +
                "of ${source.description}",
        )
        return if (compared > 0) {
            UpdateResult.Available(
                currentVersion,
                latest.version,
                latest.effectiveChannel,
                latest.releaseUrl,
                latest.downloadUrl,
                latest.notes,
                latest.publishedAt,
            ).also { selectedReleases[it] = latest }
        } else {
            UpdateResult.UpToDate(currentVersion, latest.version)
        }
    }

    private fun failed(failure: Throwable): UpdateResult.Failed {
        val cause = (failure as? CompletionException)?.cause ?: failure
        return if (cause is UpdateCheckException) {
            UpdateResult.Failed(currentVersion, "${source.description}: ${cause.reason}", cause.cause, cause.retryAfter)
        } else {
            UpdateResult.Failed(currentVersion, "${source.description}: unexpected response (${cause.javaClass.simpleName})")
        }
    }

    /** The highest comparable version; when none is comparable, the most recently published one. */
    private fun newest(releases: List<Release>): Release? {
        val comparable = releases.mapNotNull { release -> SemanticVersion.parse(release.version)?.let { release to it } }
        return comparable.maxWithOrNull { a, b -> a.second.compareTo(b.second) }?.first ?: releases.firstOrNull()
    }

    private fun normalize(version: String) = version.trim().removePrefix("v").removePrefix("V")

    /** Releases the HTTP client. A running check may still complete. */
    override fun close(): Unit = http.close()

    override fun toString(): String = "UpdateChecker(${source.description}, current=$currentVersion)"

    public companion object {
        private val projectName = Regex("[A-Za-z0-9_.-]+")

        /**
         * Checks a Modrinth project, given by its slug (`my-plugin`) or id (`AABBCCDD`). Versions marked `beta` or
         * `alpha` on Modrinth only count in those [UpdateOptions.channel]s.
         */
        @JvmStatic
        @JvmOverloads
        public fun modrinth(projectId: String, currentVersion: String, options: UpdateOptions = UpdateOptions.defaults()): UpdateChecker {
            require(projectName.matches(projectId)) { "Invalid Modrinth project '$projectId'" }
            return UpdateChecker(ModrinthSource(projectId), currentVersion, options, MODRINTH)
        }

        /** Kotlin form: `UpdateChecker.modrinth("my-plugin", "1.0.0") { platform("paper") }`. */
        @JvmSynthetic
        public fun modrinth(projectId: String, currentVersion: String, configure: UpdateOptions.Builder.() -> Unit): UpdateChecker =
            modrinth(projectId, currentVersion, UpdateOptions.builder().apply(configure).build())

        /**
         * Checks the releases of a GitHub repository, given as `owner/repo`. The release tag is the version, for
         * example `v1.2.0`; drafts are ignored and pre-releases count as betas. Pass a token with
         * [UpdateOptions.Builder.githubToken] for private repositories or more than 60 checks per hour and address.
         */
        @JvmStatic
        @JvmOverloads
        public fun github(repository: String, currentVersion: String, options: UpdateOptions = UpdateOptions.defaults()): UpdateChecker {
            require(repositoryName.matches(repository) && repository.substringAfter('/') !in setOf(".", "..")) {
                "Invalid GitHub repository '$repository'; use owner/repo"
            }
            return UpdateChecker(GitHubSource(repository), currentVersion, options, GITHUB)
        }

        /** Kotlin form of [github] with options. */
        @JvmSynthetic
        public fun github(repository: String, currentVersion: String, configure: UpdateOptions.Builder.() -> Unit): UpdateChecker =
            github(repository, currentVersion, UpdateOptions.builder().apply(configure).build())

        /**
         * Checks a Hangar project, given as `owner/slug` or as its slug. Hangar channels are named by their authors:
         * names containing `alpha`, `snapshot`, `dev` or `nightly` count as alphas, `beta`, `rc` or `pre` and
         * channels flagged unstable as betas, all others as stable.
         */
        @JvmStatic
        @JvmOverloads
        public fun hangar(project: String, currentVersion: String, options: UpdateOptions = UpdateOptions.defaults()): UpdateChecker {
            require(hangarProject.matches(project)) { "Invalid Hangar project '$project'; use owner/slug or slug" }
            return UpdateChecker(HangarSource(project), currentVersion, options, HANGAR)
        }

        /** Kotlin form of [hangar] with options. */
        @JvmSynthetic
        public fun hangar(project: String, currentVersion: String, configure: UpdateOptions.Builder.() -> Unit): UpdateChecker =
            hangar(project, currentVersion, UpdateOptions.builder().apply(configure).build())

        /** Checks an application-defined provider, including a custom HTTPS JSON endpoint. */
        @JvmStatic
        @JvmOverloads
        public fun provider(
            provider: UpdateProvider,
            currentVersion: String,
            options: UpdateOptions = UpdateOptions.defaults(),
        ): UpdateChecker = UpdateChecker(
            ProviderReleaseSource(provider),
            currentVersion,
            options,
            URI.create("https://qavlen.invalid/"),
        )

        /** Kotlin form of [provider] with options. */
        @JvmSynthetic
        public fun provider(
            provider: UpdateProvider,
            currentVersion: String,
            configure: UpdateOptions.Builder.() -> Unit,
        ): UpdateChecker = provider(provider, currentVersion, UpdateOptions.builder().apply(configure).build())

        /** Reads a JSON endpoint returning `[{"version":"1.2.0","releaseUrl":"https://…","downloadUrl":"https://…"}]`. */
        @JvmStatic
        @JvmOverloads
        public fun http(endpoint: URI, currentVersion: String, options: UpdateOptions = UpdateOptions.defaults()): UpdateChecker {
            require(endpoint.isTrustedUpdateUri(options.allowInsecureHttpForTrustedSource)) {
                "Custom update endpoint must use HTTPS unless trusted HTTP was explicitly enabled"
            }
            return UpdateChecker(HttpEndpointReleaseSource(), currentVersion, options, endpoint)
        }

        /** Kotlin form of [http] with options. */
        @JvmSynthetic
        public fun http(endpoint: URI, currentVersion: String, configure: UpdateOptions.Builder.() -> Unit): UpdateChecker =
            http(endpoint, currentVersion, UpdateOptions.builder().apply(configure).build())

        private val repositoryName = Regex("[A-Za-z0-9-]+/[A-Za-z0-9_.-]+")
        private val hangarProject = Regex("([A-Za-z0-9_.-]+/)?[A-Za-z0-9_.-]+")
        internal val MODRINTH: URI = URI.create("https://api.modrinth.com/")
        internal val GITHUB: URI = URI.create("https://api.github.com/")
        internal val HANGAR: URI = URI.create("https://hangar.papermc.io/")
    }
}
