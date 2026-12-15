package de.quadrixyt.qavlen.updater

import java.io.InputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.net.http.HttpTimeoutException
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.CompletableFuture
import java.util.concurrent.atomic.AtomicReference

internal class UpdateDownloadOperation(val release: UpdateResult.Available, gate: Any) {
    val result = object : CompletableFuture<DownloadedUpdate>() {
        override fun cancel(mayInterruptIfRunning: Boolean): Boolean = synchronized(gate) {
            super.cancel(mayInterruptIfRunning)
        }
    }
    private val worker = AtomicReference<Thread?>()
    private val body = AtomicReference<InputStream?>()

    @Volatile
    var timedOut = false
        private set

    init {
        result.whenComplete { _, _ -> if (result.isCancelled) interrupt() }
    }

    fun attachWorker() {
        worker.set(Thread.currentThread())
        ensureRunning()
    }

    fun detachWorker() {
        worker.set(null)
        Thread.interrupted()
    }

    fun receive(input: InputStream) {
        body.set(input)
        ensureRunning()
    }

    fun releaseBody() {
        body.set(null)
    }

    fun timeout() {
        if (result.isDone) return
        timedOut = true
        interrupt()
    }

    private fun interrupt() {
        worker.get()?.interrupt()
        body.get()?.let { runCatching { it.close() } }
    }

    fun ensureRunning() {
        if (timedOut) throw HttpTimeoutException("Update download timed out")
        if (result.isCancelled || Thread.currentThread().isInterrupted) throw InterruptedException("Update download was cancelled")
    }
}

internal class UpdateDownloadTransport(private val options: UpdateWorkflowOptions) {
    private val httpClient = HttpClient.newBuilder()
        .followRedirects(HttpClient.Redirect.NEVER)
        .connectTimeout(options.timeout)
        .build()

    fun close(): Unit = httpClient.shutdownNow()

    fun download(
        operation: UpdateDownloadOperation,
        uri: URI,
        metadata: DownloadMetadata,
        onProgress: UpdateProgressListener,
    ): DownloadedUpdate {
        requireSecureUri(uri)
        ensureUpdateDirectory(options.temporaryDirectory)
        val temporary = Files.createTempFile(options.temporaryDirectory, "qavlen-update-", ".part")
        try {
            val response = request(operation, uri, metadata.headers)
            val digest = MessageDigest.getInstance("SHA-256")
            val size = copyBody(operation, response, temporary, digest, onProgress)
            val hash = digest.digest().toHexString()
            val expected = listOfNotNull(options.expectedSha256, metadata.sha256)
            require(expected.all { hash.equals(it, ignoreCase = true) }) { "Downloaded file did not match the expected SHA-256" }
            return DownloadedUpdate(operation.release.latestVersion, temporary, size, hash, uri, metadata.artifactName)
        } catch (failure: Exception) {
            runCatching { Files.deleteIfExists(temporary) }
            throw failure
        } finally {
            operation.releaseBody()
        }
    }

    private fun copyBody(
        operation: UpdateDownloadOperation,
        response: HttpResponse<InputStream>,
        temporary: Path,
        digest: MessageDigest,
        onProgress: UpdateProgressListener,
    ): Long = response.body().use { input ->
        operation.receive(input)
        val length = response.headers().firstValueAsLong("Content-Length").orElse(-1)
        require(length <= options.maximumDownloadBytes) { "Update exceeds the configured download size limit" }
        val knownLength = length.takeIf { it >= 0 }
        var received = 0L
        Files.newOutputStream(temporary).use { output ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                operation.ensureRunning()
                val read = input.read(buffer)
                if (read < 0) break
                received += read
                require(received <= options.maximumDownloadBytes) { "Update exceeds the configured download size limit" }
                digest.update(buffer, 0, read)
                output.write(buffer, 0, read)
                runCatching { onProgress.onProgress(UpdateProgress(received, knownLength)) }
            }
        }
        require(knownLength == null || received == knownLength) { "Update response body is incomplete" }
        require(received > 0) { "Update response body is empty" }
        received
    }

    private fun request(operation: UpdateDownloadOperation, initial: URI, headers: Map<String, String>): HttpResponse<InputStream> {
        var uri = initial
        var redirected = false
        var redirects = 0
        var retries = 0
        while (true) {
            operation.ensureRunning()
            requireSecureUri(uri)
            val request = HttpRequest.newBuilder(uri).timeout(options.timeout).header("User-Agent", "Qavlen-Updater").GET()
            if (!redirected) headers.forEach { (name, value) -> request.header(name, value) }
            val response = httpClient.send(request.build(), HttpResponse.BodyHandlers.ofInputStream())
            val status = response.statusCode()
            if (status == 200) return response
            response.body().close()
            when {
                status in REDIRECTS -> {
                    require(redirects < MAX_REDIRECTS) { "Update server redirected too many times" }
                    val location = response.headers().firstValue("Location")
                        .orElseThrow { UpdateDownloadException("Update redirect has no location") }
                    val next = uri.resolve(location)
                    require(!uri.scheme.equals("https", true) || next.scheme.equals("https", true)) {
                        "An update redirect attempted to downgrade transport security"
                    }
                    uri = next
                    redirects++
                    redirected = true
                }
                status in RETRYABLE && retries < MAX_RETRIES -> {
                    val delay = retryDelay(response, retries)
                    if (delay > MAX_RETRY_WAIT) throw UpdateDownloadException("Update server requested a later retry (HTTP $status)")
                    Thread.sleep(delay)
                    retries++
                }
                else -> throw UpdateDownloadException("Update server returned HTTP $status")
            }
        }
    }

    private fun requireSecureUri(uri: URI) {
        val secure = uri.scheme.equals("https", true) ||
            options.allowInsecureHttpForTrustedSource &&
            uri.scheme.equals("http", true)
        require(secure && !uri.host.isNullOrBlank() && uri.userInfo == null && uri.fragment == null) {
            "Update URL must use HTTPS unless trusted HTTP was explicitly enabled"
        }
    }

    private fun retryDelay(response: HttpResponse<*>, retries: Int): Duration {
        val header = response.headers().firstValue("Retry-After").orElse("")
        return header.toLongOrNull()?.let { Duration.ofSeconds(it.coerceAtLeast(0)) }
            ?: runCatching {
                val retryAt = ZonedDateTime.parse(header, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()
                Duration.between(Instant.now(), retryAt).coerceAtLeast(Duration.ZERO)
            }.getOrNull()
            ?: Duration.ofMillis(BASE_RETRY_MILLIS * (retries + 1))
    }

    private companion object {
        val REDIRECTS = setOf(301, 302, 303, 307, 308)
        val RETRYABLE = setOf(429, 500, 502, 503, 504)
        val MAX_RETRY_WAIT: Duration = Duration.ofSeconds(10)
        const val MAX_REDIRECTS = 3
        const val MAX_RETRIES = 2
        const val BASE_RETRY_MILLIS = 250L
    }
}
