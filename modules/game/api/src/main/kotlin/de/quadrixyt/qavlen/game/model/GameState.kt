package de.quadrixyt.qavlen.game.model

import java.net.URI
import java.util.UUID

/** Lifecycle states shared by game modes and platform adapters. */
public enum class GameState {
    WAITING,
    STARTING,
    RUNNING,
    ENDING,
    CLOSED,
}

/** A stable identifier for a game instance. */
@JvmInline
public value class GameId(public val value: String) {
    init {
        require(value.isNotBlank()) { "Game id must not be blank" }
    }
}

/** A stable identifier for a team within a game. */
@JvmInline
public value class TeamId(public val value: String) {
    init {
        require(value.isNotBlank()) { "Team id must not be blank" }
    }
}

/** A player reference independent of a Minecraft server implementation. */
@JvmInline
public value class GamePlayerId(public val value: String) {
    init {
        require(value.isNotBlank()) { "Player id must not be blank" }
    }
}

/** Immutable game metadata and player limits. */
public data class GameDefinition(
    public val id: GameId,
    public val minPlayers: Int,
    public val maxPlayers: Int,
    public val autoStart: Boolean = true,
    public val name: String = id.value,
    public val description: String? = null,
    public val countdown: java.time.Duration = java.time.Duration.ofSeconds(10),
) {
    init {
        require(minPlayers > 0) { "Minimum players must be positive" }
        require(maxPlayers >= minPlayers) { "Maximum players must be at least minimum players" }
        require(name.isNotBlank()) { "Game name must not be blank" }
        require(!countdown.isNegative) { "Countdown must not be negative" }
    }
}

/** Java-compatible access to properties backed by Kotlin inline identifiers. */
public object GameDefinitionJava {
    @JvmStatic public fun id(definition: GameDefinition): String = definition.id.value
}

/** Java-friendly builder for the Kotlin value-class based game definition. */
public class GameDefinitionBuilder(private val id: String) {
    private var minimumPlayers: Int = 1
    private var maximumPlayers: Int = 1
    private var startAutomatically: Boolean = true
    private var displayName: String = id
    private var gameDescription: String? = null
    private var startCountdown: java.time.Duration = java.time.Duration.ofSeconds(10)

    public fun minPlayers(value: Int): GameDefinitionBuilder = apply { minimumPlayers = value }
    public fun maxPlayers(value: Int): GameDefinitionBuilder = apply { maximumPlayers = value }
    public fun autoStart(value: Boolean): GameDefinitionBuilder = apply { startAutomatically = value }
    public fun name(value: String): GameDefinitionBuilder = apply { displayName = value }
    public fun description(value: String?): GameDefinitionBuilder = apply { gameDescription = value }
    public fun countdown(value: java.time.Duration): GameDefinitionBuilder = apply { startCountdown = value }

    public fun build(): GameDefinition = GameDefinition(
        GameId(id),
        minimumPlayers,
        maximumPlayers,
        startAutomatically,
        displayName,
        gameDescription,
        startCountdown,
    )
}

/** Kotlin DSL for constructing validated game definitions. */
public class GameDefinitionSpec internal constructor(private val id: String) {
    public var name: String = id
    public var description: String? = null
    public var minPlayers: Int = 1
    public var maxPlayers: Int = 1
    public var autoStart: Boolean = true
    public var countdown: java.time.Duration = java.time.Duration.ofSeconds(10)

    internal fun build(): GameDefinition = GameDefinition(
        id = GameId(id),
        minPlayers = minPlayers,
        maxPlayers = maxPlayers,
        autoStart = autoStart,
        name = name,
        description = description,
        countdown = countdown,
    )
}

/** Creates a validated game definition with a concise Kotlin DSL. */
public fun gameDefinition(id: String, configure: GameDefinitionSpec.() -> Unit): GameDefinition =
    GameDefinitionSpec(id).apply(configure).build()

/** A point and orientation in a named world, using block coordinates and degrees. */
public data class GameLocation(
    public val world: String,
    public val x: Double,
    public val y: Double,
    public val z: Double,
    public val yaw: Float = 0f,
    public val pitch: Float = 0f,
) {
    init {
        require(world.isNotBlank()) { "World must not be blank" }
        require(x.isFinite() && y.isFinite() && z.isFinite()) { "Coordinates must be finite" }
        require(yaw.isFinite() && pitch.isFinite()) { "Rotation must be finite" }
    }
}

/** The result of a completed game. */
public data class GameResult(
    public val gameId: GameId,
    public val winners: Set<GamePlayerId>,
    public val winningTeam: TeamId? = null,
    public val reason: String? = null,
    public val draw: Boolean = false,
) {
    init {
        require(!draw || winners.isEmpty() && winningTeam == null) { "A drawn game cannot declare winners" }
    }
}

/** Java-friendly constructor and accessors for results whose game and team IDs are inline Kotlin values. */
public object GameResultJava {
    @JvmStatic @JvmOverloads
    public fun create(
        gameId: String,
        winnerIds: Collection<String>,
        winningTeamId: String? = null,
        reason: String? = null,
        draw: Boolean = false,
    ): GameResult = GameResult(
        GameId(gameId),
        winnerIds.mapTo(linkedSetOf(), ::GamePlayerId),
        winningTeamId?.let(::TeamId),
        reason,
        draw,
    )

