package de.quadrixyt.qavlen.game.runtime

import de.quadrixyt.qavlen.game.model.GameDefinition
import de.quadrixyt.qavlen.game.model.GamePlayerId
import de.quadrixyt.qavlen.game.model.GameResult
import de.quadrixyt.qavlen.game.model.GameState
import de.quadrixyt.qavlen.game.model.TeamId
import java.time.Duration
import java.util.function.Consumer
import java.util.function.LongConsumer

/** A named team and its presentation metadata. */
public data class GameTeam(
    public val id: TeamId,
    public val displayName: String,
    public val maxPlayers: Int,
    public val color: String? = null,
) {
    init {
        require(displayName.isNotBlank()) { "Team display name must not be blank" }
        require(maxPlayers > 0) { "Team maximum players must be positive" }
    }
}

/** Platform-neutral operations and state for one running or waiting game. */
public interface GameInstance : AutoCloseable {
    public val definition: GameDefinition
    public val state: GameState
    public val players: Set<GamePlayerId>
    public val teams: Map<TeamId, GameTeam>
    public val result: GameResult?

    /** Registers a listener and returns a subscription that removes it when closed. */
    public fun listen(listener: GameEventListener): AutoCloseable

    /** Adds a player when the game accepts players and has capacity. */
    public fun join(player: GamePlayerId): Boolean

    /** Removes a player and their team assignment. */
    public fun leave(player: GamePlayerId): Boolean

    /** Marks a connected member offline while retaining their match membership for reconnect. */
    public fun disconnect(player: GamePlayerId): Boolean

    /** Restores a disconnected member while the match still accepts reconnects. */
    public fun reconnect(player: GamePlayerId): Boolean

    /** Marks a current player eliminated without removing them from the game. */
    public fun eliminate(player: GamePlayerId, cause: String? = null): Boolean

    /** Returns whether the player has been eliminated from the active round. */
    public fun isEliminated(player: GamePlayerId): Boolean

    /** Clears elimination when the active mode permits a respawn. */
    public fun respawn(player: GamePlayerId): Boolean

    /** Returns a player's current team, if assigned. */
    public fun teamOf(player: GamePlayerId): TeamId?

    /** Returns the current score for a player. */
    public fun score(player: GamePlayerId): Long

    /** Adds [delta] to a player's score. */
    public fun addScore(player: GamePlayerId, delta: Long): Long

    /** Sets a player's score. */
    public fun setScore(player: GamePlayerId, score: Long)

    /** A clock whose ticks use the host platform's game scheduler. */
    public fun clock(period: Duration, onTick: (Long) -> Unit): AutoCloseable

    /** Adds a team before play starts. */
    public fun addTeam(team: GameTeam)

    /** Assigns a current player to a team with capacity. */
    public fun assignTeam(player: GamePlayerId, team: TeamId): Boolean

    /** Assigns the player to the currently smallest unlocked team. */
    public fun assignTeamBalanced(player: GamePlayerId): TeamId?

    /** Locks or unlocks a team for manual and automatic assignment. */
    public fun setTeamLocked(team: TeamId, locked: Boolean)

    public fun isTeamLocked(team: TeamId): Boolean

    /** Moves from waiting to starting. */
    public fun start(): Boolean

    /** Starts after the definition's configured countdown and can be cancelled by closing the returned handle. */
    public fun startCountdown(onTick: (Duration) -> Unit = {}): AutoCloseable

    /** Moves from starting to running. */
    public fun begin(): Boolean

    /** Moves from running to ending without yet recording the result. */
    public fun end(): Boolean

    /** Completes the match and records its result. */
    public fun finish(result: GameResult): Boolean

    /** Ends the match and records all members of the winning team as winners. */
    public fun finishForTeam(team: TeamId, reason: String? = null): Boolean

    /** Ends the match and records a single winning player. */
    public fun finishForPlayer(player: GamePlayerId, reason: String? = null): Boolean

    /** Completes the match as a draw after running normal end-event cancellation. */
    public fun draw(reason: String? = null): Boolean

    /** Returns to waiting after a completed game. */
    public fun reset(): Boolean

    /** Runs a countdown on the platform's main game thread. */
    public fun countdown(duration: Duration, onTick: (Duration) -> Unit, onComplete: () -> Unit): AutoCloseable

    override fun close()
}

