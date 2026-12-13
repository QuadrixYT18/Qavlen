package de.quadrixyt.qavlen.updater

import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.WRITE
import java.security.MessageDigest
import java.time.Instant
import java.util.Properties
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile

internal class UpdateStaging(private val options: UpdateWorkflowOptions) {
    private val directory = options.installDirectory
    private val manifest = options.manifestPath ?: directory?.resolve("${options.artifactName}.qavlen-update.properties")
    private val receipt = manifest?.let { it.resolveSibling("${it.fileName}.installed") }

    fun stage(update: DownloadedUpdate): StagedUpdate {
        val directory = checkNotNull(directory) { "No restart update directory was configured" }
        val manifest = checkNotNull(manifest)
        return underLock(directory) {
            val name = options.stageFileName?.choose(update) ?: options.artifactName
            requireUpdateJarName(name)
            val destination = directory.resolve(name)
            val existing = pending()
            if (existing != null) {
                require(existing.file == destination && existing.version == update.version && existing.sha256 == update.sha256) {
                    "A different update is already staged"
                }
                return@underLock existing
            }
            require(!Files.exists(destination, NOFOLLOW_LINKS)) { "The update destination already exists" }
            require(!Files.exists(manifest, NOFOLLOW_LINKS)) { "An unfinished installation must be reconciled before staging again" }
            val installed = options.installedArtifact
            require(destination != installed && manifest != destination) { "Update destination overlaps the running installation" }
            val temporary = Files.createTempFile(stagingWorkDirectory(directory), "qavlen-stage-", ".part")
            try {
                Files.copy(update.temporaryFile, temporary, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
                validateUpdateJar(temporary, update.version, options)
                require(updateSha256(temporary) == update.sha256) { "Downloaded update checksum does not match" }
                backupInstalledArtifact()
                writeProperties(manifest, manifestProperties(update, destination))
                try {
                    moveUpdateFile(temporary, destination)
                } catch (failure: Exception) {
                    runCatching { Files.deleteIfExists(manifest) }.onFailure(failure::addSuppressed)
                    throw failure
                }
            } finally {
                runCatching { Files.deleteIfExists(temporary) }
            }
            StagedUpdate(update.version, destination, manifest, update.sha256)
        }
    }

    fun pending(): StagedUpdate? {
        val path = manifest ?: return null
        val data = readProperties(path) ?: return null
        val file = stagedPath(data)
        val digest = data.required("sha256")
        val version = data.required("version")
        return if (matchesFile(file, digest)) StagedUpdate(version, file, path, digest) else null
    }

    fun installed(): InstalledUpdate? {
        val data = receipt?.let(::readProperties) ?: return null
        val target = Path.of(data.required("target")).toAbsolutePath().normalize()
        val trustedRoot = options.installedArtifact?.parent ?: return null
        if (target.parent != trustedRoot || !matchesFile(target, data.required("sha256"))) return null
        return InstalledUpdate(data.required("version"), target, Instant.parse(data.required("installedAt")))
    }

    fun verifyInstallation(version: String, installed: Path?): InstalledUpdate? {
        val actual = installed?.toAbsolutePath()?.normalize() ?: return null
        val directory = directory ?: return null
        val manifest = manifest ?: return null
        val receipt = receipt ?: return null
        if (!Files.exists(manifest, NOFOLLOW_LINKS)) {
            return installed()?.takeIf { it.file == actual && equivalentVersion(version, it.version) }
        }
        return underLock(directory) {
            val data = readProperties(manifest)
            if (data == null) {
                return@underLock installed()?.takeIf { it.file == actual && equivalentVersion(version, it.version) }
            }
            val artifact = stagedPath(data)
            val recordedVersion = data.required("version")
            val digest = data.required("sha256")
            val trustedRoot = options.installedArtifact?.parent ?: return@underLock null
            if (actual.parent != trustedRoot || artifact == actual || Files.exists(artifact, NOFOLLOW_LINKS)) return@underLock null
            if (!equivalentVersion(recordedVersion, version) || !matchesFile(actual, digest)) return@underLock null
            val now = Instant.now()
            val properties = Properties().apply {
                setProperty("version", recordedVersion)
                setProperty("sha256", digest)
                setProperty("target", actual.toString())
                setProperty("installedAt", now.toString())
            }
            writeProperties(receipt, properties, replace = true)
            Files.delete(manifest)
            InstalledUpdate(recordedVersion, actual, now)
        }
    }

    fun remove(): Boolean {
        val directory = directory ?: return false
        val manifest = manifest ?: return false
        if (!Files.exists(manifest, NOFOLLOW_LINKS)) return false
        return underLock(directory) {
            val data = readProperties(manifest) ?: return@underLock false
            val file = stagedPath(data)
            if (Files.exists(file, NOFOLLOW_LINKS)) {
                require(matchesFile(file, data.required("sha256"))) { "The staged update was modified" }
                Files.delete(file)
            }
            Files.delete(manifest)
            true
        }
    }

    private fun stagedPath(data: Properties): Path {
        val staged = Path.of(data.required("file")).toAbsolutePath().normalize()
        require(staged.parent == directory) { "Staged update manifest points outside its update directory" }
        requireUpdateJarName(staged.fileName.toString())
        return staged
    }

    private fun manifestProperties(update: DownloadedUpdate, staged: Path): Properties = Properties().apply {
        setProperty("version", update.version)
        setProperty("file", staged.toString())
        setProperty("sha256", update.sha256)
        setProperty("stagedAt", Instant.now().toString())
        options.installedArtifact?.let { installed ->
            require(isSafeUpdateFile(installed)) { "The installed artifact must be a regular JAR" }
            setProperty("installationRoot", checkNotNull(installed.parent).toString())
            setProperty("target", installed.toString())
            setProperty("targetSha256", updateSha256(installed))
            val owner = ProcessHandle.current()
            setProperty("ownerPid", owner.pid().toString())
            setProperty("ownerStartedAt", owner.info().startInstant().orElseThrow().toString())
        }
    }

    private fun backupInstalledArtifact() {
        val source = options.installedArtifact ?: return
        val directory = options.backupDirectory ?: return
        if (options.maximumBackups == 0) return
        require(isSafeUpdateFile(source)) { "The installed artifact must be a regular JAR" }
        ensureUpdateDirectory(directory)
        val prefix = "${source.fileName}.qavlen-"
        val backup = directory.resolve("$prefix${System.currentTimeMillis()}-${UUID.randomUUID()}.bak")
        val temporary = Files.createTempFile(directory, prefix, ".part")
        try {
            Files.copy(source, temporary, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            moveUpdateFile(temporary, backup)
        } finally {
            Files.deleteIfExists(temporary)
        }
        val backups = Files.list(directory).use { paths ->
            paths.filter { it.fileName.toString().startsWith(prefix) && it.fileName.toString().endsWith(".bak") }
                .filter { Files.isRegularFile(it, NOFOLLOW_LINKS) }
                .sorted(Comparator.reverseOrder())
                .toList()
        }
        backups.drop(options.maximumBackups).forEach(Files::deleteIfExists)
    }

    private fun <T> underLock(directory: Path, action: () -> T): T {
        val work = stagingWorkDirectory(directory)
        ensureUpdateDirectory(work)
        val lock = work.resolve(".lock")
        FileChannel.open(lock, CREATE, WRITE, NOFOLLOW_LINKS).use { channel ->
            val held = checkNotNull(channel.tryLock()) { "Another updater is operating on this update directory" }
            held.use { return action() }
        }
    }

    private companion object {
        fun Properties.required(key: String): String =
            requireNotNull(getProperty(key)?.takeIf(String::isNotBlank)) { "Update manifest is missing $key" }

        fun readProperties(path: Path): Properties? {
            if (!Files.exists(path, NOFOLLOW_LINKS)) return null
            require(isSafeUpdateFile(path) && Files.size(path) <= 16 * 1024) { "Unsafe update manifest" }
            return Properties().apply { Files.newInputStream(path).use(::load) }
        }

        fun writeProperties(path: Path, data: Properties, replace: Boolean = false) {
            ensureUpdateDirectory(path.parent)
            require(!Files.exists(path, NOFOLLOW_LINKS) || replace && isSafeUpdateFile(path)) { "Unsafe update manifest path" }
            val temporary = Files.createTempFile(path.parent, "qavlen-manifest-", ".part")
            try {
                Files.newOutputStream(temporary).use { data.store(it, "Qavlen update") }
                moveUpdateFile(temporary, path, replace)
            } finally {
                Files.deleteIfExists(temporary)
            }
        }

        fun matchesFile(path: Path, expectedDigest: String): Boolean =
            isSafeUpdateFile(path) && updateSha256(path).equals(expectedDigest, ignoreCase = true)

        fun equivalentVersion(first: String, second: String): Boolean = first == second || SemanticVersion.compare(first, second) == 0
    }
}

private val jarName = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,127}\\.jar", RegexOption.IGNORE_CASE)
private val reservedWindowsName = Regex("(?i)CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9]")

internal fun Path.extensionIsJar(): Boolean = fileName.toString().endsWith(".jar", ignoreCase = true)

internal fun requireUpdateJarName(name: String) {
    require(jarName.matches(name) && ".." !in name && !reservedWindowsName.matches(name.substringBefore('.'))) {
        "Artifact name must be one safe .jar file name"
    }
}

internal fun ensureUpdateDirectory(directory: Path) {
    var current = checkNotNull(directory.root) { "Update path must be absolute" }
    for (part in directory) {
        current = current.resolve(part)
        if (!Files.exists(current, NOFOLLOW_LINKS)) {
            try {
                Files.createDirectory(current)
            } catch (_: FileAlreadyExistsException) {
                // Another worker created the path. Check its type below.
            }
        }
        require(Files.isDirectory(current, NOFOLLOW_LINKS) && !Files.isSymbolicLink(current)) { "Unsafe update directory path" }
    }
}

internal fun isSafeUpdateFile(path: Path): Boolean {
    var current = path.root ?: return false
    for (part in path) {
        current = current.resolve(part)
        if (Files.isSymbolicLink(current)) return false
    }
    return Files.isRegularFile(path, NOFOLLOW_LINKS)
}

internal fun updateSha256(path: Path): String = Files.newInputStream(path, NOFOLLOW_LINKS).use { input ->
    val digest = MessageDigest.getInstance("SHA-256")
    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        digest.update(buffer, 0, count)
    }
    digest.digest().toHexString()
}

