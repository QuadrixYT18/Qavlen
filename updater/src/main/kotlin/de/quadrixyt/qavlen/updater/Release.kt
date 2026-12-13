package de.quadrixyt.qavlen.updater

import java.net.URI
import java.time.Instant
import java.util.concurrent.CompletableFuture

/** A published version that fits the configured platform and Minecraft version. */
internal class Release(
    val version: String,
    val channel: UpdateChannel,
    val releaseUrl: URI,
    val downloadUrl: URI?,
    val notes: String?,
    val publishedAt: Instant?,
    val artifactName: String? = null,
    val sha256: String? = null,
)

/** Release data returned by a caller-provided update source. Empty compatibility sets impose no restriction. */
@Suppress("LongParameterList")
public data class PublishedUpdate @JvmOverloads constructor(
    public val version: String,
    public val channel: UpdateChannel,
    public val releaseUrl: URI,
    public val downloadUrl: URI?,
    public val releaseNotes: String? = null,
    public val publishedAt: Instant? = null,
    public val artifactName: String? = null,
    public val sha256: String? = null,
    public val platforms: Set<String> = emptySet(),
    public val minecraftVersions: Set<String> = emptySet(),
) {
    /** Release and artifact links can contain signed query parameters. */
    override fun toString(): String = "PublishedUpdate(version=$version, channel=$channel, publishedAt=$publishedAt)"
}

/** Supplies releases from an application-owned HTTP endpoint or another release service. */
public fun interface UpdateProvider {
    public fun releases(): CompletableFuture<List<PublishedUpdate>>
}

internal class ProviderReleaseSource(private val provider: UpdateProvider) : ReleaseSource {
    override val description: String = "custom update provider"

    override fun releases(http: UpdateHttp, options: UpdateOptions): CompletableFuture<List<Release>> =
        provider.releases().thenApply { values ->
            values.mapNotNull { update ->
                require(update.version.isNotBlank()) { "Custom update provider returned a blank version" }
                if (!update.compatibleWith(options)) return@mapNotNull null
                require(update.releaseUrl.isTrustedUpdateUri(options.allowInsecureHttpForTrustedSource)) {
                    "Custom release URL must use HTTPS unless trusted HTTP was explicitly enabled"
                }
                require(update.downloadUrl == null || update.downloadUrl.isTrustedUpdateUri(options.allowInsecureHttpForTrustedSource)) {
                    "Custom download URL must use HTTPS unless trusted HTTP was explicitly enabled"
                }
                require(update.sha256 == null || update.sha256.isSha256()) { "Custom update provider returned an invalid SHA-256" }
                val artifactName = update.artifactName ?: update.downloadUrl?.path?.substringAfterLast('/')
                Release(
                    update.version,
                    update.channel,
                    update.releaseUrl,
                    update.downloadUrl.takeIf { options.assetPattern == null || artifactName?.matches(options.assetPattern) == true },
                    update.releaseNotes,
                    update.publishedAt,
                    artifactName,
                    update.sha256,
                )
            }
        }

    private fun PublishedUpdate.compatibleWith(options: UpdateOptions): Boolean {
        val loaders = options.platform?.let(::compatibleLoaders)
        val game = options.minecraftVersion
        return (loaders == null || platforms.isEmpty() || platforms.any { it.lowercase() in loaders }) &&
            (game == null || minecraftVersions.isEmpty() || game in minecraftVersions)
    }
}

/** The provider's channel, or the channel the version names when that is less stable, as in `2.0.0-beta.1`. */
internal val Release.effectiveChannel: UpdateChannel
    get() = maxOf(channel, SemanticVersion.parse(version)?.channel ?: UpdateChannel.STABLE)

/** A provider: lists the releases of one project, newest first, without the channel filter. */
internal interface ReleaseSource {
    /** For messages, for example `Modrinth project 'luckperms'`. */
    val description: String

    fun releases(http: UpdateHttp, options: UpdateOptions): CompletableFuture<List<Release>>

    fun downloadHeaders(uri: URI, options: UpdateOptions): Map<String, String> = emptyMap()
}

internal class HttpEndpointReleaseSource : ReleaseSource {
    override val description: String = "custom HTTP update endpoint"

    override fun releases(http: UpdateHttp, options: UpdateOptions): CompletableFuture<List<Release>> =
        ProviderReleaseSource(UpdateProvider { http.getJson("").thenApply(::decode) }).releases(http, options)

    private fun decode(response: Any?): List<PublishedUpdate> {
        val entries = response.field<List<*>>("releases") ?: response as? List<*>
            ?: throw UpdateCheckException("Custom update endpoint must return a release array or a releases array")
        return entries.map { entry ->
            val version = entry.field<String>("version")?.takeIf(String::isNotBlank)
                ?: throw UpdateCheckException("Custom update endpoint returned a release without a version")
            val releaseUrl = entry.field<String>("releaseUrl")?.let(URI::create)
                ?: throw UpdateCheckException("Custom update endpoint returned a release without a release URL")
            val download = entry.field<String>("downloadUrl")?.let(URI::create)
            val channel = when (entry.field<String>("channel")?.lowercase()) {
                "alpha", "snapshot" -> UpdateChannel.ALPHA
                "beta", "preview" -> UpdateChannel.BETA
                null, "stable", "release" -> UpdateChannel.STABLE
                else -> throw UpdateCheckException("Custom update endpoint returned an unknown release channel")
            }
            PublishedUpdate(
                version,
                channel,
                releaseUrl,
                download,
                entry.field<String>("releaseNotes"),
                instant(entry.field<String>("publishedAt")),
                entry.field<String>("artifactName"),
                entry.field<String>("sha256"),
                entry.field<List<*>>("platforms").orEmpty().filterIsInstance<String>().toSet(),
                entry.field<List<*>>("minecraftVersions").orEmpty().filterIsInstance<String>().toSet(),
            )
        }
    }
}

internal class DownloadMetadata(
    val headers: Map<String, String> = emptyMap(),
    val sha256: String? = null,
    val artifactName: String? = null,
)

/** An update check failed for [reason]; [retryAfter] is set when the provider asked to wait. */
internal class UpdateCheckException(
    val reason: String,
    cause: Throwable? = null,
    val retryAfter: Instant? = null,
) : RuntimeException(reason, cause)

/** Loaders whose plugins run on [platform]; a server running Paper also runs Spigot and Bukkit plugins. */
internal fun compatibleLoaders(platform: String): List<String> = when (platform) {
    "paper" -> listOf("paper", "spigot", "bukkit")
    "purpur" -> listOf("purpur", "paper", "spigot", "bukkit")
    "spigot" -> listOf("spigot", "bukkit")
    "waterfall" -> listOf("waterfall", "bungeecord")
    else -> listOf(platform)
}

/** Reads a value of a decoded JSON object, or `null` when it is missing or has another type. */
internal inline fun <reified T> Any?.field(name: String): T? = (this as? Map<*, *>)?.get(name) as? T

/** An `https` URI from a provider, or `null` for anything else, so links from responses cannot point elsewhere. */
internal fun secureUri(text: String?): URI? =
    text?.let { runCatching { URI.create(it) }.getOrNull() }?.takeIf { it.isTrustedUpdateUri() }

internal fun URI.isTrustedUpdateUri(allowHttp: Boolean = false): Boolean =
    host != null &&
        userInfo == null &&
        fragment == null &&
        (scheme.equals("https", true) || allowHttp && scheme.equals("http", true))

internal fun String.isSha256(): Boolean = length == 64 && all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }

internal fun instant(text: String?): Instant? = text?.let { runCatching { Instant.parse(it) }.getOrNull() }
