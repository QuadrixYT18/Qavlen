package de.quadrixyt.qavlen.game.runtime

import de.quadrixyt.qavlen.game.model.GameDefinition
import de.quadrixyt.qavlen.game.model.GamePlayerId
import de.quadrixyt.qavlen.game.model.GameResult
import de.quadrixyt.qavlen.game.model.GameState
import de.quadrixyt.qavlen.game.model.TeamId
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/** Platform-independent game instance implementation. Platform modules provide the scheduler. */
public class DefaultGameInstance(
    override val definition: GameDefinition,
    private val scheduler: GameCountdownScheduler,
    private val clockScheduler: GameClockTaskScheduler,
) : GameInstance {
    private val lock = Any()
    private val listeners = CopyOnWriteArrayList<GameEventListener>()
    private val mutablePlayers = linkedSetOf<GamePlayerId>()
    private val mutableTeams = linkedMapOf<TeamId, GameTeam>()
    private val assignments = mutableMapOf<GamePlayerId, TeamId>()
    private val teamSizes = mutableMapOf<TeamId, Int>()
    private val eliminated = mutableSetOf<GamePlayerId>()
    private val disconnected = mutableSetOf<GamePlayerId>()
    private val lockedTeams = mutableSetOf<TeamId>()
    private val scores = mutableMapOf<GamePlayerId, Long>()
    private val activeCountdowns = CopyOnWriteArrayList<AutoCloseable>()
    private var currentState = GameState.WAITING
    private var currentResult: GameResult? = null
    private val startCountdown = AtomicReference<AutoCloseable?>()
    private val startCountdownGeneration = AtomicLong()

    override val state: GameState get() = synchronized(lock) { currentState }
    override val players: Set<GamePlayerId> get() = synchronized(lock) { mutablePlayers.toSet() }
    override val teams: Map<TeamId, GameTeam> get() = synchronized(lock) { mutableTeams.toMap() }
    override val result: GameResult? get() = synchronized(lock) { currentResult }

    override fun listen(listener: GameEventListener): AutoCloseable {
        listeners += listener
        return AutoCloseable { listeners -= listener }
    }

    override fun join(player: GamePlayerId): Boolean {
        if (state != GameState.WAITING || player in players) return false
        val request = GameEvent.PlayerJoining(player)
        emit(request)
        if (request.cancelled) return false
        val joined = synchronized(lock) {
            if (currentState != GameState.WAITING || mutablePlayers.size >= definition.maxPlayers) return false
            if (player in mutablePlayers) return false
            mutablePlayers.add(player)
        }
        if (joined) {
            emit(GameEvent.PlayerJoined(player))
            if (definition.autoStart && players.size >= definition.minPlayers) {
                if (definition.countdown.isZero) start() else startCountdown()
            }
        }
        return joined
    }

    override fun leave(player: GamePlayerId): Boolean {
        val left = synchronized(lock) {
            if (currentState == GameState.ENDING || currentState == GameState.CLOSED) return false
            if (!mutablePlayers.remove(player)) return false
            assignments[player]?.let { teamSizes.computeIfPresent(it) { _, size -> size - 1 } }
            assignments.remove(player)
            eliminated.remove(player)
            disconnected.remove(player)
            scores.remove(player)
            true
        }
        if (left) emit(GameEvent.PlayerLeft(player))
        if (left && players.size < definition.minPlayers) {
            startCountdown.getAndSet(null)?.let { countdown ->
                startCountdownGeneration.incrementAndGet()
                countdown.close()
            }
        }
        return left
    }

    override fun disconnect(player: GamePlayerId): Boolean {
        val changed = synchronized(lock) {
            if (currentState == GameState.CLOSED || currentState == GameState.ENDING) return false
            if (player !in mutablePlayers || player in disconnected) return false
            disconnected.add(player)
        }
        if (changed) emit(GameEvent.PlayerDisconnected(player))
        return changed
    }

    override fun reconnect(player: GamePlayerId): Boolean {
        val changed = synchronized(lock) {
            if (currentState == GameState.CLOSED || currentState == GameState.ENDING) return false
            if (player !in mutablePlayers || !disconnected.remove(player)) return false
            true
        }
        if (changed) emit(GameEvent.PlayerReconnected(player))
        return changed
    }

    override fun eliminate(player: GamePlayerId, cause: String?): Boolean {
        val changed = synchronized(lock) {
            if (currentState != GameState.RUNNING || player !in mutablePlayers) return false
            eliminated.add(player)
        }
        if (changed) emit(GameEvent.PlayerEliminated(player, cause))
        return changed
    }

    override fun isEliminated(player: GamePlayerId): Boolean = synchronized(lock) { player in eliminated }

    override fun respawn(player: GamePlayerId): Boolean {
        val respawned = synchronized(lock) {
            if (currentState != GameState.RUNNING || player !in mutablePlayers || !eliminated.remove(player)) return false
            true
        }
        if (respawned) emit(GameEvent.PlayerRespawned(player))
        return respawned
    }

    override fun teamOf(player: GamePlayerId): TeamId? = synchronized(lock) { assignments[player] }

    override fun score(player: GamePlayerId): Long = synchronized(lock) { scores[player] ?: 0L }

    override fun addScore(player: GamePlayerId, delta: Long): Long {
        val next = synchronized(lock) {
            require(player in mutablePlayers) { "Player is not part of this game" }
            Math.addExact(scores[player] ?: 0L, delta).also { scores[player] = it }
        }
        emit(GameEvent.ScoreChanged(player, next))
        return next
    }

    override fun setScore(player: GamePlayerId, score: Long) {
        synchronized(lock) {
            require(player in mutablePlayers) { "Player is not part of this game" }
            scores[player] = score
        }
        emit(GameEvent.ScoreChanged(player, score))
    }

    override fun addTeam(team: GameTeam) {
        synchronized(lock) {
            check(currentState == GameState.WAITING) { "Teams can only be added while waiting" }
            require(team.id !in mutableTeams) { "Team ${team.id.value} already exists" }
            require(team.color == null || team.color.matches(Regex("#[0-9a-fA-F]{6}"))) { "Team color must be a six-digit hex color" }
            mutableTeams[team.id] = team
        }
    }

    override fun assignTeam(player: GamePlayerId, team: TeamId): Boolean {
        var previous: TeamId? = null
        val assigned = synchronized(lock) {
            if (currentState != GameState.WAITING || player !in mutablePlayers) return false
            val target = mutableTeams[team] ?: return false
            if (team in lockedTeams) return false
            previous = assignments[player]
            if (previous != team && (teamSizes[team] ?: 0) >= target.maxPlayers) return false
            previous?.let { teamSizes.computeIfPresent(it) { _, size -> size - 1 } }
            assignments[player] = team
            teamSizes[team] = (teamSizes[team] ?: 0) + 1
            true
        }
        if (assigned && previous != team) emit(GameEvent.TeamChanged(player, team))
        return assigned
    }

    override fun assignTeamBalanced(player: GamePlayerId): TeamId? {
        val target = synchronized(lock) {
            if (currentState != GameState.WAITING || player !in mutablePlayers) return null
            mutableTeams.values
                .asSequence()
                .filterNot { it.id in lockedTeams }
                .filter { (teamSizes[it.id] ?: 0) < it.maxPlayers }
                .minWithOrNull(compareBy<GameTeam> { teamSizes[it.id] ?: 0 }.thenBy { it.id.value })
                ?.id
        } ?: return null
        return target.takeIf { assignTeam(player, it) }
    }

    override fun setTeamLocked(team: TeamId, locked: Boolean) {
        synchronized(lock) {
            require(team in mutableTeams) { "Unknown team ${team.value}" }
            if (locked) lockedTeams.add(team) else lockedTeams.remove(team)
        }
    }

    override fun isTeamLocked(team: TeamId): Boolean = synchronized(lock) { team in lockedTeams }

    override fun start(): Boolean = start(null)

    private fun start(expectedCountdownGeneration: Long?): Boolean {
        if (state != GameState.WAITING || players.size < definition.minPlayers) return false
        val request = GameEvent.MatchStarting()
        emit(request)
        if (request.cancelled) return false
        val changed = synchronized(lock) {
            if (expectedCountdownGeneration != null && startCountdownGeneration.get() != expectedCountdownGeneration) return false
            if (currentState != GameState.WAITING || mutablePlayers.size < definition.minPlayers) return false
            transitionLocked(GameState.STARTING)
        }
        if (changed) emit(GameEvent.StateChanged(GameState.WAITING, GameState.STARTING))
        if (changed) startCountdown.getAndSet(null)?.close()
        return changed
    }

    override fun startCountdown(onTick: (Duration) -> Unit): AutoCloseable {
        require(!definition.countdown.isNegative) { "Configured countdown must not be negative" }
        require(state == GameState.WAITING) { "A start countdown can only run while waiting" }
        require(players.size >= definition.minPlayers) { "Not enough players to start the game" }
        if (definition.countdown.isZero) {
            start()
            return AutoCloseable {}
        }
        val current = startCountdown.get()
        if (current != null) return current
        val generation = startCountdownGeneration.incrementAndGet()
        val handleReference = AtomicReference<AutoCloseable?>()
        val task = countdown(definition.countdown, onTick) {
            if (startCountdownGeneration.get() == generation && state == GameState.WAITING && players.size >= definition.minPlayers) {
                handleReference.get()?.let { startCountdown.compareAndSet(it, null) }
                start(generation)
            }
        }
        lateinit var subscription: AutoCloseable
        subscription = AutoCloseable {
            startCountdown.compareAndSet(subscription, null)
            startCountdownGeneration.compareAndSet(generation, generation + 1)
            task.close()
        }
        handleReference.set(subscription)
        if (!startCountdown.compareAndSet(null, subscription)) {
            task.close()
            return startCountdown.get() ?: AutoCloseable {}
        }
        if (state != GameState.WAITING || players.size < definition.minPlayers) {
            if (startCountdown.compareAndSet(subscription, null)) subscription.close()
        }
        return subscription
    }

    override fun begin(): Boolean {
        val changed = transition(GameState.STARTING, GameState.RUNNING)
        if (changed) emit(GameEvent.MatchStarted(definition.id.value))
        return changed
    }

    override fun end(): Boolean {
        if (state != GameState.RUNNING) return false
        val request = GameEvent.MatchEnding()
        emit(request)
        if (request.cancelled) return false
        return transition(GameState.RUNNING, GameState.ENDING)
    }

    override fun finish(result: GameResult): Boolean {
        if (result.gameId != definition.id) return false
        val completed = synchronized(lock) {
            if (currentState != GameState.ENDING) return false
            if (!mutablePlayers.containsAll(result.winners)) return false
            result.winningTeam?.let { team ->
                if (team !in mutableTeams || result.winners.isEmpty() || result.winners.any { assignments[it] != team }) {
                    return false
                }
            }
            if (!transitionLocked(GameState.CLOSED)) return false
            currentResult = result
            true
        }
        if (completed) {
            cancelScheduledTasks()
            if (result.draw) emit(GameEvent.MatchDrawn(result))
            emit(GameEvent.MatchEnded(result))
            emit(GameEvent.Completed(result))
            emit(GameEvent.StateChanged(GameState.ENDING, GameState.CLOSED))
        }
        return completed
    }

    override fun finishForTeam(team: TeamId, reason: String?): Boolean {
        val winners = synchronized(lock) {
            if (team !in mutableTeams) return false
            assignments.filterValues { it == team }.keys.toSet()
        }
        if (winners.isEmpty()) return false
        return end() && finish(GameResult(definition.id, winners, winningTeam = team, reason = reason))
    }

    override fun finishForPlayer(player: GamePlayerId, reason: String?): Boolean {
        if (player !in players) return false
        return end() && finish(GameResult(definition.id, setOf(player), reason = reason))
    }

    override fun draw(reason: String?): Boolean {
        if (!end()) return false
        return finish(GameResult(definition.id, emptySet(), reason = reason, draw = true))
    }

    override fun reset(): Boolean {
        synchronized(lock) {
            if (currentState != GameState.CLOSED) return false
            currentResult = null
            mutablePlayers.clear()
            eliminated.clear()
            disconnected.clear()
            scores.clear()
            assignments.clear()
            teamSizes.clear()
            lockedTeams.clear()
            currentState = GameState.WAITING
        }
        emit(GameEvent.StateChanged(GameState.CLOSED, GameState.WAITING))
        emit(GameEvent.MatchReset(definition.id.value))
        return true
    }

    override fun countdown(duration: Duration, onTick: (Duration) -> Unit, onComplete: () -> Unit): AutoCloseable {
        require(!duration.isNegative && !duration.isZero) { "Countdown duration must be positive" }
        val cancelled = java.util.concurrent.atomic.AtomicBoolean()
        val holder = AtomicReference<AutoCloseable?>()
        val delegate = scheduler.countdown(duration, { remaining -> if (!cancelled.get()) onTick(remaining) }) {
            if (!cancelled.get()) {
                onComplete()
                holder.get()?.let(activeCountdowns::remove)
            }
        }
        val subscription = AutoCloseable {
            if (cancelled.compareAndSet(false, true)) delegate.close()
        }
        holder.set(subscription)
        activeCountdowns += subscription
        return AutoCloseable {
            activeCountdowns.remove(subscription)
            subscription.close()
        }
    }

    override fun clock(period: Duration, onTick: (Long) -> Unit): AutoCloseable {
        require(!period.isNegative && !period.isZero) { "Clock period must be positive" }
        val counter = AtomicLong()
        val task = clockScheduler.schedule(period) { onTick(counter.incrementAndGet()) }
        activeCountdowns += task
        return AutoCloseable {
            activeCountdowns.remove(task)
            task.close()
        }
    }

    override fun close() {
        val previous = synchronized(lock) {
            currentState.also { currentState = GameState.CLOSED }
        }
        cancelScheduledTasks()
        startCountdown.set(null)
        if (previous != GameState.CLOSED) emit(GameEvent.StateChanged(previous, GameState.CLOSED))
        listeners.clear()
    }

    private fun cancelScheduledTasks() {
        startCountdown.getAndSet(null)?.close()
        startCountdownGeneration.incrementAndGet()
        activeCountdowns.forEach(AutoCloseable::close)
        activeCountdowns.clear()
    }

    private fun transition(expected: GameState, next: GameState): Boolean {
        val changed = synchronized(lock) { currentState == expected && transitionLocked(next) }
        if (changed) emit(GameEvent.StateChanged(expected, next))
        return changed
    }

    private fun transitionLocked(next: GameState): Boolean {
        if (next !in allowedTransitions[currentState].orEmpty()) return false
        currentState = next
        return true
    }

    private fun emit(event: GameEvent) {
        listeners.forEach { listener -> listener.onEvent(event) }
    }

    private companion object {
        val allowedTransitions = mapOf(
            GameState.WAITING to setOf(GameState.STARTING, GameState.CLOSED),
            GameState.STARTING to setOf(GameState.RUNNING, GameState.CLOSED),
            GameState.RUNNING to setOf(GameState.ENDING, GameState.CLOSED),
            GameState.ENDING to setOf(GameState.CLOSED),
            GameState.CLOSED to setOf(GameState.WAITING),
        )
    }
}

/** Platform scheduler extension for repeated game-clock ticks. */
public fun interface GameClockTaskScheduler {
    public fun schedule(period: Duration, task: () -> Unit): AutoCloseable
}

/** A scheduler abstraction used by the shared countdown implementation. */
public fun interface GameCountdownScheduler {
    public fun countdown(duration: Duration, onTick: (Duration) -> Unit, onComplete: () -> Unit): AutoCloseable
}
