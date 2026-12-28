package de.quadrixyt.qavlen.updater.launcher

import de.quadrixyt.qavlen.updater.standalone.StandaloneUpdates
import org.junit.jupiter.api.io.TempDir
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.time.Instant
import java.util.HexFormat
import java.util.Properties
import java.util.jar.Attributes
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import java.util.jar.Manifest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class UpdateLauncherTest {
    @TempDir
    lateinit var sandbox: Path

    private val mainClass = FakeApplication::class.java.name

    private fun appJar(path: Path, version: String, entryPoint: String? = mainClass): Path {
        val manifest = Manifest().apply {
            mainAttributes[Attributes.Name.MANIFEST_VERSION] = "1.0"
            entryPoint?.let { mainAttributes[Attributes.Name.MAIN_CLASS] = it }
        }
        JarOutputStream(Files.newOutputStream(path), manifest).use { output ->
            val resource = mainClass.replace('.', '/') + ".class"
            output.putNextEntry(JarEntry(resource))
            output.write(FakeApplication::class.java.classLoader.getResourceAsStream(resource)!!.readBytes())
            output.closeEntry()
            output.putNextEntry(JarEntry("version.txt"))
            output.write(version.toByteArray())
            output.closeEntry()
        }
        return path
    }

    private fun sha256(path: Path): String = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)))

    /** Stages [update] for [app] the way UpdateStaging does, owned by a process that no longer exists. */
    private fun stage(app: Path, update: Path, brokenDigest: Boolean = false) {
        val updates = Files.createDirectories(app.resolveSibling("updates"))
        Files.createDirectories(updates.resolve(".qavlen-staging"))
        val staged = Files.move(update, updates.resolve(app.fileName.toString()))
        val manifest = StandaloneUpdates.manifestOf(app)
        Files.createDirectories(manifest.parent)
        val owner = ProcessHandle.current()
        val properties = Properties().apply {
            setProperty("version", "2.0.0")
            setProperty("installationRoot", app.parent.toString())
            setProperty("target", app.toString())
            setProperty("file", staged.toString())
            setProperty("sha256", if (brokenDigest) "0".repeat(64) else sha256(staged))
            setProperty("targetSha256", sha256(app))
            setProperty("ownerPid", owner.pid().toString())
            setProperty("ownerStartedAt", Instant.now().minusSeconds(3600).toString())
        }
        Files.newOutputStream(manifest).use { properties.store(it, null) }
    }

    @Test
    fun `installs a staged update before starting the application`() {
        val directory = sandbox.toRealPath()
        val app = appJar(directory.resolve("app.jar"), "old")
        stage(app, appJar(directory.resolve("next.jar"), "new"))
        val log = directory.resolve("run.log")

        val code = UpdateLauncher.run(UpdateLauncher.Launch(app, arguments = listOf(log.toString())))

        assertEquals(0, code)
        assertEquals(listOf("new"), Files.readAllLines(log))
        assertTrue(Files.notExists(StandaloneUpdates.manifestOf(app)))
        assertTrue(Files.list(directory).use { files -> files.anyMatch { it.fileName.toString().contains(".bak") } }, "a backup stays")
    }

    @Test
    fun `starts the current version when the staged update is broken`() {
        val directory = sandbox.toRealPath()
        val app = appJar(directory.resolve("app.jar"), "old")
        stage(app, appJar(directory.resolve("next.jar"), "new"), brokenDigest = true)
        val log = directory.resolve("run.log")

        val code = UpdateLauncher.run(UpdateLauncher.Launch(app, arguments = listOf(log.toString())))

        assertEquals(0, code)
        assertEquals(listOf("old"), Files.readAllLines(log))
    }

    @Test
    fun `runs without any update and returns the exit code of the application`() {
        val directory = sandbox.toRealPath()
        val app = appJar(directory.resolve("app.jar"), "old")
        val log = directory.resolve("run.log")
        assertEquals(0, UpdateLauncher.run(UpdateLauncher.Launch(app, arguments = listOf(log.toString()))))
        assertEquals(listOf("old"), Files.readAllLines(log))
    }

    @Test
    fun `restarts on the restart exit code and gives up when it happens in a loop`() {
        val directory = sandbox.toRealPath()
        val app = appJar(directory.resolve("app.jar"), "old")
        val log = directory.resolve("run.log")

        val code = UpdateLauncher.run(UpdateLauncher.Launch(app, arguments = listOf(log.toString(), "restart")))

        assertEquals(UpdateLauncher.RESTART_EXIT_CODE, code)
        assertEquals(5, Files.readAllLines(log).size)
    }

    @Test
    fun `parses launcher arguments`() {
        val launch = UpdateLauncher.parse(arrayOf("--app", "server.jar", "--jvm", "-Xmx2G", "--jvm", "-ea", "--", "--port", "25565"))
        assertEquals(Path.of("server.jar"), launch.application)
        assertEquals(listOf("-Xmx2G", "-ea"), launch.jvmOptions)
        assertEquals(listOf("--port", "25565"), launch.arguments)
        assertFailsWith<IllegalArgumentException> { UpdateLauncher.parse(arrayOf("--jvm", "-ea")) }
        assertFailsWith<IllegalArgumentException> { UpdateLauncher.parse(arrayOf("--app")) }
        assertFailsWith<IllegalArgumentException> { UpdateLauncher.parse(arrayOf("--bogus")) }
    }

    @Test
    fun `finds the running jar and refuses to update an application that is not packaged`() {
        val jar = appJar(sandbox.toRealPath().resolve("app.jar"), "old")
        URLClassLoader(arrayOf(jar.toUri().toURL()), null).use { loader ->
            val application = loader.loadClass(mainClass)
            assertEquals(jar, StandaloneUpdates.runningJar(application))
        }
        assertFailsWith<IllegalStateException> { StandaloneUpdates.runningJar(UpdateLauncherTest::class.java) }
        assertEquals(jar.resolveSibling(".qavlen-updates/pending.properties"), StandaloneUpdates.manifestOf(jar))
    }

    @Test
    fun `only newer releases of the same application are accepted`() {
        val directory = sandbox.toRealPath()
        val same = appJar(directory.resolve("same.jar"), "new")
        val other = appJar(directory.resolve("other.jar"), "new", entryPoint = "other.Main")
        StandaloneUpdates.validate(same, "2.0.0", "1.0.0", mainClass)
        assertFailsWith<IllegalArgumentException> { StandaloneUpdates.validate(same, "1.0.0", "1.0.0", mainClass) }
        assertFailsWith<IllegalArgumentException> { StandaloneUpdates.validate(same, "0.9.0", "1.0.0", mainClass) }
        assertFailsWith<IllegalArgumentException> { StandaloneUpdates.validate(other, "2.0.0", "1.0.0", mainClass) }
    }
}
