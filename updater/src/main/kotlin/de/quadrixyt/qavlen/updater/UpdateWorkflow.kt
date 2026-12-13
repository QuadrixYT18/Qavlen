package de.quadrixyt.qavlen.updater

import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.security.PublicKey
import java.security.Signature
import java.time.Duration
import java.time.Instant
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** A download was rejected or could not be completed. Messages omit signed URL query strings. */
public class UpdateDownloadException(message: String) : RuntimeException(message)

/** State of the download and restart-staging workflow. It does not claim that a staged JAR has started successfully. */
public enum class UpdateState {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    UPDATE_AVAILABLE,
    DOWNLOADING,
    VERIFYING,
    DOWNLOADED,
    STAGING,
    READY_TO_INSTALL,
    INSTALLED,
    FAILED,
    CANCELLED,
}

/** Progress snapshot delivered by the download worker. */
public data class UpdateProgress(public val receivedBytes: Long, public val totalBytes: Long?)

/** An event from [UpdateWorkflow]. Callbacks run on the thread performing the operation. */
public data class UpdateEvent(public val state: UpdateState, public val detail: String? = null)

/** Receives workflow state changes. Use a platform scheduler before touching server-owned objects. */
public fun interface UpdateEventListener {
    public fun onEvent(event: UpdateEvent)
}

/** Receives download progress. Use a platform scheduler before touching server-owned objects. */
public fun interface UpdateProgressListener {
    public fun onProgress(progress: UpdateProgress)
}

/** Validates the identity or compatibility of a downloaded JAR before it can be staged. */
public fun interface UpdateArtifactValidator {
    public fun validate(jar: Path)

    public companion object {
        /** Verifies a detached signature against a caller-trusted key. Obtain the raw signature for the selected release. */
        @JvmStatic
        @JvmOverloads
        public fun detachedSignature(publicKey: PublicKey, signature: ByteArray, algorithm: String = "Ed25519"): UpdateArtifactValidator {
            require(algorithm in setOf("Ed25519", "SHA256withRSA", "SHA512withRSA", "SHA256withECDSA", "SHA512withECDSA")) {
                "Unsupported update signature algorithm"
            }
            val expected = signature.copyOf()
            return UpdateArtifactValidator { artifact ->
                val verifier = Signature.getInstance(algorithm).apply { initVerify(publicKey) }
                Files.newInputStream(artifact).use { input ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        if (Thread.currentThread().isInterrupted) throw InterruptedException()
                        val read = input.read(buffer)
                        if (read < 0) break
                        verifier.update(buffer, 0, read)
                    }
                }
                require(verifier.verify(expected)) { "Update JAR has an invalid signature" }
            }
        }
    }
}

/** Validates the downloaded JAR against the provider's selected release version. */
public fun interface UpdateReleaseValidator {
    public fun validate(jar: Path, version: String)
}

/** Chooses a single JAR file name within the platform's update directory. */
public fun interface UpdateStageFileName {
    public fun choose(update: DownloadedUpdate): String
}

/** Filesystem and safety options for [UpdateWorkflow]. */
public class UpdateWorkflowOptions private constructor(builder: Builder) {
    public val temporaryDirectory: Path = builder.temporaryDirectory
    public val installDirectory: Path? = builder.installDirectory
    public val installedArtifact: Path? = builder.installedArtifact
    public val artifactName: String = builder.artifactName
    public val stageFileName: UpdateStageFileName? = builder.stageFileName
    public val manifestPath: Path? = builder.manifestPath
    public val maximumDownloadBytes: Long = builder.maximumDownloadBytes
    public val timeout: Duration = builder.timeout
    public val expectedSha256: String? = builder.expectedSha256
    public val backupDirectory: Path? = builder.backupDirectory
    public val maximumBackups: Int = builder.maximumBackups
    public val requiredJarEntry: String? = builder.requiredJarEntry
    public val validator: UpdateArtifactValidator? = builder.validator
    public val releaseValidator: UpdateReleaseValidator? = builder.releaseValidator
    public val checkInterval: Duration? = builder.checkInterval
    public val autoDownload: Boolean = builder.autoDownload
    public val installOnRestart: Boolean = builder.installOnRestart
    public val allowInsecureHttpForTrustedSource: Boolean = builder.allowInsecureHttpForTrustedSource

