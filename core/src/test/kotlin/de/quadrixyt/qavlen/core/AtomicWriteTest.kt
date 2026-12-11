package de.quadrixyt.qavlen.core

import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import kotlin.io.path.isSymbolicLink
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AtomicWriteTest {
    @TempDir
    lateinit var directory: Path

    @Test
    fun `keeps the permissions of the replaced file`() {
        assumeTrue("posix" in FileSystems.getDefault().supportedFileAttributeViews())
        val target = directory.resolve("config.yml")
        target.writeText("old")
        Files.setPosixFilePermissions(target, PosixFilePermissions.fromString("rw-r--r--"))

        writeAtomically(target, "new")

        assertEquals("new", target.readText())
        assertEquals("rw-r--r--", PosixFilePermissions.toString(Files.getPosixFilePermissions(target)))
    }

    @Test
    fun `writes through symbolic links`() {
        val real = directory.resolve("shared/config.yml")
        Files.createDirectories(real.parent)
        real.writeText("old")
        val link = directory.resolve("config.yml")
        try {
            Files.createSymbolicLink(link, real)
        } catch (exception: IOException) {
            assumeTrue(false, "The current Windows account or file system cannot create symbolic links: ${exception.message}")
        } catch (exception: UnsupportedOperationException) {
            assumeTrue(false, "The current file system does not support symbolic links: ${exception.message}")
        }

        writeAtomically(link, "new")

        assertTrue(link.isSymbolicLink())
        assertEquals("new", real.readText())
    }
}