internal fun validateUpdateJar(path: Path, version: String, options: UpdateWorkflowOptions) {
    require(isSafeUpdateFile(path)) { "Update is not a regular file" }
    require(Files.size(path) <= options.maximumDownloadBytes) { "Update exceeds the configured download size limit" }
    ZipFile(path.toFile()).use { archive ->
        require(archive.size() > 0) { "Update JAR is empty" }
        val entries = mutableSetOf<String>()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var total = 0L
        for (entry in archive.entries()) {
            require(
                !entry.name.startsWith('/') &&
                    '\\' !in entry.name &&
                    entry.name.split('/').none { it == ".." } &&
                    entries.add(entry.name),
            ) { "Update JAR has an unsafe or duplicate entry" }
            total += validateJarEntry(archive, entry, buffer, MAXIMUM_EXPANDED_BYTES - total)
        }
        options.requiredJarEntry?.let {
            require(archive.getEntry(it)?.isDirectory == false) { "Update JAR is missing its required entry" }
        }
    }
    options.releaseValidator?.validate(path, version)
    options.validator?.validate(path)
}

private fun validateJarEntry(archive: ZipFile, entry: ZipEntry, buffer: ByteArray, remainingBytes: Long): Long {
    val crc = CRC32()
    var size = 0L
    archive.getInputStream(entry).use { input ->
        while (true) {
            if (Thread.currentThread().isInterrupted) throw InterruptedException()
            val read = input.read(buffer)
            if (read < 0) break
            size += read
            require(size <= remainingBytes) { "Update JAR exceeds the unpacked size limit" }
            crc.update(buffer, 0, read)
        }
    }
    require(size == entry.size && crc.value == entry.crc) { "Update JAR content is corrupt" }
    return size
}

