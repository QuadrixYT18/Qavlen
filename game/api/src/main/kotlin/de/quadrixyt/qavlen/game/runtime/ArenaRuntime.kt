package de.quadrixyt.qavlen.game.runtime

import de.quadrixyt.qavlen.game.model.ArenaDefinition
import de.quadrixyt.qavlen.game.model.GameLocation
import de.quadrixyt.qavlen.game.model.TeamId

/** A prepared arena exposed to the mode logic. */
public interface GameArena {
    public val definition: ArenaDefinition
    public val world: de.quadrixyt.qavlen.game.platform.GameWorld
    public fun spawnFor(playerIndex: Int): GameLocation

    /** Returns a team spawn when defined, otherwise uses the standard player spawn list. */
    public fun spawnFor(team: TeamId, playerIndex: Int): GameLocation =
        definition.teamSpawns[team]?.let { spawns -> spawns[Math.floorMod(playerIndex, spawns.size)] }
            ?: spawnFor(playerIndex)
    public fun contains(location: GameLocation): Boolean
    public fun block(x: Int, y: Int, z: Int, block: String): Boolean = world.setBlock(x, y, z, block)
    public fun block(x: Int, y: Int, z: Int): String? = world.block(x, y, z)
    public fun setTime(time: Long): Unit = world.setTime(time)
    public fun setStorming(storming: Boolean): Unit = world.setStorming(storming)
    public fun setGameRule(rule: String, value: String): Boolean = world.setGameRule(rule, value)

    /** Restores the underlying arena world before it is reused for another match. */
    public fun reset(): java.util.concurrent.CompletableFuture<Unit> = world.reset()
    public fun close(): java.util.concurrent.CompletableFuture<Boolean>
}

/** Kotlin DSL for creating validated arena definitions. */
public class ArenaDefinitionSpec internal constructor(private val id: String) {
    public var world: String = id
    public lateinit var waitingSpawn: GameLocation
    public val playerSpawns: MutableList<GameLocation> = mutableListOf()
    public var spectatorSpawn: GameLocation? = null
    public var boundary: de.quadrixyt.qavlen.game.model.GameBoundary? = null
    public var template: String? = null
    public val teamSpawns: MutableMap<TeamId, MutableList<GameLocation>> = linkedMapOf()
    public var maxPlayers: Int = Int.MAX_VALUE

    internal fun build(): ArenaDefinition = ArenaDefinition(
        id = id,
        world = world,
        waitingSpawn = waitingSpawn,
        playerSpawns = playerSpawns.toList(),
        spectatorSpawn = spectatorSpawn,
        boundary = boundary,
        template = template,
        teamSpawns = teamSpawns.mapValues { it.value.toList() },
        maxPlayers = maxPlayers,
    )
}

/** Builds an arena layout while retaining model-level validation. */
public fun arenaDefinition(id: String, configure: ArenaDefinitionSpec.() -> Unit): ArenaDefinition =
    ArenaDefinitionSpec(id).apply(configure).build()

/** Java-friendly access to team arena spawns that use Kotlin inline team identifiers. */
public object GameArenaJava {
    @JvmStatic public fun spawnFor(arena: GameArena, teamId: String, playerIndex: Int): GameLocation =
        arena.spawnFor(TeamId(teamId), playerIndex)

    @JvmStatic public fun spawnFor(arena: GameArena, playerIndex: Int): GameLocation = arena.spawnFor(playerIndex)
}

/** Allocates independently named arenas from an existing definition. */
public interface GameArenaAllocator {
    public fun allocate(definition: ArenaDefinition, instanceName: String): java.util.concurrent.CompletableFuture<GameArena>
}

/** Creates game worlds and exposes reusable arena definitions. */
public interface GameArenaManager {
    public fun prepare(definition: ArenaDefinition): java.util.concurrent.CompletableFuture<GameArena>
    public fun allocate(definition: ArenaDefinition, instanceName: String): java.util.concurrent.CompletableFuture<GameArena>

    /** Resets an active arena to its clean state. */
    public fun reset(arenaId: String): java.util.concurrent.CompletableFuture<Boolean>
    public fun active(): Collection<GameArena>
}