    public class Builder {
        internal var temporaryDirectory: Path = Path.of(".qavlen", "updates", "tmp").toAbsolutePath().normalize()
        internal var installDirectory: Path? = null
        internal var installedArtifact: Path? = null
        internal var artifactName: String = "plugin.jar"
        internal var stageFileName: UpdateStageFileName? = null
        internal var manifestPath: Path? = null
        internal var maximumDownloadBytes: Long = 128L * 1024 * 1024
        internal var timeout: Duration = Duration.ofMinutes(2)
        internal var expectedSha256: String? = null
        internal var backupDirectory: Path? = null
        internal var maximumBackups: Int = 3
        internal var requiredJarEntry: String? = null
        internal var validator: UpdateArtifactValidator? = null
        internal var releaseValidator: UpdateReleaseValidator? = null
        internal var checkInterval: Duration? = null
        internal var autoDownload = false
        internal var installOnRestart = false
        internal var allowInsecureHttpForTrustedSource = false

        public fun temporaryDirectory(path: Path): Builder = apply { temporaryDirectory = path.toAbsolutePath().normalize() }
        public fun installDirectory(path: Path): Builder = apply { installDirectory = path.toAbsolutePath().normalize() }
        public fun installedArtifact(path: Path): Builder = apply { installedArtifact = path.toAbsolutePath().normalize() }
        public fun artifactName(name: String): Builder = apply {
            requireUpdateJarName(name)
            artifactName = name
        }
        public fun stageFileName(selector: UpdateStageFileName): Builder = apply { stageFileName = selector }
        public fun manifestPath(path: Path): Builder = apply { manifestPath = path.toAbsolutePath().normalize() }
        public fun maximumDownloadBytes(bytes: Long): Builder = apply {
            require(bytes in 1..MAX_ALLOWED_DOWNLOAD) { "Download limit must be between 1 byte and 2 GiB" }
            maximumDownloadBytes = bytes
        }
        public fun timeout(timeout: Duration): Builder = apply {
            require(timeout > Duration.ZERO) { "Download timeout must be positive" }
            this.timeout = timeout
        }
        public fun expectedSha256(value: String): Builder = apply {
            require(SHA256.matches(value)) { "Expected SHA-256 must contain exactly 64 hexadecimal characters" }
            expectedSha256 = value.lowercase()
        }

        @JvmOverloads
        public fun backupDirectory(path: Path, keep: Int = 3): Builder = apply {
            require(keep >= 0) { "Backup count must not be negative" }
            backupDirectory = path.toAbsolutePath().normalize()
            maximumBackups = keep
        }
        public fun requireJarEntry(name: String): Builder = apply {
            require(name.isNotBlank() && !name.startsWith('/') && Path.of(name).none { it.toString() == ".." })
            requiredJarEntry = name
        }
        public fun validator(validator: UpdateArtifactValidator): Builder = apply { this.validator = validator }
        public fun releaseValidator(validator: UpdateReleaseValidator): Builder = apply { releaseValidator = validator }
        public fun checkInterval(interval: Duration): Builder = apply {
            require(interval >= Duration.ofMinutes(1)) { "Update checks must be at least one minute apart" }
            checkInterval = interval
        }
        public fun autoDownload(enabled: Boolean): Builder = apply { autoDownload = enabled }
        public fun installOnRestart(enabled: Boolean): Builder = apply { installOnRestart = enabled }
        public fun allowInsecureHttpForTrustedSource(enabled: Boolean): Builder = apply {
            allowInsecureHttpForTrustedSource = enabled
        }

        public fun build(): UpdateWorkflowOptions {
            require(!installOnRestart || installDirectory != null) { "installDirectory is required for restart staging" }
            require(installDirectory == null || installDirectory != installedArtifact?.parent) {
                "The update directory must be separate from the loaded artifact directory"
            }
            require(manifestPath == null || manifestPath?.extensionIsJar() == false && manifestPath != installedArtifact) {
                "The update manifest must be separate from the installed JAR"
            }
            return UpdateWorkflowOptions(this)
        }