    @JvmStatic public fun gameId(result: GameResult): String = result.gameId.value

    @JvmStatic public fun winnerIds(result: GameResult): Set<String> = result.winners.mapTo(linkedSetOf(), GamePlayerId::value)

    @JvmStatic public fun winningTeamId(result: GameResult): String? = result.winningTeam?.value
}

/** A downloadable resource pack offered to a player by a platform adapter. */
public data class GameResourcePack(
    public val id: UUID,
    public val url: String,
    public val sha1: String? = null,
    public val required: Boolean = false,
    public val prompt: String? = null,
) {
    init {
        val uri = runCatching { URI(url) }.getOrNull()
        require(uri != null && uri.scheme in setOf("http", "https") && uri.host != null) {
            "Resource pack URL must be an absolute HTTP(S) URL"
        }
        require(sha1 == null || sha1.matches(Regex("[0-9a-fA-F]{40}"))) { "Resource pack SHA-1 must contain 40 hexadecimal characters" }
    }
}

/** A named arena layout and its common spawn points. */
public data class ArenaDefinition(
    public val id: String,
    public val world: String,
    public val waitingSpawn: GameLocation,
    public val playerSpawns: List<GameLocation>,
    public val spectatorSpawn: GameLocation? = null,
    public val boundary: GameBoundary? = null,
    /** Optional platform-specific map template identifier used when allocating an instance. */
    public val template: String? = null,
    /** Optional team-specific spawn locations. */
    public val teamSpawns: Map<TeamId, List<GameLocation>> = emptyMap(),
    /** Maximum players allowed by this map. */
    public val maxPlayers: Int = Int.MAX_VALUE,
) {
    init {
        require(id.isNotBlank()) { "Arena id must not be blank" }
        require(world.isNotBlank()) { "Arena world must not be blank" }
        require(playerSpawns.isNotEmpty()) { "Arena must have at least one player spawn" }
        require(maxPlayers > 0) { "Arena maximum player capacity must be positive" }
        require(teamSpawns.values.all { it.isNotEmpty() }) { "Each team must have at least one spawn" }
        require(
            (listOf(waitingSpawn) + playerSpawns + listOfNotNull(spectatorSpawn) + teamSpawns.values.flatten())
                .all { it.world == world },
        ) {
            "All arena locations must use arena world $world"
        }
    }
}

/** Java-friendly builder for the platform-neutral arena model. */
public class ArenaDefinitionBuilder(private val id: String, private val world: String) {
    private var waiting: GameLocation? = null
    private val playerLocations: MutableList<GameLocation> = mutableListOf()
    private var spectator: GameLocation? = null
    private var arenaBoundary: GameBoundary? = null
    private var templateName: String? = null
    private val teamLocations: MutableMap<TeamId, MutableList<GameLocation>> = linkedMapOf()
    private var playerLimit: Int = Int.MAX_VALUE

    public fun waitingSpawn(location: GameLocation): ArenaDefinitionBuilder = apply { waiting = location }
    public fun playerSpawn(location: GameLocation): ArenaDefinitionBuilder = apply { playerLocations += location }
    public fun spectatorSpawn(location: GameLocation?): ArenaDefinitionBuilder = apply { spectator = location }
    public fun boundary(value: GameBoundary?): ArenaDefinitionBuilder = apply { arenaBoundary = value }
    public fun template(value: String?): ArenaDefinitionBuilder = apply { templateName = value }
    public fun maxPlayers(value: Int): ArenaDefinitionBuilder = apply { playerLimit = value }
    public fun teamSpawn(teamId: String, location: GameLocation): ArenaDefinitionBuilder = apply {
        teamLocations.getOrPut(TeamId(teamId), ::mutableListOf).add(location)
    }

    public fun build(): ArenaDefinition = ArenaDefinition(
        id = id,
        world = world,
        waitingSpawn = requireNotNull(waiting) { "Arena waiting spawn must be configured." },
        playerSpawns = playerLocations.toList(),
        spectatorSpawn = spectator,
        boundary = arenaBoundary,
        template = templateName,
        teamSpawns = teamLocations.mapValues { it.value.toList() },
        maxPlayers = playerLimit,
    )
}

/** A selectable map backed by an arena definition. */
public data class GameMap(
    public val id: String,
    public val displayName: String,
    public val arena: ArenaDefinition,
    public val description: String? = null,
) {
    init {
        require(id.isNotBlank()) { "Map id must not be blank" }
        require(displayName.isNotBlank()) { "Map display name must not be blank" }
    }
}

/** Rectangular arena bounds, inclusive of the minimum and maximum corners. */
public data class GameBoundary(
    public val minX: Double,
    public val minY: Double,
    public val minZ: Double,
    public val maxX: Double,
    public val maxY: Double,
    public val maxZ: Double,
) {
    init {
        require(listOf(minX, minY, minZ, maxX, maxY, maxZ).all(Double::isFinite))
        require(minX <= maxX && minY <= maxY && minZ <= maxZ) { "Minimum boundary must not exceed maximum boundary" }
    }

    public fun contains(location: GameLocation): Boolean =
        location.x in minX..maxX && location.y in minY..maxY && location.z in minZ..maxZ
}
