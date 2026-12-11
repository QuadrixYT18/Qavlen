package de.quadrixyt.qavlen.game.runtime

import de.quadrixyt.qavlen.game.model.GameDefinition
import de.quadrixyt.qavlen.game.model.GameId
import de.quadrixyt.qavlen.game.model.GameMap
import de.quadrixyt.qavlen.game.model.GamePlayerId
import de.quadrixyt.qavlen.game.model.GameResult
import de.quadrixyt.qavlen.game.model.GameState
import de.quadrixyt.qavlen.game.model.GameStatistics
import de.quadrixyt.qavlen.game.model.TeamId
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Duration
import java.util.UUID
import java.util.concurrent.CompletableFuture

class DefaultGameInstanceTest {
    @Test
    fun `automatic start happens once when minimum is reached`() {
        val game = game(minPlayers = 2, maxPlayers = 3)
        val first = GamePlayerId("first")
        val second = GamePlayerId("second")

        assertTrue(game.join(first))
        assertEquals(GameState.WAITING, game.state)
        assertTrue(game.join(second))
        assertEquals(GameState.STARTING, game.state)
        assertFalse(game.join(GamePlayerId("third")))
    }

    @Test
    fun `automatic start uses configured countdown only after minimum players join`() {
        var countdownDuration: Duration? = null
        var countdownComplete: (() -> Unit)? = null
        val instance = DefaultGameInstance(
            GameDefinition(GameId("countdown"), 2, 4, countdown = Duration.ofSeconds(7)),
            GameCountdownScheduler { duration, _, complete ->
                countdownDuration = duration
                countdownComplete = complete
                AutoCloseable {}
            },
            GameClockTaskScheduler { _, _ -> AutoCloseable {} },
        )

        assertTrue(instance.join(GamePlayerId("first")))
        assertNull(countdownDuration)
        assertTrue(instance.join(GamePlayerId("second")))
        assertEquals(Duration.ofSeconds(7), countdownDuration)
        assertEquals(GameState.WAITING, instance.state)
        countdownComplete?.invoke()
        assertEquals(GameState.STARTING, instance.state)
    }

    @Test
    fun `cancelled start countdown cannot start a later player set`() {
        val completions = mutableListOf<() -> Unit>()
        val instance = DefaultGameInstance(
            GameDefinition(GameId("cancelled-countdown"), 2, 4, countdown = Duration.ofSeconds(7)),
            GameCountdownScheduler { _, _, complete ->
                completions += complete
                AutoCloseable {}
            },
            GameClockTaskScheduler { _, _ -> AutoCloseable {} },
        )
        val first = GamePlayerId("first")
        val second = GamePlayerId("second")
        val third = GamePlayerId("third")

        assertTrue(instance.join(first))
        assertTrue(instance.join(second))
        assertTrue(instance.leave(first))
        assertTrue(instance.join(third))
        assertEquals(2, completions.size)
        completions.first().invoke() // Simulate a completion already queued when the first countdown was cancelled.
        assertEquals(GameState.WAITING, instance.state)
        completions.last().invoke()
        assertEquals(GameState.STARTING, instance.state)
    }

    @Test
    fun `completion validates winners and reset clears round state`() {
        val game = game(minPlayers = 1, maxPlayers = 2, autoStart = false)
        val player = GamePlayerId("player")
        val outsider = GamePlayerId("outsider")
        val result = GameResult(GameId("test"), winners = setOf(player))

        assertTrue(game.join(player))
        assertTrue(game.start())
        assertTrue(game.begin())
        assertTrue(game.end())
        assertFalse(game.finish(result.copy(winners = setOf(outsider))))
        assertTrue(game.finish(result))
        assertTrue(game.reset())
        assertEquals(GameState.WAITING, game.state)
        assertTrue(game.players.isEmpty())
        assertNull(game.result)
    }

    @Test
    fun `winning team results only accept assigned team members`() {
        val game = game(minPlayers = 2, maxPlayers = 2, autoStart = false)
        val redPlayer = GamePlayerId("red-player")
        val bluePlayer = GamePlayerId("blue-player")
        val red = TeamId("red")
        val blue = TeamId("blue")
        game.addTeam(GameTeam(red, "Red", 1))
        game.addTeam(GameTeam(blue, "Blue", 1))
        listOf(redPlayer, bluePlayer).forEach { assertTrue(game.join(it)) }
        assertTrue(game.assignTeam(redPlayer, red))
        assertTrue(game.assignTeam(bluePlayer, blue))
        assertTrue(game.start())
        assertTrue(game.begin())
        assertTrue(game.end())

        assertFalse(game.finish(GameResult(GameId("test"), setOf(bluePlayer), winningTeam = red)))
        assertTrue(game.finish(GameResult(GameId("test"), setOf(redPlayer), winningTeam = red)))
    }

    @Test
    fun `team assignment observes capacity and emits changes`() {
        val game = game(minPlayers = 3, maxPlayers = 3)
        val team = TeamId("red")
        val first = GamePlayerId("first")
        val second = GamePlayerId("second")
        val events = mutableListOf<GameEvent>()
        game.listen(events::add)

        game.addTeam(GameTeam(team, "Red", maxPlayers = 1))
        assertTrue(game.join(first))
        assertTrue(game.assignTeam(first, team))
        assertTrue(game.join(second))
        assertFalse(game.assignTeam(second, team))
        assertEquals(team, game.teamOf(first))
        assertTrue(events.any { it == GameEvent.TeamChanged(first, team) })
    }

