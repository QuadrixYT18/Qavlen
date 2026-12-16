package de.quadrixyt.qavlen.game.paper

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class PaperArenaFilesTest {
    @TempDir
    lateinit var root: File

    private val template = WorldId("Arena_Template", "minecraft", "arena_template")
    private val arena = WorldId("Arena_1", "minecraft", "arena_1")

    private val files get() = PaperArenaFiles(root, File(root, "world"))

    private fun file(path: String): File = File(root, path).apply {
        parentFile.mkdirs()
        writeText(path)
    }

    @Test
    fun `dimension template in the world container is copied to the dimension folder`() {
        file("Arena_Template/region/r.0.0.mca")
        file("Arena_Template/data/paper/metadata.dat")
        file("Arena_Template/data/paper/level_overrides.dat")
        file("Arena_Template/session.lock")

        val found = files.findTemplate(template)
        files.copy(found, arena)

        assertEquals(TemplateLayout.DIMENSION, found.layout)
        val copy = File(root, "world/dimensions/minecraft/arena_1")
        assertTrue(File(copy, "region/r.0.0.mca").isFile)
        assertTrue(File(copy, "data/paper/level_overrides.dat").isFile)
        assertFalse(File(copy, "data/paper/metadata.dat").exists())
        assertFalse(File(copy, "session.lock").exists())
        assertFalse(File(root, "Arena_1").exists())
    }

    @Test
    fun `template created at runtime is found in the dimension folder`() {
        file("world/dimensions/minecraft/arena_template/region/r.0.0.mca")

        val found = files.findTemplate(template)

        assertEquals(File(root, "world/dimensions/minecraft/arena_template"), found.directory)
        assertEquals(TemplateLayout.DIMENSION, found.layout)
    }

    @Test
    fun `world container template wins over the dimension folder`() {
        file("Arena_Template/region/r.0.0.mca")
        file("world/dimensions/minecraft/arena_template/region/r.0.0.mca")

        assertEquals(File(root, "Arena_Template"), files.findTemplate(template).directory)
    }

    @Test
    fun `legacy template is copied to the world container for Paper to import`() {
        file("Arena_Template/level.dat")
        file("Arena_Template/region/r.0.0.mca")
        file("Arena_Template/uid.dat")

        val found = files.findTemplate(template)
        files.copy(found, arena)

        assertEquals(TemplateLayout.LEGACY, found.layout)
        assertTrue(File(root, "Arena_1/level.dat").isFile)
        assertFalse(File(root, "Arena_1/uid.dat").exists())
        assertFalse(File(root, "world/dimensions/minecraft/arena_1").exists())
    }

    @Test
    fun `missing or unusable template is an error`() {
        assertThrows(IllegalArgumentException::class.java) { files.findTemplate(template) }

        file("Arena_Template/notes.txt")

        assertThrows(IllegalArgumentException::class.java) { files.findTemplate(template) }
    }

    @Test
    fun `existing data in either location blocks a clone`() {
        files.requireUnused(arena)
        file("world/dimensions/minecraft/arena_1/region/r.0.0.mca")
        assertThrows(IllegalArgumentException::class.java) { files.requireUnused(arena) }

        files.delete(arena)
        file("Arena_1/level.dat")
        assertThrows(IllegalArgumentException::class.java) { files.requireUnused(arena) }

        files.delete(arena)
        files.requireUnused(arena)
    }

    @Test
    fun `world loaded from another folder is rejected`() {
        val dimension = ArenaTemplate(File(root, "Arena_Template"), TemplateLayout.DIMENSION)

        files.requireAdopted(dimension, arena, File(root, "world/dimensions/minecraft/arena_1"))

        assertThrows(IllegalStateException::class.java) {
            files.requireAdopted(dimension, arena, File(root, "Arena_1"))
        }
    }

    @Test
    fun `legacy copy that Paper did not import is rejected`() {
        val legacy = ArenaTemplate(File(root, "Arena_Template"), TemplateLayout.LEGACY)
        file("Arena_1/level.dat")

        assertThrows(IllegalStateException::class.java) {
            files.requireAdopted(legacy, arena, File(root, "world/dimensions/minecraft/arena_1"))
        }
    }
}
