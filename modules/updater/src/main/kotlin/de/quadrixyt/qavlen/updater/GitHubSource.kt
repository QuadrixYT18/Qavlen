package de.quadrixyt.qavlen.updater

import java.net.URI
import java.util.concurrent.CompletableFuture

/**
 * Releases of a GitHub repository, from `GET /repos/{owner}/{repo}/releases`. The tag is the version; drafts are
 * skipped and pre-releases count as betas. GitHub has no Minecraft metadata, so only the platform is used, to pick
 * a `.jar` asset whose name contains it.
 */
internal class GitHubSource(private val repository: String) : ReleaseSource {
    override val description: String get() = "GitHub repository '$repository'"

    override fun releases(http: UpdateHttp, options: UpdateOptions): CompletableFuture<List<Release>> {
        val token = options.githubToken?.get()?.takeUnless(String::isBlank)
        val headers = buildMap {
            put("Accept", "application/vnd.github+json")
            put("X-GitHub-Api-Version", API_VERSION)
            token?.let { put("Authorization", "Bearer $it") }
        }
        return page(http, options, headers, token != null, 1)
    }

    private fun page(
        http: UpdateHttp,
        options: UpdateOptions,
        headers: Map<String, String>,
        authenticated: Boolean,
        index: Int,
    ): CompletableFuture<List<Release>> {
        val query = listOf("per_page" to PAGE_SIZE.toString(), "page" to index.toString())
        return http.getJson("repos/$repository/releases", query, headers).thenCompose { json ->
            val releases = json as? List<*> ?: throw UpdateCheckException("GitHub sent an unexpected response for $description")
            val candidates = releases.mapNotNull { release(it, options, authenticated) }.sortedByDescending { it.publishedAt }
            if (index < MAX_PAGES && releases.size == PAGE_SIZE && candidates.none { options.channel.includes(it.effectiveChannel) }) {
                page(http, options, headers, authenticated, index + 1).thenApply { candidates + it }
            } else {
                CompletableFuture.completedFuture(candidates)
            }
        }
    }

    override fun downloadHeaders(uri: URI, options: UpdateOptions): Map<String, String> {
        val id = uri.path?.substringAfterLast('/')?.toLongOrNull()?.takeIf { it > 0 } ?: return emptyMap()
        if (uri != assetUri(id)) return emptyMap()
        val token = options.githubToken?.get()?.takeUnless(String::isBlank)
            ?: throw UpdateDownloadException("A GitHub token is required to download this release asset")
        return mapOf(
            "Accept" to "application/octet-stream",
            "X-GitHub-Api-Version" to API_VERSION,
            "Authorization" to "Bearer $token",
        )
    }

    private fun release(release: Any?, options: UpdateOptions, authenticated: Boolean): Release? {
        if (release.field<Boolean>("draft") == true) return null
        val tag = release.field<String>("tag_name") ?: return null
        val page = secureUri(release.field<String>("html_url")) ?: return null
        val jars = release.field<List<*>>("assets").orEmpty().filter { candidate ->
            val name = candidate.field<String>("name").orEmpty()
            name.endsWith(".jar", ignoreCase = true) &&
                listOf("sources", "javadoc", "checksum", "sha256", "sha512").none { marker ->
                    marker in name.lowercase()
                }
        }
        val patterned = options.assetPattern?.let { pattern ->
            jars.filter { candidate -> pattern.matches(candidate.field<String>("name").orEmpty()) }
        }
        val platformAssets = options.platform?.let { name ->
            jars.filter { candidate -> candidate.field<String>("name").orEmpty().contains(name, ignoreCase = true) }
        }
        val candidates = patterned ?: platformAssets ?: jars
        val asset = candidates.singleOrNull()
        val download = if (authenticated) {
            asset.field<Number>("id")?.toLong()?.takeIf { it > 0 }?.let(::assetUri)
        } else {
            secureUri(asset.field<String>("browser_download_url"))
        }
        return Release(
            version = tag,
            channel = if (release.field<Boolean>("prerelease") == true) UpdateChannel.BETA else UpdateChannel.STABLE,
            releaseUrl = page,
            downloadUrl = download,
            notes = release.field<String>("body"),
            publishedAt = instant(release.field<String>("published_at")),
            artifactName = asset.field<String>("name"),
            sha256 = asset.field<String>("digest")?.takeIf { it.startsWith("sha256:") }
                ?.removePrefix("sha256:")?.takeIf(String::isSha256),
        )
    }

    private fun assetUri(id: Long): URI = UpdateChecker.GITHUB.resolve("repos/$repository/releases/assets/$id")

    private companion object {
        const val API_VERSION = "2022-11-28"
        const val PAGE_SIZE = 100
        const val MAX_PAGES = 4
    }
}