    @Test
    fun `cancellable lifecycle events can reject an operation`() {
        val game = game(minPlayers = 1, maxPlayers = 2, autoStart = false)
        game.listen { event ->
            if (event is GameEvent.PlayerJoining || event is GameEvent.MatchStarting) {
                event.cancelled = true
            }
        }

        assertFalse(game.join(GamePlayerId("blocked")))
        assertTrue(game.players.isEmpty())
        game.close()
    }

    @Test
    fun `disconnect preserves membership and balanced teams respect locks`() {
        val game = game(minPlayers = 3, maxPlayers = 3, autoStart = false)
        val first = GamePlayerId("first")
        val second = GamePlayerId("second")
        val third = GamePlayerId("third")
        val red = TeamId("red")
        val blue = TeamId("blue")
        game.addTeam(GameTeam(red, "Red", 2))
        game.addTeam(GameTeam(blue, "Blue", 2))
        listOf(first, second, third).forEach { assertTrue(game.join(it)) }
        assertEquals(blue, game.assignTeamBalanced(first))
        game.setTeamLocked(blue, true)
        assertEquals(red, game.assignTeamBalanced(second))
        assertTrue(game.disconnect(first))
        assertTrue(game.reconnect(first))
        assertEquals(setOf(first, second, third), game.players)
    }

    @Test
    fun `optional progression provider receives completed results and statistics requests`() {
        val game = game(minPlayers = 1, maxPlayers = 1, autoStart = false)
        val player = GamePlayerId("player")
        val result = GameResult(GameId("test"), winners = setOf(player))
        var rewardedResult: GameResult? = null
        val provider = object : GameProgressionProvider {
            override fun statistics(player: GamePlayerId): CompletableFuture<GameStatistics> =
                CompletableFuture.completedFuture(GameStatistics(mapOf("wins" to 4L)))

            override fun reward(resultId: String, result: GameResult): CompletableFuture<Unit> {
                assertEquals("result-test", resultId)
                rewardedResult = result
                return CompletableFuture.completedFuture(Unit)
            }
        }
        val progression = GameProgression(provider) { "result-${it.gameId.value}" }
        var rewardFuture: CompletableFuture<Unit>? = null
        progression.attach(game) { rewardFuture = it }

        assertEquals(4L, progression.statistics(player).join().values.getValue("wins"))
        assertTrue(game.join(player))
        assertTrue(game.start())
        assertTrue(game.begin())
        assertTrue(game.end())
        assertTrue(game.finish(result))
        assertEquals(result, rewardedResult)
        assertTrue(rewardFuture?.isDone == true)
    }

    @Test
    fun `map votes can change and ties resolve consistently`() {
        fun map(id: String) = GameMap(
            id,
            id.uppercase(),
            de.quadrixyt.qavlen.game.model.ArenaDefinition(
                id,
                id,
                de.quadrixyt.qavlen.game.model.GameLocation(id, 0.0, 64.0, 0.0),
                listOf(de.quadrixyt.qavlen.game.model.GameLocation(id, 1.0, 64.0, 0.0)),
            ),
        )
        val voting = GameMapVoting(listOf(map("alpha"), map("beta")))
        val first = GamePlayerId("first")
        val second = GamePlayerId("second")

        assertTrue(voting.vote(first, "beta"))
        assertTrue(voting.vote(second, "beta"))
        assertEquals("beta", voting.select().id)
        assertTrue(voting.vote(first, "alpha"))
        assertTrue(voting.removeVote(second))
        assertEquals("alpha", voting.select().id)
        assertFalse(voting.vote(first, "missing"))
    }

    @Test
    fun `registry creates parallel matches and closes resources on removal`() {
        val definition = GameDefinition(GameId("registered"), 1, 4)
        val registry = GameRegistry { matchDefinition ->
            DefaultGameInstance(
                matchDefinition,
                GameCountdownScheduler { _, _, _ -> AutoCloseable {} },
                GameClockTaskScheduler { _, _ -> AutoCloseable {} },
            )
        }
        assertTrue(registry.register(definition))
        assertFalse(registry.register(definition))

        val first = registry.createMatch(definition.id)
        val second = registry.createMatch(definition.id)
        assertFalse(first.id == second.id)
        assertEquals(2, registry.activeMatches().size)
        assertFalse(registry.unregister(definition.id))
        assertTrue(registry.removeMatch(first.id))
        assertEquals(GameState.CLOSED, first.instance.state)
        assertTrue(registry.unregister(definition.id).not())
        assertTrue(registry.match(UUID.randomUUID()) == null)
        registry.close()
        assertEquals(GameState.CLOSED, second.instance.state)
    }

    private fun game(minPlayers: Int, maxPlayers: Int, autoStart: Boolean = true): DefaultGameInstance =
        DefaultGameInstance(
            GameDefinition(GameId("test"), minPlayers, maxPlayers, autoStart, countdown = Duration.ZERO),
            GameCountdownScheduler { _, _, _ -> AutoCloseable {} },
            GameClockTaskScheduler { _, _ -> AutoCloseable {} },
        )
}
