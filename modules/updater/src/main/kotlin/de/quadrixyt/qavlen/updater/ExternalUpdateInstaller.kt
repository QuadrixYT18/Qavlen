package de.quadrixyt.qavlen.updater

import java.nio.channels.FileChannel
import java.nio.channels.OverlappingFileLockException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.LinkOption.NOFOLLOW_LINKS
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.WRITE
import java.security.MessageDigest
import java.time.Instant
import java.util.HexFormat
import java.util.Properties
import java.util.jar.JarFile

/** Result of running the external file replacement step after the application process has exited. */
public enum class InstallerResult(public val exitCode: Int) {
    INSTALLED(0),
    PROCESS_STILL_RUNNING(3),
    INVALID_MANIFEST(4),
    INSTALL_FAILED(5),
    NO_UPDATE(0),
    INSTALL_IN_PROGRESS(6),
}

/** Replaces an installed artifact from a staged manifest after its owning JVM process has stopped. */
public object ExternalUpdateInstaller {
    /**
     * Installs one update under [installationRoot]. Keep the installation and staging directories writable only
     * by trusted processes. A launcher's [expectedTarget] optionally pins the exact artifact to replace.
     * A sibling backup and a receipt remain available after replacement for launcher-managed rollback.
     */
    @JvmStatic
    @JvmOverloads
    public fun install(manifest: Path, installationRoot: Path, expectedTarget: Path? = null): InstallerResult {
        val root = installationRoot.toAbsolutePath().normalize()
        val manifestPath = manifest.toAbsolutePath().normalize()
        val pinnedTarget = expectedTarget?.toAbsolutePath()?.normalize()
        if (!manifestPath.startsWith(root) || !isRealPath(manifestPath.parent)) return InstallerResult.INVALID_MANIFEST
        val receipt = manifestPath.resolveSibling("${manifestPath.fileName}.installed")
        val manifestResult = runCatching { readManifest(manifestPath, root, pinnedTarget) }.getOrNull()
        if (manifestResult == null) {
            return if (Files.notExists(manifestPath, NOFOLLOW_LINKS) && completedUpdate(receipt, root, pinnedTarget)) {
                InstallerResult.NO_UPDATE
            } else {
                InstallerResult.INVALID_MANIFEST
            }
        }
        return installChecked(manifestPath, receipt, root, manifestResult)
    }

    private fun readManifest(manifest: Path, root: Path, expectedTarget: Path?): Installation? {
        val properties = readProperties(manifest)
        if (properties.path("installationRoot") != root) return null
        val staged = properties.path("file")
        val target = properties.path("target")
        if (!staged.isJarUnder(root) || !target.isJarUnder(root)) return null
        if (staged == target || staged == manifest || target == manifest) return null
        if (expectedTarget != null && target != expectedTarget) return null
        return Installation(
            staged,
            target,
            properties.getProperty("version").also { require(it.isNotBlank()) },
            properties.digest("sha256"),
            properties.digest("targetSha256"),
            properties.getProperty("ownerPid").toLong().also { require(it > 0) },
            Instant.parse(properties.getProperty("ownerStartedAt")),
        )
    }

    private fun installChecked(manifest: Path, receipt: Path, root: Path, installation: Installation): InstallerResult {
        if (installation.ownerAlive()) return InstallerResult.PROCESS_STILL_RUNNING
        if (!regularFile(installation.target) || Files.isSymbolicLink(receipt)) return InstallerResult.INVALID_MANIFEST
        val stagingWork = installation.staged.parent.resolve(".qavlen-staging")
        if (!isRealPath(stagingWork)) return InstallerResult.INVALID_MANIFEST
        val lockPath = installation.target.resolveSibling("${installation.target.fileName}.qavlen-update.lock")
        return try {
            withLock(lockPath) {
                withLock(stagingWork.resolve(".lock")) {
                    if (readManifest(manifest, root, installation.target) == installation) {
                        applyUpdate(manifest, receipt, installation)
                    } else {
                        InstallerResult.INVALID_MANIFEST
                    }
                }
            }
        } catch (_: OverlappingFileLockException) {
            InstallerResult.INSTALL_IN_PROGRESS
        } catch (_: Exception) {
            InstallerResult.INSTALL_FAILED
        }
    }

    private fun withLock(path: Path, action: () -> InstallerResult): InstallerResult =
        FileChannel.open(path, CREATE, WRITE, NOFOLLOW_LINKS).use { channel ->
            val lock = channel.tryLock() ?: return InstallerResult.INSTALL_IN_PROGRESS
            lock.use { action() }
        }

    private fun applyUpdate(manifest: Path, receipt: Path, installation: Installation): InstallerResult {
        val staged = installation.staged
        val target = installation.target
        val expected = installation.expectedDigest
        val original = installation.originalDigest
        val installed = sha256(target)
        val backup = target.resolveSibling("${target.fileName}.qavlen-$original.bak")
        if (installed != expected) {
            if (installed != original || !regularFile(staged)) return InstallerResult.INVALID_MANIFEST
            if (sha256(staged) != expected || !validJar(staged)) return InstallerResult.INVALID_MANIFEST
            prepareBackup(target, backup, original)
            replaceArtifact(staged, target, expected, backup)
        }
        writeReceipt(receipt, installation.version, target, expected, backup.takeIf(::regularFile))
        // The target matches the digest. A retry can complete this cleanup after interruption.
        if (regularFile(staged) && sha256(staged) == expected) Files.delete(staged)
        Files.deleteIfExists(manifest)
        return InstallerResult.INSTALLED
    }

