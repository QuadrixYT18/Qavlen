package de.quadrixyt.qavlen.updater.paper

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class PaperPluginJarTest {
    @TempDir
    lateinit var temp: Path

    @Test
    fun `updates use the configured plugin directory and retain a distinct release file name`() {
        val plugins = Files.createDirectory(temp.resolve("server-plugins"))
        val update = plugins.resolve("next-version")
        val installed = writeJar(plugins.resolve("LandClaim-1.1.0.jar"), installedIdentity)

        assertEquals(update, paperUpdateDirectory(plugins, "next-version"))
        assertEquals(update, paperUpdateDirectory(plugins, update.toString()))
        assertNull(paperUpdateDirectory(plugins, ""))
        assertFailsWith<IllegalArgumentException> { paperUpdateDirectory(plugins, ".") }
        validatePaperStageTarget(update, installed, "LandClaim", "LandClaim-1.2.0.jar")

        Files.createDirectory(update)
        Files.writeString(plugins.resolve("LandClaim-1.2.0.jar"), "another installed file")
        assertFailsWith<IllegalArgumentException> {
            validatePaperStageTarget(update, installed, "LandClaim", "LandClaim-1.2.0.jar")
        }
        assertFailsWith<IllegalArgumentException> {
            validatePaperStageTarget(update, installed, "LandClaim", "../LandClaim-1.2.0.jar")
        }
    }

    @Test
    fun `matches the original jar behind Paper's remap cache`() {
        val plugins = Files.createDirectory(temp.resolve("plugins"))
        val original = writeJar(plugins.resolve("LandClaim-1.1.0.jar"), installedIdentity)
        val cache = Files.createDirectory(plugins.resolve(".paper-remapped"))
        val remapped = writeJar(cache.resolve("LandClaim.jar"), installedIdentity)
        assertEquals(original, findInstalledPluginJar(plugins, remapped, installedIdentity))

        writeJar(plugins.resolve("LandClaim-copy.jar"), installedIdentity)
        assertFailsWith<IllegalStateException> { findInstalledPluginJar(plugins, remapped, installedIdentity) }
    }

    @Test
    fun `rejects a second update for the same plugin even if its file extension differs`() {
        val installed = writeJar(temp.resolve("LandClaim-1.1.0.jar"), installedIdentity)
        val updatePath = Files.createDirectory(temp.resolve("update"))
        writeJar(updatePath.resolve("other.jar"), installedIdentity.copy(name = "Other"))
        validatePaperStageTarget(updatePath, installed, "LandClaim", "LandClaim-1.2.0.jar")

        writeJar(updatePath.resolve("manual-update"), candidateIdentity)
        assertFailsWith<IllegalArgumentException> {
            validatePaperStageTarget(updatePath, installed, "LandClaim", "LandClaim-1.2.0.jar")
        }
    }

    @Test
    fun `verifies identity version platform compatibility and entry point`() {
        val candidate = temp.resolve("release.jar")
        writeJar(candidate, candidateIdentity, paper = true)
        validatePaperJar(candidate, installedIdentity, "v1.2.0", "26.3", true)

        writeJar(candidate, candidateIdentity.copy(name = "OtherPlugin"))
        assertFailsWith<IllegalArgumentException> { validatePaperJar(candidate, installedIdentity, "1.2.0", "26.3", false) }

        writeJar(candidate, candidateIdentity.copy(main = "example.OtherMain"))
        assertFailsWith<IllegalArgumentException> { validatePaperJar(candidate, installedIdentity, "1.2.0", "26.3", false) }

        writeJar(candidate, installedIdentity)
        assertFailsWith<IllegalArgumentException> { validatePaperJar(candidate, installedIdentity, "1.2.0", "26.3", false) }
        assertFailsWith<IllegalArgumentException> { validatePaperJar(candidate, installedIdentity, "1.1.0", "26.3", false) }

        writeJar(candidate, candidateIdentity, api = "26.4")
        assertFailsWith<IllegalArgumentException> { validatePaperJar(candidate, installedIdentity, "1.2.0", "26.3", false) }

        writeJar(candidate, candidateIdentity, paper = true, api = "none")
        assertFailsWith<IllegalArgumentException> { validatePaperJar(candidate, installedIdentity, "1.2.0", "26.3", false) }

        writeJar(candidate, candidateIdentity, folia = false)
        assertFailsWith<IllegalArgumentException> { validatePaperJar(candidate, installedIdentity, "1.2.0", "26.3", true) }
        validatePaperJar(candidate, installedIdentity, "1.2.0", "26.3", false)

        writeJar(candidate, candidateIdentity, includeClass = false)
        assertFailsWith<IllegalArgumentException> { validatePaperJar(candidate, installedIdentity, "1.2.0", "26.3", false) }
    }

    private fun writeJar(
        path: Path,
        identity: PaperPluginIdentity,
        paper: Boolean = false,
        api: String = "26.3",
        folia: Boolean = true,
        includeClass: Boolean = true,
    ): Path = path.also {
        JarOutputStream(Files.newOutputStream(path)).use { jar ->
            val descriptor = if (paper) "paper-plugin.yml" else "plugin.yml"
            jar.putNextEntry(JarEntry(descriptor))
            jar.write(
                """
                name: ${identity.name}
                main: ${identity.main}
                version: "${identity.version}"
                api-version: "$api"
                folia-supported: $folia
                """.trimIndent().encodeToByteArray(),
            )
            jar.closeEntry()
            if (includeClass) {
                jar.putNextEntry(JarEntry(identity.main.replace('.', '/') + ".class"))
                jar.write(byteArrayOf(0xCA.toByte(), 0xFE.toByte(), 0xBA.toByte(), 0xBE.toByte(), 0, 0, 0, 69))
                jar.closeEntry()
            }
        }
    }

    private val installedIdentity = PaperPluginIdentity("LandClaim", "example.Plugin", "1.1.0")
    private val candidateIdentity = installedIdentity.copy(version = "1.2.0")
}
