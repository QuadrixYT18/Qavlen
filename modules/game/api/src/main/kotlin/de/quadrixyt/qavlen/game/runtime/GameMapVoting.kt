package de.quadrixyt.qavlen.game.runtime

import de.quadrixyt.qavlen.game.model.GameMap
import de.quadrixyt.qavlen.game.model.GamePlayerId

/** Thread-safe vote collection and deterministic map selection for one lobby. */
public class GameMapVoting(maps: Collection<GameMap>) {
    private val lock = Any()
    private val availableMaps = maps.associateBy(GameMap::id)
    private val votes = mutableMapOf<GamePlayerId, String>()

    init {
        require(availableMaps.isNotEmpty()) { "At least one map is required" }
        require(availableMaps.size == maps.size) { "Map ids must be unique" }
    }

    /** Replaces a player's current vote. Returns false for an unknown map. */
    public fun vote(player: GamePlayerId, mapId: String): Boolean = synchronized(lock) {
        if (mapId !in availableMaps) return false
        votes[player] = mapId
        true
    }

    /** Removes the player's vote if present. */
    public fun removeVote(player: GamePlayerId): Boolean = synchronized(lock) { votes.remove(player) != null }

    /** Returns an immutable count for every map, including maps with no votes. */
    public fun results(): Map<GameMap, Int> = synchronized(lock) {
        availableMaps.values.associateWith { map -> votes.values.count { it == map.id } }
    }

    /** Selects the highest-voted map; ties use map id order for reproducible results. */
    public fun select(): GameMap = synchronized(lock) {
        availableMaps.values.minWithOrNull(
            compareByDescending<GameMap> { map -> votes.values.count { it == map.id } }
                .thenBy(GameMap::id),
        ) ?: error("At least one map is required")
    }
}

/** Java-friendly access to map voting, whose player IDs are inline Kotlin values. */
public object GameMapVotingJava {
    @JvmStatic public fun vote(voting: GameMapVoting, playerId: String, mapId: String): Boolean =
        voting.vote(GamePlayerId(playerId), mapId)

    @JvmStatic public fun removeVote(voting: GameMapVoting, playerId: String): Boolean =
        voting.removeVote(GamePlayerId(playerId))

    @JvmStatic public fun results(voting: GameMapVoting): Map<GameMap, Int> = voting.results()

    @JvmStatic public fun select(voting: GameMapVoting): GameMap = voting.select()
}
