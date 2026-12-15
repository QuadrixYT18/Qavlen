package de.quadrixyt.qavlen.game.runtime

import de.quadrixyt.qavlen.game.model.GamePlayerId
import de.quadrixyt.qavlen.game.model.GameResult
import de.quadrixyt.qavlen.game.model.GameState
import de.quadrixyt.qavlen.game.model.TeamId

/** Lifecycle and membership events emitted by a game instance. */
public sealed interface GameEvent {
    public data class PlayerJoining(
        public val player: GamePlayerId,
        override var cancelled: Boolean = false,
        override var cancellationReason: String? = null,
    ) : CancellableGameEvent
    public data class MatchStarting(
        override var cancelled: Boolean = false,
        override var cancellationReason: String? = null,
    ) : CancellableGameEvent
    public data class MatchEnding(
        override var cancelled: Boolean = false,
        override var cancellationReason: String? = null,
    ) : CancellableGameEvent
    public data class MatchStarted(public val gameId: String) : GameEvent
    public data class MatchEnded(public val result: GameResult) : GameEvent
    public data class MatchDrawn(public val result: GameResult) : GameEvent
    public data class MatchReset(public val gameId: String) : GameEvent
    public data class PlayerDisconnected(public val player: GamePlayerId) : GameEvent
    public data class PlayerReconnected(public val player: GamePlayerId) : GameEvent
    public data class PlayerRespawned(public val player: GamePlayerId) : GameEvent
    public data class StateChanged(public val previous: GameState, public val current: GameState) : GameEvent
    public data class PlayerJoined(public val player: GamePlayerId) : GameEvent
    public data class PlayerLeft(public val player: GamePlayerId) : GameEvent
    public data class PlayerEliminated(public val player: GamePlayerId, public val cause: String?) : GameEvent
    public data class TeamChanged(public val player: GamePlayerId, public val team: TeamId?) : GameEvent
    public data class ScoreChanged(public val player: GamePlayerId, public val score: Long) : GameEvent
    public data class Completed(public val result: GameResult) : GameEvent
}

/** An event listeners may cancel before the operation changes match state. */
public interface CancellableGameEvent : GameEvent {
    public var cancelled: Boolean
    public var cancellationReason: String?
}

/** Receives game events synchronously on the thread that performed the operation. */
public fun interface GameEventListener {
    public fun onEvent(event: GameEvent)
}

/** Java-friendly access to IDs carried by events that Kotlin models with inline classes. */
public object GameEventJava {
    @JvmStatic public fun playerId(event: GameEvent): String? = when (event) {
        is GameEvent.PlayerJoining -> event.player.value
        is GameEvent.PlayerJoined -> event.player.value
        is GameEvent.PlayerLeft -> event.player.value
        is GameEvent.PlayerDisconnected -> event.player.value
        is GameEvent.PlayerReconnected -> event.player.value
        is GameEvent.PlayerEliminated -> event.player.value
        is GameEvent.PlayerRespawned -> event.player.value
        is GameEvent.TeamChanged -> event.player.value
        is GameEvent.ScoreChanged -> event.player.value
        else -> null
    }

    @JvmStatic public fun teamId(event: GameEvent): String? = (event as? GameEvent.TeamChanged)?.team?.value

    @JvmStatic public fun gameId(event: GameEvent): String? = when (event) {
        is GameEvent.MatchStarted -> event.gameId
        is GameEvent.MatchReset -> event.gameId
        is GameEvent.MatchEnded -> event.result.gameId.value
        is GameEvent.MatchDrawn -> event.result.gameId.value
        is GameEvent.Completed -> event.result.gameId.value
        else -> null
    }

    @JvmStatic public fun result(event: GameEvent): GameResult? = when (event) {
        is GameEvent.MatchEnded -> event.result
        is GameEvent.MatchDrawn -> event.result
        is GameEvent.Completed -> event.result
        else -> null
    }
}
