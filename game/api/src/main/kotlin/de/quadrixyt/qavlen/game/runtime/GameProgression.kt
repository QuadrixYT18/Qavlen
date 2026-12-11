package de.quadrixyt.qavlen.game.runtime

import de.quadrixyt.qavlen.game.model.GamePlayerId
import de.quadrixyt.qavlen.game.model.GameResult
import java.util.concurrent.CompletableFuture
import java.util.function.Consumer
import java.util.function.Function

/** Optional persistence or economy integration supplied by a game mode. */
public interface GameProgressionProvider {
    /** Loads the named statistics for one player. */
    public fun statistics(player: GamePlayerId): CompletableFuture<GameStatistics>

    /** Grants a reward for a completed match; implementations should make repeated result IDs idempotent. */
    public fun reward(resultId: String, result: GameResult): CompletableFuture<Unit>
}

/** Connects an optional progression provider to one match instance. */
public class GameProgression(
    private val provider: GameProgressionProvider,
    private val resultId: (GameResult) -> String,
) {
    /** Loads persisted statistics for a player through the provider. */
    public fun statistics(player: GamePlayerId): CompletableFuture<GameStatistics> = provider.statistics(player)

    /** Grants the provider's reward once when the match emits its completion event. */
    public fun attach(instance: GameInstance): AutoCloseable = attach(instance) {}

    /** Reports the reward future so the game mode can log or react to provider failures. */
    public fun attach(instance: GameInstance, onReward: (CompletableFuture<Unit>) -> Unit): AutoCloseable = instance.listen { event ->
        if (event is GameEvent.Completed) {
            val reward = runCatching { provider.reward(resultId(event.result), event.result) }
                .getOrElse { CompletableFuture.failedFuture(it) }
            onReward(reward)
        }
    }
}

/** A provider-neutral immutable statistics snapshot. */
public data class GameStatistics(public val values: Map<String, Long>) {
    init {
        require(values.keys.all(String::isNotBlank)) { "Statistic names must not be blank" }
    }
}

/** Java implementation contract for progression providers that otherwise receive inline player IDs. */
public interface GameProgressionProviderJava {
    public fun statistics(playerId: String): CompletableFuture<GameStatistics>
    public fun reward(resultId: String, result: GameResult): CompletableFuture<Void>
}

/** Bridges Java progression implementations to the platform-neutral Kotlin provider interface. */
public object GameProgressionJava {
    @JvmStatic public fun provider(javaProvider: GameProgressionProviderJava): GameProgressionProvider =
        object : GameProgressionProvider {
            override fun statistics(player: GamePlayerId): CompletableFuture<GameStatistics> = javaProvider.statistics(player.value)
            override fun reward(resultId: String, result: GameResult): CompletableFuture<Unit> {
                val completion = CompletableFuture<Unit>()
                javaProvider.reward(resultId, result).whenComplete { _, failure ->
                    if (failure == null) {
                        completion.complete(Unit)
                    } else {
                        completion.completeExceptionally(failure)
                    }
                }
                return completion
            }
        }

    @JvmStatic public fun create(
        provider: GameProgressionProviderJava,
        resultId: Function<GameResult, String>,
    ): GameProgression = GameProgression(provider(provider), resultId::apply)

    @JvmStatic public fun statistics(
        progression: GameProgression,
        playerId: String,
    ): CompletableFuture<GameStatistics> = progression.statistics(GamePlayerId(playerId))

    /** Attaches progression with a Java-friendly completion callback. */
    @JvmStatic public fun attach(
        progression: GameProgression,
        instance: GameInstance,
        onReward: Consumer<CompletableFuture<Void>>,
    ): AutoCloseable = progression.attach(instance) { reward ->
        onReward.accept(reward.thenAccept {})
    }
}
