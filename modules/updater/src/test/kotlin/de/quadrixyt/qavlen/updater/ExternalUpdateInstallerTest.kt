package de.quadrixyt.qavlen.updater

import org.junit.jupiter.api.io.TempDir
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.WRITE
import java.security.MessageDigest
import java.time.Instant
import java.util.HexFormat
import java.util.Properties
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ExternalUpdateInstallerTest {
    @TempDir
    lateinit var sandbox: Path

    @Test
    fun `waits for the owning JVM and replaces only the pinned target after exit`() {
        val fixture = fixture()
        val owner = ProcessHandle.current()
        val start = owner.info().startInstant().orElseThrow()
        writeManifest(fixture, owner.pid(), start)

        assertEquals(InstallerResult.PROCESS_STILL_RUNNING, install(fixture))
        assertEquals(fixture.originalHash, sha256(fixture.target))

        // The same PID now belongs to a process that started at a different instant.
        writeManifest(fixture, owner.pid(), start.minusSeconds(1))
        assertEquals(InstallerResult.INSTALLED, install(fixture))
        assertEquals(fixture.updateHash, sha256(fixture.target))
        val receipt = fixture.manifest.resolveSibling("${fixture.manifest.fileName}.installed")
        val properties = Properties().apply { Files.newInputStream(receipt).use(::load) }
        assertEquals("2.0.0", properties.getProperty("version"))
        assertEquals(fixture.originalHash, sha256(Path.of(properties.getProperty("backup"))))
        assertFalse(Files.exists(fixture.staged))
        assertFalse(Files.exists(fixture.manifest))
        assertEquals(InstallerResult.NO_UPDATE, install(fixture))
    }

    @Test
    fun `rejects traversal wrong hashes and wrong target before replacement`() {
        val fixture = fixture()
        val owner = ProcessHandle.current()
        val past = owner.info().startInstant().orElseThrow().minusSeconds(1)
        writeManifest(fixture, owner.pid(), past) { setProperty("target", fixture.target.resolveSibling("../app.jar").toString()) }
        assertEquals(InstallerResult.INVALID_MANIFEST, install(fixture))

        writeManifest(fixture, owner.pid(), past) { setProperty("targetSha256", fixture.updateHash) }
        assertEquals(InstallerResult.INVALID_MANIFEST, install(fixture))

        writeManifest(fixture, owner.pid(), past)
        val wrongTarget = sandbox.resolve("other.jar")
        assertEquals(InstallerResult.INVALID_MANIFEST, ExternalUpdateInstaller.install(fixture.manifest, sandbox, wrongTarget))
        Files.writeString(fixture.staged, "broken JAR")
        assertEquals(InstallerResult.INVALID_MANIFEST, install(fixture))
        assertEquals(fixture.originalHash, sha256(fixture.target))
    }

    @Test
    fun `serializes installers and can resume cleanup after target replacement`() {
        val fixture = fixture()
        val owner = ProcessHandle.current()
        val past = owner.info().startInstant().orElseThrow().minusSeconds(1)
        writeManifest(fixture, owner.pid(), past)
        val lockPath = fixture.target.resolveSibling("${fixture.target.fileName}.qavlen-update.lock")
        FileChannel.open(lockPath, CREATE, WRITE).use { channel ->
            channel.lock().use {
                assertEquals(InstallerResult.INSTALL_IN_PROGRESS, install(fixture))
                assertEquals(fixture.originalHash, sha256(fixture.target))
            }
        }

        Files.move(fixture.staged, fixture.target, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        assertEquals(InstallerResult.INSTALLED, install(fixture))
        assertEquals(fixture.updateHash, sha256(fixture.target))
        assertTrue(Files.notExists(fixture.manifest))
    }

    private fun fixture(): Fixture {
        val directory = sandbox.toRealPath()
        val target = jar(directory.resolve("app.jar"), "old")
        val updates = Files.createDirectory(directory.resolve("pending"))
        Files.createDirectory(updates.resolve(".qavlen-staging"))
        val staged = jar(updates.resolve("app-2.jar"), "new")
        return Fixture(target, staged, updates.resolve("app.properties"), sha256(target), sha256(staged))
    }

    private fun install(fixture: Fixture): InstallerResult =
        ExternalUpdateInstaller.install(fixture.manifest, fixture.target.parent, fixture.target)

    private fun writeManifest(fixture: Fixture, pid: Long, started: Instant, configure: Properties.() -> Unit = {}) {
        val properties = Properties().apply {
            setProperty("version", "2.0.0")
            setProperty("installationRoot", fixture.target.parent.toString())
            setProperty("target", fixture.target.toString())
            setProperty("file", fixture.staged.toString())
            setProperty("sha256", fixture.updateHash)
            setProperty("targetSha256", fixture.originalHash)
            setProperty("ownerPid", pid.toString())
            setProperty("ownerStartedAt", started.toString())
            configure()
        }
        Files.newOutputStream(fixture.manifest).use { properties.store(it, null) }
    }

    private fun jar(path: Path, version: String): Path {
        JarOutputStream(Files.newOutputStream(path)).use { output ->
            output.putNextEntry(JarEntry("version.txt"))
            output.write(version.toByteArray())
            output.closeEntry()
        }
        return path
    }

    private fun sha256(path: Path): String = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)))

    private data class Fixture(
        val target: Path,
        val staged: Path,
        val manifest: Path,
        val originalHash: String,
        val updateHash: String,
    )
}