/** Creates game instances with shared validation and lifecycle behavior. */
public fun interface GameFactory : AutoCloseable {
    public fun create(definition: GameDefinition): GameInstance

    override fun close(): Unit = Unit

    /** Creates another independent instance from the same registered game definition. */
    public fun rematch(definition: GameDefinition): GameInstance = create(definition)
}

/** Java-friendly access to game operations whose Kotlin signatures use inline player/team identifiers. */
public object GameInstanceJava {
    @JvmStatic public fun clock(game: GameInstance, period: Duration, onTick: LongConsumer): AutoCloseable =
        game.clock(period, onTick::accept)

    @JvmStatic public fun startCountdown(game: GameInstance, onTick: Consumer<Duration>): AutoCloseable =
        game.startCountdown(onTick::accept)

    @JvmStatic public fun countdown(
        game: GameInstance,
        duration: Duration,
        onTick: Consumer<Duration>,
        onComplete: Runnable,
    ): AutoCloseable = game.countdown(duration, onTick::accept, onComplete::run)

    @JvmStatic public fun join(game: GameInstance, playerId: String): Boolean = game.join(GamePlayerId(playerId))

    @JvmStatic public fun leave(game: GameInstance, playerId: String): Boolean = game.leave(GamePlayerId(playerId))

    @JvmStatic public fun disconnect(game: GameInstance, playerId: String): Boolean = game.disconnect(GamePlayerId(playerId))

    @JvmStatic public fun reconnect(game: GameInstance, playerId: String): Boolean = game.reconnect(GamePlayerId(playerId))

    @JvmStatic @JvmOverloads
    public fun eliminate(game: GameInstance, playerId: String, cause: String? = null): Boolean =
        game.eliminate(GamePlayerId(playerId), cause)

    @JvmStatic public fun isEliminated(game: GameInstance, playerId: String): Boolean = game.isEliminated(GamePlayerId(playerId))

    @JvmStatic public fun respawn(game: GameInstance, playerId: String): Boolean = game.respawn(GamePlayerId(playerId))

    @JvmStatic public fun teamOf(game: GameInstance, playerId: String): String? = game.teamOf(GamePlayerId(playerId))?.value

    @JvmStatic public fun score(game: GameInstance, playerId: String): Long = game.score(GamePlayerId(playerId))

    @JvmStatic public fun addScore(game: GameInstance, playerId: String, delta: Long): Long =
        game.addScore(GamePlayerId(playerId), delta)

    @JvmStatic public fun setScore(game: GameInstance, playerId: String, score: Long): Unit =
        game.setScore(GamePlayerId(playerId), score)

    @JvmStatic public fun addTeam(game: GameInstance, id: String, displayName: String, maxPlayers: Int, color: String? = null): Unit =
        game.addTeam(GameTeam(TeamId(id), displayName, maxPlayers, color))

    @JvmStatic public fun assignTeam(game: GameInstance, playerId: String, teamId: String): Boolean =
        game.assignTeam(GamePlayerId(playerId), TeamId(teamId))

    @JvmStatic public fun assignTeamBalanced(game: GameInstance, playerId: String): String? =
        game.assignTeamBalanced(GamePlayerId(playerId))?.value

    @JvmStatic public fun setTeamLocked(game: GameInstance, teamId: String, locked: Boolean): Unit =
        game.setTeamLocked(TeamId(teamId), locked)

    @JvmStatic public fun isTeamLocked(game: GameInstance, teamId: String): Boolean = game.isTeamLocked(TeamId(teamId))

    @JvmStatic @JvmOverloads
    public fun finishForPlayer(game: GameInstance, playerId: String, reason: String? = null): Boolean =
        game.finishForPlayer(GamePlayerId(playerId), reason)

    @JvmStatic @JvmOverloads
    public fun finishForTeam(game: GameInstance, teamId: String, reason: String? = null): Boolean =
        game.finishForTeam(TeamId(teamId), reason)

    @JvmStatic public fun finish(
        game: GameInstance,
        winnerIds: Collection<String>,
        winningTeamId: String? = null,
        reason: String? = null,
    ): Boolean {
        val winners = winnerIds.mapTo(linkedSetOf(), ::GamePlayerId)
        if (!game.players.containsAll(winners)) return false
        val winningTeam = winningTeamId?.let(::TeamId)
        if (winningTeam != null && winningTeam !in game.teams) return false
        if (winningTeam != null && (winners.isEmpty() || winners.any { game.teamOf(it) != winningTeam })) return false
        return game.end() && game.finish(GameResult(game.definition.id, winners, winningTeam, reason))
    }
}
