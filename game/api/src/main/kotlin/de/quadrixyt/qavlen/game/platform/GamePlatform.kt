package de.quadrixyt.qavlen.game.platform

import de.quadrixyt.qavlen.game.model.GameLocation
import de.quadrixyt.qavlen.game.model.GamePlayerId
import de.quadrixyt.qavlen.game.model.GameResourcePack
import java.time.Duration
import java.util.UUID
import java.util.concurrent.CompletableFuture

/** Common operations supplied by Paper and Minestom adapters. */
public interface GamePlatform {
    public val players: GamePlayerDirectory
    public val scheduler: GameScheduler
    public val world: GameWorldAccess
    public val presentation: GamePresentation
    public val visibility: GamePlayerVisibility
}

/** Java-friendly access to player directory methods that use Kotlin inline player identifiers. */
public object GamePlayerDirectoryJava {
    @JvmStatic public fun onlinePlayers(directory: GamePlayerDirectory): Collection<String> =
        directory.onlinePlayers().map(GamePlayerId::value)

    @JvmStatic public fun onlinePlayersAsync(directory: GamePlayerDirectory): CompletableFuture<Collection<String>> =
        directory.onlinePlayersAsync().thenApply { players -> players.map(GamePlayerId::value) }

    @JvmStatic public fun name(directory: GamePlayerDirectory, playerId: String): String? = directory.name(GamePlayerId(playerId))

    @JvmStatic public fun nameAsync(directory: GamePlayerDirectory, playerId: String): CompletableFuture<String?> =
        directory.nameAsync(GamePlayerId(playerId))

    @JvmStatic public fun sendMessage(directory: GamePlayerDirectory, playerId: String, message: String): Unit =
        directory.sendMessage(GamePlayerId(playerId), message)

    @JvmStatic public fun teleport(directory: GamePlayerDirectory, playerId: String, location: GameLocation): CompletableFuture<Boolean> =
        directory.teleport(GamePlayerId(playerId), location)

    @JvmStatic public fun setGameMode(directory: GamePlayerDirectory, playerId: String, mode: GameMode): Unit =
        directory.setGameMode(GamePlayerId(playerId), mode)

    @JvmStatic public fun setHealth(directory: GamePlayerDirectory, playerId: String, health: Double): Unit =
        directory.setHealth(GamePlayerId(playerId), health)

    @JvmStatic public fun setFood(directory: GamePlayerDirectory, playerId: String, food: Int): Unit =
        directory.setFood(GamePlayerId(playerId), food)

    @JvmStatic public fun setAllowFlight(directory: GamePlayerDirectory, playerId: String, allow: Boolean): Unit =
        directory.setAllowFlight(GamePlayerId(playerId), allow)

    @JvmStatic public fun setFlying(directory: GamePlayerDirectory, playerId: String, flying: Boolean): Unit =
        directory.setFlying(GamePlayerId(playerId), flying)

    @JvmStatic public fun clearInventory(directory: GamePlayerDirectory, playerId: String): Unit =
        directory.clearInventory(GamePlayerId(playerId))

    @JvmStatic public fun setInventoryItem(directory: GamePlayerDirectory, playerId: String, slot: Int, item: GameItem): Unit =
        directory.setInventoryItem(GamePlayerId(playerId), slot, item)

    @JvmStatic public fun giveItem(directory: GamePlayerDirectory, playerId: String, item: GameItem): CompletableFuture<Boolean> =
        directory.giveItem(GamePlayerId(playerId), item)

    @JvmStatic public fun setExperience(directory: GamePlayerDirectory, playerId: String, level: Int, progress: Float): Unit =
        directory.setExperience(GamePlayerId(playerId), level, progress)

    @JvmStatic public fun setFireTicks(directory: GamePlayerDirectory, playerId: String, ticks: Int): Unit =
        directory.setFireTicks(GamePlayerId(playerId), ticks)

    @JvmStatic public fun setInvulnerable(directory: GamePlayerDirectory, playerId: String, value: Boolean): Unit =
        directory.setInvulnerable(GamePlayerId(playerId), value)

    @JvmStatic public fun setGlowing(directory: GamePlayerDirectory, playerId: String, value: Boolean): Unit =
        directory.setGlowing(GamePlayerId(playerId), value)

    @JvmStatic public fun setInvisible(directory: GamePlayerDirectory, playerId: String, value: Boolean): Unit =
        directory.setInvisible(GamePlayerId(playerId), value)