    private fun prepareBackup(target: Path, backup: Path, originalHash: String) {
        if (regularFile(backup) && sha256(backup) == originalHash) return
        check(Files.notExists(backup, NOFOLLOW_LINKS)) { "Unsafe updater backup path" }
        val temporary = Files.createTempFile(target.parent, "qavlen-backup-", ".part")
        try {
            Files.copy(target, temporary, REPLACE_EXISTING)
            check(sha256(temporary) == originalHash)
            Files.move(temporary, backup)
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    private fun replaceArtifact(staged: Path, target: Path, expected: String, backup: Path) {
        val candidate = Files.createTempFile(target.parent, "qavlen-install-", ".part")
        try {
            Files.copy(staged, candidate, REPLACE_EXISTING)
            check(sha256(candidate) == expected)
            try {
                replaceFile(candidate, target)
            } catch (failure: Exception) {
                if (!regularFile(target) || sha256(target) != sha256(backup)) {
                    try {
                        Files.copy(backup, target, REPLACE_EXISTING)
                    } catch (restoreFailure: Exception) {
                        failure.addSuppressed(restoreFailure)
                    }
                }
                throw failure
            }
        } finally {
            Files.deleteIfExists(candidate)
        }
    }

    private fun completedUpdate(receipt: Path, root: Path, expectedTarget: Path?): Boolean = runCatching {
        val properties = readProperties(receipt)
        val target = properties.path("target")
        target.isJarUnder(root) &&
            (expectedTarget == null || target == expectedTarget) &&
            regularFile(target) &&
            sha256(target) == properties.digest("sha256")
    }.getOrDefault(false)

    private fun writeReceipt(path: Path, version: String, target: Path, digest: String, backup: Path?) {
        val receipt = Properties().apply {
            setProperty("version", version)
            setProperty("target", target.toString())
            setProperty("sha256", digest)
            setProperty("installedAt", Instant.now().toString())
            backup?.let { setProperty("backup", it.toString()) }
        }
        val temporary = Files.createTempFile(path.parent, "qavlen-installed-", ".tmp")
        try {
            Files.newOutputStream(temporary).use { receipt.store(it, "Qavlen external update installation") }
            replaceFile(temporary, path)
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    private fun replaceFile(source: Path, target: Path) {
        try {
            Files.move(source, target, ATOMIC_MOVE, REPLACE_EXISTING)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(source, target, REPLACE_EXISTING)
        }
    }

    private fun readProperties(path: Path): Properties {
        require(regularFile(path) && Files.size(path) <= MAX_PROPERTIES_BYTES)
        return Properties().apply { Files.newInputStream(path).use(::load) }
    }

    private fun Properties.digest(key: String): String = getProperty(key).lowercase().also { require(it.isSha256()) }

    private fun Properties.path(key: String): Path = Path.of(getProperty(key)).also {
        require(it.isAbsolute && it == it.normalize())
    }

    private fun Path.isJarUnder(root: Path): Boolean = startsWith(root) && fileName.toString().endsWith(".jar", ignoreCase = true)

    private fun regularFile(path: Path): Boolean = Files.isRegularFile(path, NOFOLLOW_LINKS) && isRealPath(path)

    private fun isRealPath(path: Path): Boolean =
        runCatching { path == path.toRealPath() && !Files.isSymbolicLink(path) }.getOrDefault(false)

    private fun validJar(path: Path): Boolean =
        runCatching { JarFile(path.toFile()).use { it.entries().asSequence().any { entry -> !entry.isDirectory } } }.getOrDefault(false)

    private fun sha256(path: Path): String = Files.newInputStream(path, NOFOLLOW_LINKS).use { input ->
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            digest.update(buffer, 0, count)
        }
        HexFormat.of().formatHex(digest.digest())
    }

    private data class Installation(
        val staged: Path,
        val target: Path,
        val version: String,
        val expectedDigest: String,
        val originalDigest: String,
        val ownerPid: Long,
        val ownerStartedAt: Instant,
    ) {
        fun ownerAlive(): Boolean = ProcessHandle.of(ownerPid).filter { it.isAlive }
            .map { it.info().startInstant().map(ownerStartedAt::equals).orElse(true) }.orElse(false)
    }

    private const val MAX_PROPERTIES_BYTES = 64 * 1024
}

/** External launcher entry point. Arguments: `<manifest> <installation-root> [expected-target]`. */
public object UpdateInstallerMain {
    @JvmStatic
    public fun main(arguments: Array<String>) {
        require(arguments.size in 2..3) { "Expected <manifest> <installation-root> [expected-target]" }
        val manifest = Path.of(arguments[0])
        val root = Path.of(arguments[1])
        val target = arguments.getOrNull(2)?.let(Path::of)
        kotlin.system.exitProcess(ExternalUpdateInstaller.install(manifest, root, target).exitCode)
    }
}