        private companion object {
            val SHA256 = Regex("[A-Fa-f0-9]{64}")
            const val MAX_ALLOWED_DOWNLOAD = 2L * 1024 * 1024 * 1024
        }
    }

    public companion object {
        @JvmStatic public fun builder(): Builder = Builder()
    }
}

/** A completely downloaded and validated artifact held in a private temporary file. */
public data class DownloadedUpdate @JvmOverloads constructor(
    public val version: String,
    public val temporaryFile: Path,
    public val sizeBytes: Long,
    public val sha256: String,
    public val source: URI,
    public val artifactName: String? = null,
) {
    override fun toString(): String =
        "DownloadedUpdate(version=$version, temporaryFile=$temporaryFile, sizeBytes=$sizeBytes, sha256=$sha256, artifactName=$artifactName)"
}

/** A file prepared for the platform's next-start update mechanism. */
public data class StagedUpdate(
    public val version: String,
    public val file: Path,
    public val manifest: Path,
    public val sha256: String,
)

/** A persisted installation receipt verified against the loaded or replaced artifact. */
public data class InstalledUpdate(public val version: String, public val file: Path, public val installedAt: Instant)

/** Downloads, verifies and stages releases for installation when the current process stops. */
public class UpdateWorkflow @JvmOverloads constructor(
    private val checker: UpdateChecker,
    private val options: UpdateWorkflowOptions,
    private val onEvent: UpdateEventListener = UpdateEventListener {},
    private val onProgress: UpdateProgressListener = UpdateProgressListener {},
) : AutoCloseable {
    private val gate = Any()
    private val worker = Executors.newSingleThreadExecutor { task ->
        Thread(task, "qavlen-update-download").apply { isDaemon = true }
    }
    private val timer = ScheduledThreadPoolExecutor(1) { task ->
        Thread(task, "qavlen-update-timer").apply { isDaemon = true }
    }.apply { removeOnCancelPolicy = true }
    private val transport = UpdateDownloadTransport(options)
    private val staging = UpdateStaging(options)
    private var schedule: ScheduledFuture<*>? = null
    private var active: UpdateDownloadOperation? = null
    private var checkInProgress: CompletableFuture<UpdateResult>? = null

    @Volatile
    private var closed = false

    @Volatile
    public var state: UpdateState = UpdateState.IDLE
        private set

    @Volatile
    public var latestResult: UpdateResult? = null
        private set

    @Volatile
    public var downloadedUpdate: DownloadedUpdate? = null
        private set

    /** Checks asynchronously. Cancelling the returned future only stops the caller's wait. */
    public fun check(): CompletableFuture<UpdateResult> = checkForUpdate(options.autoDownload)

    private fun checkForUpdate(autoDownload: Boolean): CompletableFuture<UpdateResult> = synchronized(gate) {
        ensureOpen()
        val existing = checkInProgress
        if (existing != null) return@synchronized existing.copy()
        val outcome = CompletableFuture<UpdateResult>()
        checkInProgress = outcome
        if (active == null && state != UpdateState.READY_TO_INSTALL) transition(UpdateState.CHECKING)
        checker.checkAsync().whenComplete { result, failure ->
            synchronized(gate) {
                checkInProgress = null
                if (!closed && failure == null) latestResult = result
                if (!closed && active == null && state != UpdateState.READY_TO_INSTALL) {
                    transition(
                        when (result) {
                            is UpdateResult.Available -> {
                                val artifact = downloadedUpdate
                                if (artifact?.version == result.latestVersion && artifact.source == result.downloadUrl) {
                                    UpdateState.DOWNLOADED
                                } else {
                                    UpdateState.UPDATE_AVAILABLE
                                }
                            }
                            is UpdateResult.UpToDate -> UpdateState.UP_TO_DATE
                            else -> UpdateState.FAILED
                        },
                    )
                    if (autoDownload && result is UpdateResult.Available && active == null) {
                        download(result).thenAccept { downloaded ->
                            if (options.installOnRestart) stage(downloaded)
                        }
                    }
                }
            }
            if (failure == null) outcome.complete(result) else outcome.completeExceptionally(failure)
        }
        outcome.copy()
    }

    /** Downloads the current available release or performs a fresh check when needed. */
    public fun download(): CompletableFuture<DownloadedUpdate> {
        val available = latestResult as? UpdateResult.Available
        if (available != null) return download(available)
        val result = CompletableFuture<DownloadedUpdate>()
        val running = AtomicReference<CompletableFuture<DownloadedUpdate>?>()
        result.whenComplete { _, _ -> if (result.isCancelled) running.get()?.cancel(true) }
        checkForUpdate(false).whenComplete { outcome, failure ->
            when {
                result.isCancelled -> Unit
                failure != null -> result.completeExceptionally(failure)
                outcome is UpdateResult.Available -> {
                    val download = synchronized(gate) { if (!closed) download(outcome) else null }
                    if (download == null) {
                        result.cancel(false)
                    } else {
                        running.set(download)
                        if (result.isCancelled) download.cancel(true)
                        download.whenComplete { update, downloadFailure ->
                            if (download.isCancelled) {
                                result.cancel(false)
                            } else if (downloadFailure != null) {
                                result.completeExceptionally(downloadFailure)
                            } else {
                                result.complete(update)
                            }
                        }
                    }
                }
                else -> result.completeExceptionally(IllegalStateException("No update is available"))
            }
        }
        return result
    }

    /** Downloads an explicitly selected release. An update must be newer than the running version. */
    public fun download(release: UpdateResult.Available): CompletableFuture<DownloadedUpdate> = synchronized(gate) {
        ensureOpen()
        val uri = release.downloadUrl
            ?: return@synchronized CompletableFuture.failedFuture(IllegalStateException("No unambiguous download asset was selected"))
        if (SemanticVersion.compare(release.latestVersion, checker.currentVersion)?.let { it > 0 } != true) {
            return@synchronized CompletableFuture.failedFuture(
                IllegalArgumentException("The update must be newer than the installed version"),
            )
        }
        active?.let { operation ->
            return@synchronized if (operation.release == release) {
                operation.result
            } else {
                CompletableFuture.failedFuture(IllegalStateException("An update download is already running"))
            }
        }
        downloadedUpdate?.takeIf { it.version == release.latestVersion && it.source == uri }?.let {
            return@synchronized CompletableFuture.completedFuture(it)
        }
        val operation = UpdateDownloadOperation(release, gate)
        active = operation
        worker.execute { runDownload(operation, uri) }
        transition(UpdateState.DOWNLOADING, release.latestVersion)
        operation.result
    }

    private fun runDownload(operation: UpdateDownloadOperation, uri: URI) {
        var downloaded: DownloadedUpdate? = null
        var deadline: ScheduledFuture<*>? = null
        try {
            operation.attachWorker()
            val nanos = runCatching { options.timeout.toNanos() }.getOrDefault(Long.MAX_VALUE)
            val timeoutTask = timer.schedule({ operation.timeout() }, nanos, TimeUnit.NANOSECONDS)
            deadline = timeoutTask
            downloaded = transport.download(operation, uri, checker.downloadMetadata(operation.release), onProgress)
            synchronized(gate) {
                operation.ensureRunning()
                transition(UpdateState.VERIFYING, downloaded.version)
            }
            validateUpdateJar(downloaded.temporaryFile, downloaded.version, options)
            require(updateSha256(downloaded.temporaryFile) == downloaded.sha256) { "Downloaded file changed after verification" }
            synchronized(gate) {
                timeoutTask.cancel(false)
                operation.ensureRunning()
                if (closed) throw InterruptedException()
                downloadedUpdate?.let { Files.deleteIfExists(it.temporaryFile) }
                downloadedUpdate = downloaded
                active = null
                transition(UpdateState.DOWNLOADED, downloaded.version)
                operation.result.complete(downloaded)
            }
        } catch (failure: Exception) {
            downloaded?.let { runCatching { Files.deleteIfExists(it.temporaryFile) } }
            synchronized(gate) {
                active = null
                val cancelled = operation.result.isCancelled || closed
                if (cancelled) {
                    transition(UpdateState.CANCELLED)
                    operation.result.cancel(false)
                } else {
                    val message = if (operation.timedOut) "Update download timed out" else safeUpdateMessage(failure)
                    transition(UpdateState.FAILED, message)
                    operation.result.completeExceptionally(UpdateDownloadException(message))
                }
            }
        } finally {
            deadline?.cancel(false)
            operation.detachWorker()
        }
    }

    /** Stages a download verified by this workflow for installation on restart. */
    public fun stage(update: DownloadedUpdate): StagedUpdate = synchronized(gate) {
        ensureOpen()
        check(active == null) { "An update download is already running" }
        require(update === downloadedUpdate) { "Stage the artifact returned by this workflow's download" }
        transition(UpdateState.STAGING, update.version)
        try {
            staging.stage(update).also {
                downloadedUpdate = null
                runCatching { Files.deleteIfExists(update.temporaryFile) }
                transition(UpdateState.READY_TO_INSTALL, update.version)
            }
        } catch (failure: Exception) {
            transition(UpdateState.FAILED, safeUpdateMessage(failure))
            throw failure
        }
    }

    /** Starts periodic checks. Downloading and staging are opt-in. */
    public fun start(): Unit = synchronized(gate) {
        ensureOpen()
        val interval = options.checkInterval ?: throw IllegalStateException("Configure checkInterval before starting")
        check(schedule == null) { "Update workflow has already been started" }
        schedule = timer.scheduleWithFixedDelay(
            { synchronized(gate) { if (!closed && active == null) check() } },
            0,
            runCatching { interval.toMillis() }.getOrDefault(Long.MAX_VALUE),
            TimeUnit.MILLISECONDS,
        )
    }

    /** Cancels the active download, including a stalled HTTP body read. */
    public fun cancel(): Boolean = synchronized(gate) { active?.result?.cancel(true) ?: false }

    /** Loads persisted staging state and verifies the staged JAR still matches the manifest. */
    public fun pendingUpdate(): StagedUpdate? = synchronized(gate) {
        staging.pending()?.also {
            if (active == null && state != UpdateState.READY_TO_INSTALL) transition(UpdateState.READY_TO_INSTALL, it.version)
        }
    }

    /** Returns the installation receipt when it still matches the installed JAR. */
    public fun installedUpdate(): InstalledUpdate? = synchronized(gate) { staging.installed() }

    /** Confirms the running version and original JAR digest after the platform has applied a staged update. */
    @JvmOverloads
    public fun verifyInstallation(version: String, installed: Path? = options.installedArtifact): Boolean = synchronized(gate) {
        ensureOpen()
        val receipt = staging.verifyInstallation(version, installed) ?: return@synchronized false
        transition(UpdateState.INSTALLED, receipt.version)
        true
    }

    /** Removes this workflow's staged JAR and manifest. */
    public fun removeStaged(): Boolean = synchronized(gate) {
        ensureOpen()
        check(active == null) { "An update download is already running" }
        staging.remove().also { if (it) transition(UpdateState.IDLE) }
    }

    override fun close(): Unit = synchronized(gate) {
        if (closed) return@synchronized
        closed = true
        schedule?.cancel(false)
        active?.result?.cancel(true)
        downloadedUpdate?.let { runCatching { Files.deleteIfExists(it.temporaryFile) } }
        downloadedUpdate = null
        worker.shutdown()
        timer.shutdown()
        transport.close()
        checker.close()
    }

    private fun transition(next: UpdateState, detail: String? = null) {
        state = next
        runCatching { onEvent.onEvent(UpdateEvent(next, detail)) }
    }

    private fun ensureOpen() = check(!closed) { "Update workflow is closed" }
}

/** Kotlin shorthand for configuring download and staging options. */
@JvmSynthetic
public fun updater(checker: UpdateChecker, configure: UpdateWorkflowOptions.Builder.() -> Unit): UpdateWorkflow =
    UpdateWorkflow(checker, UpdateWorkflowOptions.builder().apply(configure).build())