    @JvmStatic public fun offerResourcePack(
        directory: GamePlayerDirectory,
        playerId: String,
        pack: GameResourcePack,
    ): CompletableFuture<Boolean> = directory.offerResourcePack(GamePlayerId(playerId), pack)

    @JvmStatic public fun clearResourcePacks(directory: GamePlayerDirectory, playerId: String): CompletableFuture<Boolean> =
        directory.clearResourcePacks(GamePlayerId(playerId))

    @JvmStatic public fun listenResourcePackStatus(
        directory: GamePlayerDirectory,
        listener: java.util.function.Consumer<GameResourcePackStatusUpdate>,
    ): AutoCloseable = directory.listenResourcePackStatus(listener::accept)
}

/** Java-friendly access to IDs included in player resource-pack reports. */
public object GameResourcePackStatusJava {
    @JvmStatic public fun playerId(update: GameResourcePackStatusUpdate): String = update.player.value
}

/** Java-friendly wrappers around player visibility operations. */
public object GamePlayerVisibilityJava {
    @JvmStatic public fun hide(visibility: GamePlayerVisibility, viewerId: String, targetId: String): Unit =
        visibility.hide(GamePlayerId(viewerId), GamePlayerId(targetId))

    @JvmStatic public fun show(visibility: GamePlayerVisibility, viewerId: String, targetId: String): Unit =
        visibility.show(GamePlayerId(viewerId), GamePlayerId(targetId))

    @JvmStatic public fun spectate(visibility: GamePlayerVisibility, playerId: String, targetId: String): CompletableFuture<Boolean> =
        visibility.spectate(GamePlayerId(playerId), GamePlayerId(targetId))

    @JvmStatic public fun stopSpectating(visibility: GamePlayerVisibility, playerId: String): Unit =
        visibility.stopSpectating(GamePlayerId(playerId))

    @JvmStatic public fun showTabListEntry(
        visibility: GamePlayerVisibility,
        viewerId: String,
        targetId: String,
        visible: Boolean,
    ): Unit = visibility.showTabListEntry(GamePlayerId(viewerId), GamePlayerId(targetId), visible)
}

/** Java-friendly access to presentation methods that use Kotlin inline player identifiers. */
public object GamePresentationJava {
    @JvmStatic @JvmOverloads
    public fun title(
        presentation: GamePresentation,
        playerId: String,
        title: String,
        subtitle: String = "",
        fadeIn: Duration = Duration.ofMillis(250),
        stay: Duration = Duration.ofSeconds(2),
        fadeOut: Duration = Duration.ofMillis(500),
    ): Unit = presentation.title(GamePlayerId(playerId), title, subtitle, fadeIn, stay, fadeOut)

    @JvmStatic public fun actionBar(presentation: GamePresentation, playerId: String, message: String): Unit =
        presentation.actionBar(GamePlayerId(playerId), message)

    @JvmStatic @JvmOverloads
    public fun sound(
        presentation: GamePresentation,
        playerId: String,
        key: String,
        volume: Float = 1f,
        pitch: Float = 1f,
    ): Unit = presentation.sound(GamePlayerId(playerId), key, volume, pitch)

    @JvmStatic @JvmOverloads
    public fun bossBar(
        presentation: GamePresentation,
        playerId: String,
        id: UUID,
        title: String,
        progress: Float,
        color: String = "WHITE",
    ): Unit = presentation.bossBar(GamePlayerId(playerId), id, title, progress, color)

    @JvmStatic public fun removeBossBar(presentation: GamePresentation, playerId: String, id: UUID): Unit =
        presentation.removeBossBar(GamePlayerId(playerId), id)

    @JvmStatic public fun scoreboard(
        presentation: GamePresentation,
        playerId: String,
        title: String,
        lines: List<GameScoreboardLine>,
    ): Unit = presentation.scoreboard(GamePlayerId(playerId), title, lines)

    @JvmStatic public fun updateScoreboardLine(
        presentation: GamePresentation,
        playerId: String,
        line: GameScoreboardLine,
    ): Unit = presentation.updateScoreboardLine(GamePlayerId(playerId), line)

    @JvmStatic public fun clearScoreboard(presentation: GamePresentation, playerId: String): Unit =
        presentation.clearScoreboard(GamePlayerId(playerId))

    @JvmStatic public fun headerFooter(presentation: GamePresentation, playerId: String, header: String, footer: String): Unit =
        presentation.headerFooter(GamePlayerId(playerId), header, footer)

    @JvmStatic public fun tabListName(presentation: GamePresentation, playerId: String, name: String?): Unit =
        presentation.tabListName(GamePlayerId(playerId), name)

