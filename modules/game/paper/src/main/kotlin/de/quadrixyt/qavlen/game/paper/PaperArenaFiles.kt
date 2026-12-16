package de.quadrixyt.qavlen.game.paper

import java.io.File

/** How an arena template is stored on disk. */
internal enum class TemplateLayout {
    /** A standalone world folder with its own `level.dat`. Paper migrates it when the copy is loaded. */
    LEGACY,

    /** A single dimension folder (`region`, `data`, ...) as Paper 26 stores it. */
    DIMENSION,
}

internal data class ArenaTemplate(val directory: File, val layout: TemplateLayout)

/** A world name together with the namespaced key Paper loads it under. */
internal data class WorldId(val name: String, val namespace: String, val key: String)

/**
 * File locations of arena worlds. Paper loads a world from `<level>/dimensions/<namespace>/<key>` and only looks at
 * `<world container>/<name>` to migrate a legacy folder that contains a `level.dat`.
 */
internal class PaperArenaFiles(private val worldContainer: File, private val levelDirectory: File) {
    fun dimension(world: WorldId): File = File(levelDirectory, "dimensions/${world.namespace}/${world.key}")

    private fun standalone(world: WorldId): File = File(worldContainer, world.name)

    /**
     * Finds the template, preferring `<world container>/<name>` over the dimension folder of a world that was created
     * at runtime.
     */
    fun findTemplate(world: WorldId): ArenaTemplate {
        val candidates = listOf(standalone(world), dimension(world))
        val directory = requireNotNull(candidates.firstOrNull(File::isDirectory)) {
            "Arena template ${world.name} does not exist. Looked in " + candidates.joinToString(" and ") { it.path }
        }
        val layout = when {
            File(directory, "level.dat").isFile || File(directory, "level.dat_old").isFile -> TemplateLayout.LEGACY
            File(directory, "region").isDirectory -> TemplateLayout.DIMENSION
            else -> throw IllegalArgumentException(
                "Arena template ${world.name} at ${directory.path} contains neither level.dat nor a region folder",
            )
        }
        return ArenaTemplate(directory, layout)
    }

    fun requireUnused(world: WorldId) {
        listOf(standalone(world), dimension(world)).forEach {
            require(!it.exists()) { "Game world directory ${world.name} already exists at ${it.path}" }
        }
    }

    /**
     * Copies the template to the place where Paper will pick it up for [world]. The identity of the source world is
     * not copied, so that several clones of one template can be loaded at the same time.
     */
    fun copy(template: ArenaTemplate, world: WorldId) {
        val destination = when (template.layout) {
            TemplateLayout.LEGACY -> standalone(world)
            TemplateLayout.DIMENSION -> dimension(world)
        }
        template.directory.copyRecursively(destination, overwrite = false)
        listOf("uid.dat", "session.lock", "data/paper/metadata.dat").forEach { File(destination, it).delete() }
    }

    /** Fails unless Paper loaded the world from the copy made by [copy]. */
    fun requireAdopted(template: ArenaTemplate, world: WorldId, loadedFrom: File) {
        val expected = dimension(world)
        check(loadedFrom.canonicalFile == expected.canonicalFile) {
            "World ${world.name} was loaded from ${loadedFrom.path} instead of the template copy at ${expected.path}"
        }
        check(template.layout != TemplateLayout.LEGACY || !File(standalone(world), "level.dat").exists()) {
            "Paper did not import the legacy template copy at ${standalone(world).path}"
        }
    }

    /** Removes all data of an unloaded arena world. */
    fun delete(world: WorldId) {
        listOf(standalone(world), dimension(world)).forEach {
            check(!it.exists() || it.deleteRecursively()) { "World directory ${it.path} could not be removed" }
        }
    }
}