internal fun moveUpdateFile(source: Path, destination: Path, replace: Boolean = false) {
    if (!replace) {
        // ATOMIC_MOVE may overwrite even when REPLACE_EXISTING was omitted.
        // On the same filesystem a hard link publishes the completed file without overwriting.
        try {
            Files.createLink(destination, source)
        } catch (_: UnsupportedOperationException) {
            Files.move(source, destination)
            return
        } catch (_: java.nio.file.FileSystemException) {
            Files.move(source, destination)
            return
        }
        runCatching { Files.deleteIfExists(source) }
        return
    }
    try {
        Files.move(source, destination, ATOMIC_MOVE, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
    } catch (_: AtomicMoveNotSupportedException) {
        Files.move(source, destination, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
    }
}

internal fun safeUpdateMessage(failure: Exception): String = when (failure) {
    is java.net.http.HttpTimeoutException -> "Update download timed out"
    is IOException -> "Update I/O failed (${failure.javaClass.simpleName})"
    is UpdateDownloadException -> failure.message ?: "Update download failed"
    else -> failure.message?.takeIf { message ->
        val lower = message.lowercase()
        "://" !in message && "token" !in lower && "authorization" !in lower
    } ?: "Update operation failed (${failure.javaClass.simpleName})"
}

private const val MAXIMUM_EXPANDED_BYTES = 2L * 1024 * 1024 * 1024

private fun stagingWorkDirectory(directory: Path): Path = directory.resolve(".qavlen-staging")