    @JvmStatic public fun teamNameTag(presentation: GamePresentation, playerId: String, prefix: String, suffix: String): Unit =
        presentation.teamNameTag(GamePlayerId(playerId), prefix, suffix)

    @JvmStatic public fun resetTeamNameTag(presentation: GamePresentation, playerId: String): Unit =
        presentation.resetTeamNameTag(GamePlayerId(playerId))
}

/** Resolves online players and offers player-scoped operations. */
public interface GamePlayerDirectory {
    public fun onlinePlayers(): Collection<GamePlayerId>

    /** Returns the platform's online-player snapshot asynchronously when thread ownership requires it. */
    public fun onlinePlayersAsync(): CompletableFuture<Collection<GamePlayerId>> =
        CompletableFuture.completedFuture(onlinePlayers())
    public fun name(player: GamePlayerId): String?

    /** Resolves a player name asynchronously when thread ownership requires it. */
    public fun nameAsync(player: GamePlayerId): CompletableFuture<String?> = CompletableFuture.completedFuture(name(player))
    public fun sendMessage(player: GamePlayerId, message: String)
    public fun teleport(player: GamePlayerId, location: GameLocation): CompletableFuture<Boolean>
    public fun setGameMode(player: GamePlayerId, mode: GameMode)
    public fun setHealth(player: GamePlayerId, health: Double)
    public fun setFood(player: GamePlayerId, food: Int)
    public fun setAllowFlight(player: GamePlayerId, allow: Boolean)
    public fun setFlying(player: GamePlayerId, flying: Boolean)
    public fun clearInventory(player: GamePlayerId)
    public fun setInventoryItem(player: GamePlayerId, slot: Int, item: GameItem)
    public fun giveItem(player: GamePlayerId, item: GameItem): CompletableFuture<Boolean>
    public fun setExperience(player: GamePlayerId, level: Int, progress: Float)
    public fun setFireTicks(player: GamePlayerId, ticks: Int)
    public fun setInvulnerable(player: GamePlayerId, invulnerable: Boolean)
    public fun setGlowing(player: GamePlayerId, glowing: Boolean)
    public fun setInvisible(player: GamePlayerId, invisible: Boolean)
    public fun offerResourcePack(player: GamePlayerId, pack: GameResourcePack): CompletableFuture<Boolean>
    public fun clearResourcePacks(player: GamePlayerId): CompletableFuture<Boolean>

    /** Subscribes to server-reported resource-pack delivery status when the adapter supports events. */
    public fun listenResourcePackStatus(listener: (GameResourcePackStatusUpdate) -> Unit): AutoCloseable = AutoCloseable {}
}

/** Platform-neutral delivery states reported by a Minecraft client. */
public enum class GameResourcePackStatus {
    ACCEPTED,
    DECLINED,
    DOWNLOADED,
    FAILED,
    DISCARDED,
    UNKNOWN,
}

/** A resource-pack status event associated with a player and pack UUID. */
public data class GameResourcePackStatusUpdate(
    public val player: GamePlayerId,
    public val packId: UUID,
    public val status: GameResourcePackStatus,
)

/** Game modes with matching Paper and Minestom representations. */
public enum class GameMode {
    SURVIVAL,
    CREATIVE,
    ADVENTURE,
    SPECTATOR,
}

/** Schedules callbacks on the platform's game thread. */
public interface GameScheduler {
    public fun execute(task: () -> Unit): AutoCloseable
    public fun later(delay: Duration, task: () -> Unit): AutoCloseable
    public fun repeating(initialDelay: Duration, period: Duration, task: () -> Unit): AutoCloseable

    /** Runs a callback on the region that owns [location]. */
    public fun executeAt(location: GameLocation, task: () -> Unit): AutoCloseable

    /** Runs a callback on the region that owns [location] after [delay]. */
    public fun laterAt(location: GameLocation, delay: Duration, task: () -> Unit): AutoCloseable

    /** Runs a callback on the entity scheduler for [player], following the player between regions. */
    public fun executeForPlayer(player: GamePlayerId, task: () -> Unit): AutoCloseable

    /** Runs a callback on the entity scheduler for [player] after [delay]. */
    public fun laterForPlayer(player: GamePlayerId, delay: Duration, task: () -> Unit): AutoCloseable
}

/** Java-friendly access to scheduler operations whose Kotlin API uses a value-class player id. */
public object GameSchedulerJava {
    /** Schedules [task] on the platform's global game scheduler. */
    @JvmStatic public fun execute(scheduler: GameScheduler, task: Runnable): AutoCloseable = scheduler.execute(task::run)

