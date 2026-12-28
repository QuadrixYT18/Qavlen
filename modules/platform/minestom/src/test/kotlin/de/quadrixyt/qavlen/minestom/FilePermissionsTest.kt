package de.quadrixyt.qavlen.minestom

import de.quadrixyt.qavlen.config.ConfigException
import net.minestom.server.command.ConsoleSender
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FilePermissionsTest {
    @TempDir
    lateinit var directory: Path

    private val alex = "11111111-1111-1111-1111-111111111111"
    private val bea = "22222222-2222-2222-2222-222222222222"

    private fun open(yaml: String): FilePermissions {
        val file = directory.resolve("permissions.yml")
        Files.writeString(file, yaml)
        return FilePermissions.open(file)
    }

    private val sample = """
        default-group: default
        groups:
          default:
            permissions: [example.version]
          moderator:
            inherits: [default]
            permissions: [example.kick, "-example.kick.admin"]
          admin:
            permissions: ["*"]
          loop-a:
            inherits: [loop-b]
            permissions: [loop.a]
          loop-b:
            inherits: [loop-a]
            permissions: [loop.b]
        players:
          "$alex": [moderator]
          Bea: [admin]
          "33333333-3333-3333-3333-333333333333": [loop-a]
          "44444444-4444-4444-4444-444444444444": [nonexistent]
    """.trimIndent()

    @Test
    fun `players without an entry get the default group`() {
        val permissions = open(sample)
        assertTrue(permissions.allows("99999999-9999-9999-9999-999999999999", "Nobody", "example.version"))
        assertFalse(permissions.allows("99999999-9999-9999-9999-999999999999", "Nobody", "example.kick"))
    }

    @Test
    fun `groups inherit and wildcards and denials work`() {
        val permissions = open(sample)
        assertTrue(permissions.allows(alex, "Alex", "example.kick"))
        assertTrue(permissions.allows(alex, "Alex", "example.version"), "inherited from default")
        assertFalse(permissions.allows(alex, "Alex", "example.kick.admin"), "a denial wins")
        assertFalse(permissions.allows(alex, "Alex", "example.ban"))
        assertTrue(permissions.allows(bea, "Bea", "anything.at.all"), "the star grants everything")
    }

    @Test
    fun `players are found by uuid or by name ignoring case`() {
        val permissions = open(sample)
        assertTrue(permissions.allows(bea, "bea", "example.ban"))
        assertTrue(permissions.allows("55555555-5555-5555-5555-555555555555", "BEA", "example.ban"))
    }

    @Test
    fun `scoped wildcards only cover their own subtree`() {
        val permissions = open("groups:\n  default:\n    permissions: [\"example.*\"]\n")
        assertTrue(permissions.allows(alex, "Alex", "example.kick"))
        assertTrue(permissions.allows(alex, "Alex", "example.a.b"))
        assertFalse(permissions.allows(alex, "Alex", "examples.kick"))
        assertFalse(permissions.allows(alex, "Alex", "other.kick"))
    }

    @Test
    fun `inheritance cycles and unknown groups do not hang or grant anything`() {
        val permissions = open(sample)
        val looping = "33333333-3333-3333-3333-333333333333"
        assertTrue(permissions.allows(looping, "Loop", "loop.a"))
        assertTrue(permissions.allows(looping, "Loop", "loop.b"))
        assertFalse(permissions.allows("44444444-4444-4444-4444-444444444444", "Ghost", "example.version"))
    }

    @Test
    fun `the console and other senders that are not players hold every permission`() {
        assertTrue(open(sample).has(ConsoleSender(), "anything"))
    }

    @Test
    fun `a missing file is created with a small example`() {
        val file = directory.resolve("new").resolve("permissions.yml")
        val permissions = FilePermissions.open(file)
        assertTrue(Files.isRegularFile(file))
        assertTrue("default-group" in Files.readString(file))
        assertTrue(permissions.allows(alex, "Alex", "example.version"))
        assertFalse(permissions.allows(alex, "Alex", "example.kick"))
    }

    @Test
    fun `edits apply on reload and a broken file keeps the previous permissions`() {
        val permissions = open(sample)
        assertFalse(permissions.allows(alex, "Alex", "example.ban"))

        Files.writeString(directory.resolve("permissions.yml"), sample.replace("permissions: [example.kick, ", "permissions: [example.kick, example.ban, "))
        assertTrue(permissions.reloadIfModified())
        assertTrue(permissions.allows(alex, "Alex", "example.ban"))
        assertFalse(permissions.reloadIfModified(), "nothing changed since the last reload")

        Files.writeString(directory.resolve("permissions.yml"), "groups: [this is not valid\n")
        assertFailsWith<ConfigException> { permissions.reload() }
        assertTrue(permissions.allows(alex, "Alex", "example.ban"), "the last good permissions stay active")
        assertEquals(true, permissions.allows(bea, "Bea", "x"))
    }
}