    /** Schedules [task] after the supplied duration. */
    @JvmStatic public fun later(scheduler: GameScheduler, delay: Duration, task: Runnable): AutoCloseable =
        scheduler.later(delay, task::run)

    /** Repeats [task] using platform duration semantics. */
    @JvmStatic public fun repeating(
        scheduler: GameScheduler,
        initialDelay: Duration,
        period: Duration,
        task: Runnable,
    ): AutoCloseable = scheduler.repeating(initialDelay, period, task::run)

    /** Schedules [task] on the region that owns [location]. */
    @JvmStatic
    public fun executeAt(scheduler: GameScheduler, location: GameLocation, task: Runnable): AutoCloseable =
        scheduler.executeAt(location, task::run)

    /** Schedules [task] on the region that owns [location] after [delay]. */
    @JvmStatic
    public fun laterAt(scheduler: GameScheduler, location: GameLocation, delay: Duration, task: Runnable): AutoCloseable =
        scheduler.laterAt(location, delay, task::run)

    /** Schedules [task] on the entity scheduler for the supplied player UUID. */
    @JvmStatic
    public fun executeForPlayer(scheduler: GameScheduler, playerId: String, task: Runnable): AutoCloseable =
        scheduler.executeForPlayer(GamePlayerId(playerId), task::run)

    /** Schedules [task] on the entity scheduler after [delay]. */
    @JvmStatic
    public fun laterForPlayer(scheduler: GameScheduler, playerId: String, delay: Duration, task: Runnable): AutoCloseable =
        scheduler.laterForPlayer(GamePlayerId(playerId), delay, task::run)
}

/** Creates and manages platform-specific game worlds or instances. */
public interface GameWorldAccess {
    public fun createWorld(name: String): CompletableFuture<GameWorld>
    public fun world(name: String): GameWorld?

    /** Resolves a world on the platform's required thread when necessary. */
    public fun worldAsync(name: String): CompletableFuture<GameWorld?> = CompletableFuture.completedFuture(world(name))
    public fun removeWorld(name: String): CompletableFuture<Boolean>

    /** Copies a platform-specific map template into a newly named world or instance. */
    public fun cloneWorld(template: String, name: String): CompletableFuture<GameWorld> =
        CompletableFuture.failedFuture(UnsupportedOperationException("World templates are not supported by this adapter"))

    /** Replaces an existing arena world with a fresh copy of its template. */
    public fun resetWorld(name: String, template: String): CompletableFuture<GameWorld> =
        removeWorld(name).thenCompose { removed ->
            if (removed) {
                cloneWorld(template, name)
            } else {
                CompletableFuture.failedFuture(IllegalStateException("World $name could not be removed for reset"))
            }
        }
    public fun location(world: String, x: Double, y: Double, z: Double, yaw: Float = 0f, pitch: Float = 0f): GameLocation =
        GameLocation(world, x, y, z, yaw, pitch)
}

/** Platform-neutral player visibility and spectator controls. */
public interface GamePlayerVisibility {
    public fun hide(viewer: GamePlayerId, target: GamePlayerId)
    public fun show(viewer: GamePlayerId, target: GamePlayerId)
    public fun spectate(player: GamePlayerId, target: GamePlayerId): CompletableFuture<Boolean>
    public fun stopSpectating(player: GamePlayerId)
    public fun showTabListEntry(viewer: GamePlayerId, target: GamePlayerId, visible: Boolean)
}

/** Platform-neutral scoreboard line with an optional stable id for efficient updates. */
public data class GameScoreboardLine(public val id: String, public val text: String, public val score: Int) {
    init {
        require(id.isNotBlank()) { "Scoreboard line id must not be blank" }
    }
}

/**
 * A platform world wrapper; implementations keep the native world out of game-api.
 * Synchronous block and entity methods that touch world state require the owning region thread.
 * Prefer their asynchronous counterparts when the caller's ownership context is unknown.
 */
public interface GameWorld {
    public val name: String
    public fun spawnLocation(): GameLocation
    public fun setSpawnLocation(location: GameLocation)
    public fun spawnLocationAsync(): CompletableFuture<GameLocation> = CompletableFuture.completedFuture(spawnLocation())
    public fun setSpawnLocationAsync(location: GameLocation): CompletableFuture<Unit> =
        CompletableFuture.completedFuture(setSpawnLocation(location))
    public fun setTime(time: Long)
    public fun setStorming(storming: Boolean)

    /** Runs a world-wide time change on the platform's global scheduler when required. */
    public fun setTimeAsync(time: Long): CompletableFuture<Unit> = CompletableFuture.completedFuture(setTime(time))

    /** Runs a world-wide weather change on the platform's global scheduler when required. */
    public fun setStormingAsync(storming: Boolean): CompletableFuture<Unit> = CompletableFuture.completedFuture(setStorming(storming))

    /** Returns false when the platform does not support the named rule or rejects its value. */
    public fun setGameRule(rule: String, value: String): Boolean
    public fun setGameRuleAsync(rule: String, value: String): CompletableFuture<Boolean> =
        CompletableFuture.completedFuture(setGameRule(rule, value))
    public fun setBlock(x: Int, y: Int, z: Int, block: String): Boolean
    public fun block(x: Int, y: Int, z: Int): String?
    public fun entities(): Collection<GameEntity>
    public fun entitiesAsync(): CompletableFuture<Collection<GameEntity>> = CompletableFuture.completedFuture(entities())
    public fun spawnEntity(type: String, location: GameLocation): GameEntity?

    /** Restores this world or instance to its adapter-defined clean state. */
    public fun reset(): CompletableFuture<Unit> =
        CompletableFuture.failedFuture(UnsupportedOperationException("World reset is not supported by this adapter"))

    /** Sets a block on the region that owns the block position. */
    public fun setBlockAsync(x: Int, y: Int, z: Int, block: String): CompletableFuture<Boolean> =
        CompletableFuture.completedFuture(setBlock(x, y, z, block))

    /** Reads a block on the region that owns the block position. */
    public fun blockAsync(x: Int, y: Int, z: Int): CompletableFuture<String?> =
        CompletableFuture.completedFuture(block(x, y, z))

    /** Spawns an entity on the region that owns [location]. */
    public fun spawnEntityAsync(type: String, location: GameLocation): CompletableFuture<GameEntity?> =
        CompletableFuture.completedFuture(spawnEntity(type, location))
}

/**
 * Platform-neutral entity handle. Synchronous property access and mutation requires the entity's
 * owning thread; use the asynchronous accessors when that thread is unknown.
 */
public interface GameEntity {
    public val id: UUID
    public val type: String
    public var location: GameLocation
    public var name: String?
    public fun locationAsync(): CompletableFuture<GameLocation> = CompletableFuture.completedFuture(location)
    public fun setLocationAsync(location: GameLocation): CompletableFuture<Boolean> =
        CompletableFuture.completedFuture(runCatching { this.location = location }.isSuccess)
    public fun nameAsync(): CompletableFuture<String?> = CompletableFuture.completedFuture(name)
    public fun setNameAsync(name: String?): CompletableFuture<Unit> = CompletableFuture.completedFuture(run { this.name = name })
    public fun remove()
    public fun removeAsync(): CompletableFuture<Unit> = CompletableFuture.completedFuture(remove())
}

/** A platform-neutral item description. */
public data class GameItem(
    public val material: String,
    public val amount: Int = 1,
    public val displayName: String? = null,
    public val lore: List<String> = emptyList(),
    public val data: Map<String, String> = emptyMap(),
) {
    init {
        require(material.isNotBlank()) { "Material must not be blank" }
        require(amount > 0) { "Amount must be positive" }
        require(data.keys.all { it.matches(Regex("[a-z0-9._-]+")) }) {
            "Item data keys must use lowercase namespaced-key characters"
        }
    }
}

/** Shared title and sound presentation. */
public interface GamePresentation {
    public fun title(
        player: GamePlayerId,
        title: String,
        subtitle: String = "",
        fadeIn: Duration = Duration.ofMillis(250),
        stay: Duration = Duration.ofSeconds(2),
        fadeOut: Duration = Duration.ofMillis(500),
    )
    public fun actionBar(player: GamePlayerId, message: String)
    public fun sound(player: GamePlayerId, key: String, volume: Float = 1f, pitch: Float = 1f)
    public fun bossBar(player: GamePlayerId, id: UUID, title: String, progress: Float, color: String = "WHITE")
    public fun removeBossBar(player: GamePlayerId, id: UUID)
    public fun scoreboard(player: GamePlayerId, title: String, lines: List<GameScoreboardLine>)
    public fun updateScoreboardLine(player: GamePlayerId, line: GameScoreboardLine)
    public fun clearScoreboard(player: GamePlayerId)
    public fun headerFooter(player: GamePlayerId, header: String, footer: String)
    public fun tabListName(player: GamePlayerId, name: String?)
    public fun teamNameTag(player: GamePlayerId, prefix: String, suffix: String)
    public fun resetTeamNameTag(player: GamePlayerId)
}
