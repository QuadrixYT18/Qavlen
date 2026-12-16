package de.quadrixyt.qavlen.game.paper

import de.quadrixyt.qavlen.game.model.ArenaDefinition
import de.quadrixyt.qavlen.game.model.GameDefinition
import de.quadrixyt.qavlen.game.model.GameLocation
import de.quadrixyt.qavlen.game.model.GamePlayerId
import de.quadrixyt.qavlen.game.model.GameResourcePack
import de.quadrixyt.qavlen.game.platform.GameEntity
import de.quadrixyt.qavlen.game.platform.GameItem
import de.quadrixyt.qavlen.game.platform.GameMode
import de.quadrixyt.qavlen.game.platform.GamePlatform
import de.quadrixyt.qavlen.game.platform.GamePlayerDirectory
import de.quadrixyt.qavlen.game.platform.GamePlayerVisibility
import de.quadrixyt.qavlen.game.platform.GamePresentation
import de.quadrixyt.qavlen.game.platform.GameResourcePackStatus
import de.quadrixyt.qavlen.game.platform.GameResourcePackStatusUpdate
import de.quadrixyt.qavlen.game.platform.GameScheduler
import de.quadrixyt.qavlen.game.platform.GameScoreboardLine
import de.quadrixyt.qavlen.game.platform.GameWorld
import de.quadrixyt.qavlen.game.platform.GameWorldAccess
import de.quadrixyt.qavlen.game.runtime.DefaultGameInstance
import de.quadrixyt.qavlen.game.runtime.GameArena
import de.quadrixyt.qavlen.game.runtime.GameArenaManager
import de.quadrixyt.qavlen.game.runtime.GameClockTaskScheduler
import de.quadrixyt.qavlen.game.runtime.GameCountdownScheduler
import de.quadrixyt.qavlen.game.runtime.GameFactory
import de.quadrixyt.qavlen.paper.PaperScheduler
import io.papermc.paper.threadedregions.scheduler.ScheduledTask
import net.kyori.adventure.bossbar.BossBar
import net.kyori.adventure.resource.ResourcePackInfo
import net.kyori.adventure.resource.ResourcePackRequest
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.Bukkit
import org.bukkit.GameRule
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.World
import org.bukkit.WorldCreator
import org.bukkit.attribute.Attribute
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import org.bukkit.plugin.Plugin
import java.time.Duration
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import org.bukkit.entity.Entity as BukkitEntity

/** Complete Paper-backed game platform services. */
public class PaperGamePlatform(public val plugin: Plugin) : GamePlatform, AutoCloseable {
    override val players: GamePlayerDirectory = PaperPlayers(plugin)
    private val paperScheduler = PaperGameScheduler(plugin)
    override val scheduler: GameScheduler = paperScheduler
    override val world: GameWorldAccess = PaperWorlds(plugin)
    override val presentation: GamePresentation = PaperPresentation(plugin)
    override val visibility: GamePlayerVisibility = PaperVisibility(plugin)
    public val arenas: GameArenaManager = PaperGameArenaManager(world)
    private val instances = ConcurrentHashMap.newKeySet<DefaultGameInstance>()

    /** Creates and tracks an independent game state machine. */
    public fun createGame(definition: GameDefinition): DefaultGameInstance =
        DefaultGameInstance(
            definition,
            GameCountdownScheduler { duration, tick, complete -> paperScheduler.countdown(duration, tick, complete) },
            GameClockTaskScheduler { period, task -> paperScheduler.repeating(Duration.ZERO, period, task) },
        )
            .also(instances::add)

    override fun close() {
        closeAsync()
    }

    /** Closes tracked matches and waits for Paper world unload operations to finish. */
    public fun closeAsync(): CompletableFuture<Void> {
        instances.forEach(DefaultGameInstance::close)
        instances.clear()
        val closures = arenas.active().map { arena -> runCatching { arena.close() }.getOrElse { CompletableFuture.failedFuture(it) } }
        return CompletableFuture.allOf(*closures.toTypedArray())
    }
}

private class PaperGameArenaManager(private val worlds: GameWorldAccess) : GameArenaManager {
    private val arenas = ConcurrentHashMap<String, GameArena>()
    private val pending = ConcurrentHashMap<String, CompletableFuture<GameArena>>()
    override fun prepare(definition: ArenaDefinition): CompletableFuture<GameArena> = prepareUnique(definition)
    override fun allocate(definition: ArenaDefinition, instanceName: String): CompletableFuture<GameArena> {
        require(instanceName.isNotBlank())
        val instance = definition.copy(
            id = "${definition.id}-$instanceName",
            world = instanceName,
            waitingSpawn = definition.waitingSpawn.copy(world = instanceName),
            playerSpawns = definition.playerSpawns.map { it.copy(world = instanceName) },
            spectatorSpawn = definition.spectatorSpawn?.copy(world = instanceName),
            teamSpawns = definition.teamSpawns.mapValues { (_, spawns) -> spawns.map { it.copy(world = instanceName) } },
        )
        return prepareUnique(instance) { definition.template?.let { template -> worlds.cloneWorld(template, instanceName) } }
    }

    override fun reset(arenaId: String): CompletableFuture<Boolean> = arenas[arenaId]?.let { arena ->
        arena.reset().thenApply { true }
    } ?: CompletableFuture.completedFuture(false)

    @Synchronized
    private fun prepareUnique(
        definition: ArenaDefinition,
        clone: (() -> CompletableFuture<GameWorld>?)? = null,
    ): CompletableFuture<GameArena> {
        val reservation = CompletableFuture<GameArena>()
        check(!arenas.containsKey(definition.id) && pending.putIfAbsent(definition.id, reservation) == null) {
            "Arena ${definition.id} is already active or being prepared"
        }
        val creation = runCatching { clone?.invoke() ?: worlds.createWorld(definition.world) }
            .getOrElse { failure ->
                pending.remove(definition.id, reservation)
                reservation.completeExceptionally(failure)
                return reservation
            }
        creation.whenComplete { world, error ->
            try {
                if (error != null) {
                    reservation.completeExceptionally(error)
                } else {
                    world.setSpawnLocation(definition.waitingSpawn)
                    val arena = PaperGameArena(definition, world, worlds, { current ->
                        definition.template?.let { template -> worlds.resetWorld(current.name, template) }
                            ?: CompletableFuture.failedFuture(
                                IllegalStateException("A full arena reset requires an offline template world."),
                            )
                    }) { arenas.remove(definition.id) }
                    check(arenas.putIfAbsent(definition.id, arena) == null) { "Arena ${definition.id} is already active" }
                    reservation.complete(arena)
                }
            } catch (failure: Throwable) {
                reservation.completeExceptionally(failure)
            } finally {
                pending.remove(definition.id, reservation)
            }
        }
        return reservation
    }
    override fun active(): Collection<GameArena> = arenas.values.toList()
}

private class PaperGameArena(
    override val definition: ArenaDefinition,
    initialWorld: GameWorld,
    private val worlds: GameWorldAccess,
    private val resetWorld: (GameWorld) -> CompletableFuture<GameWorld>,
    private val onClose: () -> Unit,
) : GameArena {
    override var world: GameWorld = initialWorld
        private set
    override fun spawnFor(playerIndex: Int): GameLocation =
        definition.playerSpawns[Math.floorMod(playerIndex, definition.playerSpawns.size)]
    override fun contains(location: GameLocation): Boolean =
        location.world == definition.world && (definition.boundary?.contains(location) ?: true)
    override fun reset(): CompletableFuture<Unit> = resetWorld(world).thenApply { freshWorld ->
        world = freshWorld
        freshWorld.setSpawnLocation(definition.waitingSpawn)
    }
    override fun close(): CompletableFuture<Boolean> = worlds.removeWorld(definition.world).whenComplete { _, error ->
        if (error == null) onClose()
    }
}

/** Paper-specific factory for convenient plugin setup. */
public object PaperGames {
    @JvmStatic
    public fun factory(plugin: Plugin): GameFactory {
        val platform = PaperGamePlatform(plugin)
        return object : GameFactory {
            override fun create(definition: GameDefinition) = platform.createGame(definition)
            override fun close() = platform.close()
        }
    }
}

private class PaperPlayers(private val plugin: Plugin) : GamePlayerDirectory {
    private val scheduler = PaperScheduler(plugin)
    override fun onlinePlayers(): Collection<GamePlayerId> = Bukkit.getOnlinePlayers().map { GamePlayerId(it.uniqueId.toString()) }
    override fun onlinePlayersAsync(): CompletableFuture<Collection<GamePlayerId>> =
        onGlobal { onlinePlayers() }
    override fun name(player: GamePlayerId): String? = resolve(player)?.name
    override fun nameAsync(player: GamePlayerId): CompletableFuture<String?> = onGlobal { name(player) }
    override fun sendMessage(player: GamePlayerId, message: String) = onPlayer(player) { it.sendMessage(Component.text(message)) }
    override fun teleport(player: GamePlayerId, location: GameLocation): CompletableFuture<Boolean> {
        val result = CompletableFuture<Boolean>()
        scheduler.global(
            Runnable {
                val target = resolve(player)
                val world = Bukkit.getWorld(location.world)
                if (target == null || world == null) {
                    result.complete(false)
                } else {
                    val destination = Location(world, location.x, location.y, location.z, location.yaw, location.pitch)
                    val task = scheduler.entity(
                        target,
                        Runnable {
                            runCatching { target.teleportAsync(destination) }
                                .fold({
                                    it.whenComplete { moved, error ->
                                        if (error ==
                                            null
                                        ) {
                                            result.complete(moved)
                                        } else {
                                            result.completeExceptionally(error)
                                        }
                                    }
                                }, result::completeExceptionally)
                        },
                        Runnable { result.complete(false) },
                    )
                    if (task == null) result.complete(false)
                }
            },
        )
        return result
    }
    override fun setGameMode(
        player: GamePlayerId,
        mode: GameMode,
    ) = onPlayer(player) { it.gameMode = org.bukkit.GameMode.valueOf(mode.name) }
    override fun setHealth(player: GamePlayerId, health: Double) = onPlayer(player) {
        require(health >= 0.0 && health.isFinite())
        it.let { target ->
            val maximum = target.getAttribute(Attribute.MAX_HEALTH)?.value ?: return@onPlayer
            target.health = health.coerceAtMost(maximum)
        }
    }
    override fun setFood(player: GamePlayerId, food: Int) = onPlayer(player) {
        require(food in 0..20)
        it.foodLevel = food
    }
    override fun setAllowFlight(player: GamePlayerId, allow: Boolean) = onPlayer(player) { it.allowFlight = allow }
    override fun setFlying(player: GamePlayerId, flying: Boolean) = onPlayer(player) { it.isFlying = flying }
    override fun clearInventory(player: GamePlayerId) = onPlayer(player) { it.inventory.clear() }
    override fun setInventoryItem(player: GamePlayerId, slot: Int, item: GameItem) = onPlayer(player) {
        require(slot in 0..40)
        it.inventory.setItem(slot, item.toPaper())
    }
    override fun giveItem(player: GamePlayerId, item: GameItem): CompletableFuture<Boolean> =
        withPlayer(player) { it.inventory.addItem(item.toPaper()).isEmpty() }
    override fun setExperience(player: GamePlayerId, level: Int, progress: Float) = onPlayer(player) {
        require(level >= 0 && progress in 0f..1f)
        it.apply {
            this.level = level
            exp = progress
        }
    }
    override fun setFireTicks(player: GamePlayerId, ticks: Int) = onPlayer(player) {
        require(ticks >= 0)
        it.fireTicks = ticks
    }
    override fun setInvulnerable(player: GamePlayerId, invulnerable: Boolean) = onPlayer(player) { it.isInvulnerable = invulnerable }
    override fun setGlowing(player: GamePlayerId, glowing: Boolean) = onPlayer(player) { it.isGlowing = glowing }
    override fun setInvisible(player: GamePlayerId, invisible: Boolean) = onPlayer(player) { it.isInvisible = invisible }
    override fun offerResourcePack(player: GamePlayerId, pack: GameResourcePack): CompletableFuture<Boolean> = withPlayer(player) {
        it.sendResourcePacks(pack.toResourcePackRequest())
        true
    }
    override fun clearResourcePacks(player: GamePlayerId): CompletableFuture<Boolean> = withPlayer(player) {
        it.removeResourcePacks()
        true
    }
    override fun listenResourcePackStatus(listener: (GameResourcePackStatusUpdate) -> Unit): AutoCloseable {
        val handler = object : org.bukkit.event.Listener {
            @org.bukkit.event.EventHandler
            fun onResourcePackStatus(event: org.bukkit.event.player.PlayerResourcePackStatusEvent) {
                val status = when (event.status) {
                    org.bukkit.event.player.PlayerResourcePackStatusEvent.Status.ACCEPTED -> GameResourcePackStatus.ACCEPTED
                    org.bukkit.event.player.PlayerResourcePackStatusEvent.Status.DECLINED -> GameResourcePackStatus.DECLINED
                    org.bukkit.event.player.PlayerResourcePackStatusEvent.Status.DOWNLOADED -> GameResourcePackStatus.DOWNLOADED
                    org.bukkit.event.player.PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED -> GameResourcePackStatus.DOWNLOADED
                    org.bukkit.event.player.PlayerResourcePackStatusEvent.Status.DISCARDED -> GameResourcePackStatus.DISCARDED
                    else -> GameResourcePackStatus.FAILED
                }
                listener(GameResourcePackStatusUpdate(GamePlayerId(event.player.uniqueId.toString()), event.id, status))
            }
        }
        Bukkit.getPluginManager().registerEvents(handler, plugin)
        return AutoCloseable { org.bukkit.event.HandlerList.unregisterAll(handler) }
    }
    private fun resolve(id: GamePlayerId): Player? = runCatching { Bukkit.getPlayer(UUID.fromString(id.value)) }.getOrNull()

    private fun <T> onGlobal(action: () -> T): CompletableFuture<T> {
        val result = CompletableFuture<T>()
        scheduler.global(Runnable { runCatching(action).fold(result::complete, result::completeExceptionally) })
        return result
    }

    private fun onPlayer(id: GamePlayerId, action: (Player) -> Unit) {
        scheduler.global(
            Runnable {
                val target = resolve(id) ?: return@Runnable
                scheduler.entity(target, Runnable { action(target) })
            },
        )
    }

    private fun <T> withPlayer(id: GamePlayerId, action: (Player) -> T): CompletableFuture<T> {
        val result = CompletableFuture<T>()
        scheduler.global(
            Runnable {
                val target = resolve(id)
                if (target == null) {
                    result.completeExceptionally(IllegalStateException("Player ${id.value} is not online"))
                } else {
                    val task = scheduler.entity(
                        target,
                        Runnable {
                            runCatching { action(target) }.fold(result::complete, result::completeExceptionally)
                        },
                        Runnable { result.completeExceptionally(IllegalStateException("Player ${id.value} disconnected")) },
                    )
                    if (task == null) result.completeExceptionally(IllegalStateException("Player ${id.value} is not online"))
                }
            },
        )
        return result
    }
}

private class PaperGameScheduler(private val plugin: Plugin) : GameScheduler {
    private val scheduler = PaperScheduler(plugin)

    override fun execute(task: () -> Unit): AutoCloseable = wrap(scheduler.global(Runnable(task)))

    override fun later(delay: Duration, task: () -> Unit): AutoCloseable =
        wrap(scheduler.globalLater(delay.toTicks(), Runnable(task)))

    override fun repeating(initialDelay: Duration, period: Duration, task: () -> Unit): AutoCloseable {
        require(!period.isNegative && !period.isZero)
        return wrap(scheduler.globalTimer(initialDelay.toTicks(), period.toTicks(), Runnable(task)))
    }

    override fun executeAt(location: GameLocation, task: () -> Unit): AutoCloseable =
        scheduleAt(location, 0, task)

    override fun laterAt(location: GameLocation, delay: Duration, task: () -> Unit): AutoCloseable =
        scheduleAt(location, delay.toTicks(), task)

    override fun executeForPlayer(player: GamePlayerId, task: () -> Unit): AutoCloseable =
        scheduleForPlayer(player, 0, task)

    override fun laterForPlayer(player: GamePlayerId, delay: Duration, task: () -> Unit): AutoCloseable =
        scheduleForPlayer(player, delay.toTicks(), task)

    fun countdown(duration: Duration, onTick: (Duration) -> Unit, onComplete: () -> Unit): AutoCloseable {
        require(!duration.isNegative && !duration.isZero)
        val started = System.nanoTime()
        lateinit var task: AutoCloseable
        task = repeating(Duration.ZERO, Duration.ofMillis(50)) {
            val remaining = duration.minusNanos(System.nanoTime() - started)
            if (remaining.isNegative || remaining.isZero) {
                task.close()
                onComplete()
            } else {
                onTick(remaining)
            }
        }
        return task
    }

    private fun scheduleForPlayer(player: GamePlayerId, delayTicks: Long, action: () -> Unit): AutoCloseable {
        val cancelled = java.util.concurrent.atomic.AtomicBoolean()
        val entityTask = java.util.concurrent.atomic.AtomicReference<AutoCloseable?>()
        val lookup = scheduler.global(
            Runnable {
                if (cancelled.get()) return@Runnable
                val target = runCatching { Bukkit.getPlayer(UUID.fromString(player.value)) }.getOrNull() ?: return@Runnable
                val task = if (delayTicks > 0) {
                    scheduler.entityLater(target, delayTicks, Runnable(action))
                } else {
                    scheduler.entity(target, Runnable(action))
                } ?: return@Runnable
                entityTask.set(wrap(task))
                if (cancelled.get()) entityTask.getAndSet(null)?.close()
            },
        )
        return AutoCloseable {
            cancelled.set(true)
            lookup.cancel()
            entityTask.getAndSet(null)?.close()
        }
    }

    private fun scheduleAt(location: GameLocation, delayTicks: Long, action: () -> Unit): AutoCloseable {
        val cancelled = java.util.concurrent.atomic.AtomicBoolean()
        val regionTask = java.util.concurrent.atomic.AtomicReference<AutoCloseable?>()
        val lookup = scheduler.global(
            Runnable {
                if (cancelled.get()) return@Runnable
                val world = Bukkit.getWorld(location.world) ?: return@Runnable
                val nativeLocation = Location(world, location.x, location.y, location.z, location.yaw, location.pitch)
                val task = if (delayTicks > 0) {
                    scheduler.atLater(nativeLocation, delayTicks, Runnable(action))
                } else {
                    scheduler.at(nativeLocation, Runnable(action))
                }
                regionTask.set(wrap(task))
                if (cancelled.get()) regionTask.getAndSet(null)?.close()
            },
        )
        return AutoCloseable {
            cancelled.set(true)
            lookup.cancel()
            regionTask.getAndSet(null)?.close()
        }
    }

    private fun wrap(task: io.papermc.paper.threadedregions.scheduler.ScheduledTask): AutoCloseable = AutoCloseable { task.cancel() }

    private fun Duration.toTicks(): Long {
        require(!isNegative) { "Scheduled delay must not be negative" }
        val millis = toMillis()
        return millis / 50 + if (millis % 50 == 0L) 0 else 1
    }
}

private class PaperWorlds(private val plugin: Plugin) : GameWorldAccess {
    private val folia = isFoliaServer()

    override fun createWorld(name: String): CompletableFuture<GameWorld> = mainFuture {
        requireWorldName(name)
        val existing = Bukkit.getWorld(name)
        if (folia) {
            existing?.let { return@mainFuture PaperGameWorld(it, plugin) }
            error(
                "Folia does not support loading or creating game worlds at runtime. " +
                    "Preload '$name' before server startup and reference that world in the arena definition.",
            )
        }
        require(existing == null) { "Game world $name already exists" }
        PaperGameWorld(Bukkit.createWorld(WorldCreator(name)) ?: error("Could not create world $name"), plugin)
    }
    override fun world(name: String): GameWorld? = Bukkit.getWorld(name)?.let { PaperGameWorld(it, plugin) }
    override fun worldAsync(name: String): CompletableFuture<GameWorld?> = mainFuture { world(name) }
    override fun removeWorld(name: String): CompletableFuture<Boolean> =
        if (folia) {
            CompletableFuture.completedFuture(false)
        } else {
            mainFuture { Bukkit.getWorld(name)?.let { Bukkit.unloadWorld(it, false) } ?: false }
        }
    override fun cloneWorld(template: String, name: String): CompletableFuture<GameWorld> =
        mainFuture {
            require(!folia) { "Folia requires arena template worlds to be cloned before startup" }
            requireWorldName(template)
            requireWorldName(name)
            require(Bukkit.getWorld(name) == null) { "Game world $name already exists" }
            require(Bukkit.getWorld(template) == null) { "Arena template $template must be offline before it can be copied" }
            val files = arenaFiles()
            val source = files.findTemplate(worldId(template))
            val target = worldId(name)
            files.requireUnused(target)
            Triple(files, source, target)
        }.thenCompose { (files, source, target) ->
            CompletableFuture.runAsync { files.copy(source, target) }
                .whenComplete { _, error -> if (error != null) files.delete(target) }
                .thenCompose { mainFuture { loadClone(files, source, target) } }
        }

    private fun loadClone(files: PaperArenaFiles, template: ArenaTemplate, target: WorldId): GameWorld {
        var loaded: World? = null
        return runCatching {
            val world = Bukkit.createWorld(WorldCreator(target.name)) ?: error("Could not load cloned world ${target.name}")
            loaded = world
            files.requireAdopted(template, target, world.worldPath.toFile())
            PaperGameWorld(world, plugin)
        }.onFailure { failure ->
            // Keep the files if the world cannot be unloaded: deleting them under a loaded world would corrupt it.
            if (loaded?.let { Bukkit.unloadWorld(it, false) } != false) {
                runCatching { files.delete(target) }.onFailure(failure::addSuppressed)
            }
        }.getOrThrow()
    }

    override fun resetWorld(name: String, template: String): CompletableFuture<GameWorld> {
        requireWorldName(name)
        requireWorldName(template)
        require(!folia) {
            "Folia requires arena worlds to be reset by restarting with a preloaded clean world"
        }
        // The template is checked first, so that a broken template leaves the current arena untouched.
        return mainFuture { arenaFiles().also { it.findTemplate(worldId(template)) } }.thenCompose { files ->
            removeWorld(name).thenCompose { removed ->
                if (!removed) {
                    return@thenCompose CompletableFuture.failedFuture(
                        IllegalStateException("World $name could not be unloaded for reset"),
                    )
                }
                files.delete(worldId(name))
                cloneWorld(template, name)
            }
        }
    }

    private fun arenaFiles() = PaperArenaFiles(Bukkit.getWorldContainer(), Bukkit.getServer().levelDirectory.toFile())

    private fun worldId(name: String): WorldId = WorldCreator(name).key().let { WorldId(name, it.namespace, it.key) }

    private fun <T> mainFuture(action: () -> T): CompletableFuture<T> {
        val future = CompletableFuture<T>()
        PaperScheduler(plugin).global(Runnable { runCatching(action).fold(future::complete, future::completeExceptionally) })
        return future
    }

    private fun requireWorldName(name: String) {
        require(name.matches(Regex("[A-Za-z0-9._-]+")) && name != "." && name != "..") {
            "World and template names may contain only letters, numbers, '.', '_' and '-'."
        }
    }
}

private fun isFoliaServer(): Boolean = runCatching {
    val buildInfo = Class.forName("io.papermc.paper.ServerBuildInfo")
    val info = buildInfo.getMethod("buildInfo").invoke(null)
    val key = net.kyori.adventure.key.Key.key("papermc", "folia")
    buildInfo.getMethod("isBrandCompatible", net.kyori.adventure.key.Key::class.java).invoke(info, key) == true
}.getOrDefault(false)

private fun GameResourcePack.toResourcePackRequest(): ResourcePackRequest {
    val info = ResourcePackInfo.resourcePackInfo(id, java.net.URI(url), sha1.orEmpty())
    return ResourcePackRequest.resourcePackRequest()
        .packs(info)
        .required(required)
        .prompt(prompt?.let(Component::text))
        .build()
}

private class PaperGameWorld(private val handle: World, private val plugin: Plugin) : GameWorld {
    private val scheduler = PaperScheduler(plugin)
    override val name: String get() = handle.name
    override fun spawnLocation(): GameLocation = handle.spawnLocation.toGameLocation()
    override fun spawnLocationAsync(): CompletableFuture<GameLocation> = onGlobal { spawnLocation() }
    override fun setSpawnLocation(location: GameLocation) {
        require(location.world == name) { "Spawn location belongs to ${location.world}, expected $name" }
        handle.spawnLocation = location.toPaper()
    }
    override fun setSpawnLocationAsync(location: GameLocation): CompletableFuture<Unit> = onGlobal { setSpawnLocation(location) }
    override fun setTime(time: Long) {
        handle.time = time
    }
    override fun setStorming(storming: Boolean) {
        handle.setStorm(storming)
    }
    override fun setTimeAsync(time: Long): CompletableFuture<Unit> = onGlobal { setTime(time) }
    override fun setStormingAsync(storming: Boolean): CompletableFuture<Unit> = onGlobal { setStorming(storming) }
    override fun setGameRule(rule: String, value: String): Boolean {
        val gameRule = org.bukkit.Registry.GAME_RULE.stream()
            .filter { it.key.key.equals(rule.substringAfter(':'), ignoreCase = true) }
            .findFirst()
            .orElse(null) ?: return false
        val parsed: Any = when (gameRule.type) {
            Boolean::class.javaObjectType -> value.toBooleanStrictOrNull() ?: return false
            Int::class.javaObjectType -> value.toIntOrNull() ?: return false
            else -> return false
        }
        return handle.setTypedGameRule(gameRule, parsed)
    }
    override fun setGameRuleAsync(rule: String, value: String): CompletableFuture<Boolean> = onGlobal { setGameRule(rule, value) }
    override fun setBlock(x: Int, y: Int, z: Int, block: String): Boolean {
        val material = Material.matchMaterial(block) ?: return false
        handle.getBlockAt(x, y, z).setType(material, false)
        return true
    }
    override fun setBlockAsync(x: Int, y: Int, z: Int, block: String): CompletableFuture<Boolean> =
        onRegion(x, y, z) { setBlock(x, y, z, block) }
    override fun block(x: Int, y: Int, z: Int): String = handle.getBlockAt(x, y, z).type.key.toString()
    override fun blockAsync(x: Int, y: Int, z: Int): CompletableFuture<String?> = onRegion(x, y, z) { block(x, y, z) }
    override fun entities(): Collection<GameEntity> {
        check(!isFoliaServer()) {
            "A world-wide entity snapshot is not region-safe on Folia; query entities within a specific region instead."
        }
        return handle.entities.map { PaperGameEntity(it, plugin) }
    }
    override fun entitiesAsync(): CompletableFuture<Collection<GameEntity>> =
        if (isFoliaServer()) {
            CompletableFuture.failedFuture(
                UnsupportedOperationException(
                    "A world-wide entity snapshot is not region-safe on Folia; query entities within a specific region instead.",
                ),
            )
        } else {
            onGlobal { entities() }
        }
    override fun spawnEntity(type: String, location: GameLocation): GameEntity? {
        require(location.world == name) { "Entity spawn location belongs to ${location.world}, expected $name" }
        val key = runCatching { NamespacedKey.fromString(type) }.getOrNull() ?: return null
        val entityType = org.bukkit.entity.EntityType.entries.firstOrNull { it.key == key } ?: return null
        return handle.spawnEntity(location.toPaper(), entityType).let { PaperGameEntity(it, plugin) }
    }

    override fun spawnEntityAsync(type: String, location: GameLocation): CompletableFuture<GameEntity?> =
        onRegion(location.x.toInt(), location.y.toInt(), location.z.toInt()) { spawnEntity(type, location) }
    override fun reset(): CompletableFuture<Unit> = if (isFoliaServer()) {
        CompletableFuture.failedFuture(UnsupportedOperationException("Resetting a whole world is not region-safe on Folia"))
    } else {
        onGlobal {
            handle.entities.forEach(BukkitEntity::remove)
            handle.time = 0L
            handle.setStorm(false)
            handle.setThundering(false)
            handle.getBlockAt(handle.spawnLocation).let { block ->
                if (block.type.isAir) block.setType(Material.STONE, false)
            }
        }
    }

    private fun <T> onGlobal(action: () -> T): CompletableFuture<T> {
        val result = CompletableFuture<T>()
        scheduler.global(Runnable { runCatching(action).fold(result::complete, result::completeExceptionally) })
        return result
    }

    private fun <T> onRegion(x: Int, y: Int, z: Int, action: () -> T): CompletableFuture<T> {
        val result = CompletableFuture<T>()
        val location = Location(handle, x.toDouble(), y.toDouble(), z.toDouble())
        scheduler.at(location, Runnable { runCatching(action).fold(result::complete, result::completeExceptionally) })
        return result
    }
}

private class PaperGameEntity(private val handle: BukkitEntity, private val plugin: Plugin) : GameEntity {
    private val scheduler = PaperScheduler(plugin)
    override val id: UUID get() = handle.uniqueId
    override val type: String get() = handle.type.key.toString()
    override var location: GameLocation
        get() = handle.location.toGameLocation()
        set(value) {
            handle.teleport(value.toPaper())
        }
    override var name: String?
        get() = handle.customName()?.let(PlainTextComponentSerializer.plainText()::serialize)
        set(value) {
            handle.customName(value?.let(Component::text))
        }
    override fun remove() {
        handle.remove()
    }

    override fun locationAsync(): CompletableFuture<GameLocation> = onEntity { it.location.toGameLocation() }

    override fun setLocationAsync(location: GameLocation): CompletableFuture<Boolean> {
        val result = CompletableFuture<Boolean>()
        scheduler.global(
            Runnable {
                val destination = runCatching { location.toPaper() }.getOrElse {
                    result.completeExceptionally(it)
                    return@Runnable
                }
                val task = scheduler.entity(
                    handle,
                    Runnable {
                        runCatching { handle.teleportAsync(destination) }
                            .fold(
                                { future ->
                                    future.whenComplete { moved, error ->
                                        if (error ==
                                            null
                                        ) {
                                            result.complete(moved)
                                        } else {
                                            result.completeExceptionally(error)
                                        }
                                    }
                                },
                                result::completeExceptionally,
                            )
                    },
                    Runnable { result.complete(false) },
                )
                if (task == null) result.complete(false)
            },
        )
        return result
    }

    override fun nameAsync(): CompletableFuture<String?> = onEntity {
        it.customName()?.let(PlainTextComponentSerializer.plainText()::serialize)
    }

    override fun setNameAsync(name: String?): CompletableFuture<Unit> = onEntity {
        it.customName(name?.let(Component::text))
    }

    override fun removeAsync(): CompletableFuture<Unit> = onEntity {
        it.remove()
    }

    private fun <T> onEntity(action: (BukkitEntity) -> T): CompletableFuture<T> {
        val result = CompletableFuture<T>()
        scheduler.global(
            Runnable {
                val task = scheduler.entity(
                    handle,
                    Runnable { runCatching { action(handle) }.fold(result::complete, result::completeExceptionally) },
                    Runnable { result.completeExceptionally(IllegalStateException("Entity ${handle.uniqueId} is no longer available")) },
                )
                if (task == null) result.completeExceptionally(IllegalStateException("Entity ${handle.uniqueId} is no longer available"))
            },
        )
        return result
    }
}

private class PaperPresentation(private val plugin: Plugin) : GamePresentation {
    private val scheduler = PaperScheduler(plugin)
    private val bars = ConcurrentHashMap<Pair<UUID, UUID>, BossBar>()
    private val scoreboards = ConcurrentHashMap<UUID, org.bukkit.scoreboard.Scoreboard>()
    private val scoreboardEntries = ConcurrentHashMap<UUID, MutableMap<String, String>>()
    override fun title(
        player: GamePlayerId,
        title: String,
        subtitle: String,
        fadeIn: Duration,
        stay: Duration,
        fadeOut: Duration,
    ) = onMain(player) {
        val times = net.kyori.adventure.title.Title.Times.times(fadeIn, stay, fadeOut)
        it.showTitle(net.kyori.adventure.title.Title.title(Component.text(title), Component.text(subtitle), times))
    }
    override fun actionBar(player: GamePlayerId, message: String) = onMain(player) { it.sendActionBar(Component.text(message)) }
    override fun sound(player: GamePlayerId, key: String, volume: Float, pitch: Float) = onMain(player) {
        require(volume.isFinite() && pitch.isFinite())
        runCatching { net.kyori.adventure.key.Key.key(key) }.getOrNull()?.let { sound ->
            it.playSound(net.kyori.adventure.sound.Sound.sound(sound, net.kyori.adventure.sound.Sound.Source.MASTER, volume, pitch))
        }
    }
    override fun bossBar(player: GamePlayerId, id: UUID, title: String, progress: Float, color: String) = onMain(player) { target ->
        val key = target.uniqueId to id
        val bar = bars.compute(key) { _, existing ->
            val initial = existing ?: BossBar.bossBar(
                Component.text(title),
                progress.coerceIn(0f, 1f),
                runCatching { BossBar.Color.valueOf(color.uppercase()) }.getOrDefault(BossBar.Color.WHITE),
                BossBar.Overlay.PROGRESS,
            )
            initial
                .also {
                    it.name(Component.text(title))
                    it.progress(progress.coerceIn(0f, 1f))
                }
        }!!
        target.showBossBar(bar)
    }
    override fun removeBossBar(player: GamePlayerId, id: UUID) = onMain(player) { target ->
        bars.remove(target.uniqueId to id)?.let(target::hideBossBar)
    }
    override fun scoreboard(player: GamePlayerId, title: String, lines: List<GameScoreboardLine>) = onMain(player) { target ->
        val scoreboard = Bukkit.getScoreboardManager().newScoreboard
        val entries = linkedMapOf<String, String>()
        val objective = scoreboard.registerNewObjective("qavlen_game", org.bukkit.scoreboard.Criteria.DUMMY, Component.text(title))
        objective.displaySlot = org.bukkit.scoreboard.DisplaySlot.SIDEBAR
        lines.take(15).forEachIndexed { index, line ->
            val teamName = "qg$index"
            val entry = "§${index.toString(16)}§r"
            entries[line.id] = entry
            scoreboard.registerNewTeam(teamName).apply {
                addEntry(entry)
                prefix(Component.text(line.text.take(128)))
            }
            objective.getScore(entry).score = line.score
        }
        scoreboards.put(target.uniqueId, scoreboard)
        scoreboardEntries[target.uniqueId] = entries
        target.scoreboard = scoreboard
    }
    override fun updateScoreboardLine(player: GamePlayerId, line: GameScoreboardLine) = onMain(player) { target ->
        val scoreboard = scoreboards[target.uniqueId] ?: return@onMain
        val entry = scoreboardEntries[target.uniqueId]?.get(line.id) ?: return@onMain
        scoreboard.getEntryTeam(entry)?.prefix(Component.text(line.text.take(128)))
        scoreboard.getObjective("qavlen_game")?.getScore(entry)?.score = line.score
    }
    override fun clearScoreboard(player: GamePlayerId) = onMain(player) { target ->
        scoreboards.remove(target.uniqueId)
        scoreboardEntries.remove(target.uniqueId)
        Bukkit.getScoreboardManager().mainScoreboard.let { target.scoreboard = it }
    }
    override fun headerFooter(player: GamePlayerId, header: String, footer: String) = onMain(player) {
        it.sendPlayerListHeaderAndFooter(Component.text(header), Component.text(footer))
    }
    override fun tabListName(player: GamePlayerId, name: String?) = onMain(player) { it.playerListName(name?.let(Component::text)) }
    override fun teamNameTag(player: GamePlayerId, prefix: String, suffix: String) = onMain(player) { target ->
        val teamName = "qavlen_name_${target.uniqueId.toString().replace("-", "").take(12)}"
        val team = target.scoreboard.getTeam(teamName) ?: target.scoreboard.registerNewTeam(teamName)
        team.prefix(Component.text(prefix.take(64)))
        team.suffix(Component.text(suffix.take(64)))
        team.addEntry(target.name)
    }
    override fun resetTeamNameTag(player: GamePlayerId) = onMain(player) { target ->
        target.scoreboard.teams.firstOrNull { target.name in it.entries && it.name.startsWith("qavlen_name_") }?.unregister()
    }
    private fun onMain(id: GamePlayerId, action: (Player) -> Unit) {
        scheduler.global(
            Runnable {
                val target = runCatching { Bukkit.getPlayer(UUID.fromString(id.value)) }.getOrNull() ?: return@Runnable
                scheduler.entity(target, Runnable { runCatching { action(target) } })
            },
        )
    }
}

private class PaperVisibility(private val plugin: Plugin) : GamePlayerVisibility {
    private val scheduler = PaperScheduler(plugin)
    override fun hide(viewer: GamePlayerId, target: GamePlayerId) = onMain(viewer) { source ->
        resolve(target)?.let { source.hidePlayer(plugin, it) }
    }
    override fun show(viewer: GamePlayerId, target: GamePlayerId) = onMain(viewer) { source ->
        resolve(target)?.let { source.showPlayer(plugin, it) }
    }
    override fun spectate(player: GamePlayerId, target: GamePlayerId): CompletableFuture<Boolean> {
        val result = CompletableFuture<Boolean>()
        scheduler.global(
            Runnable {
                val source = resolve(player)
                val destination = resolve(target)
                if (source == null || destination == null) {
                    result.complete(false)
                } else {
                    val task = scheduler.entity(
                        source,
                        Runnable {
                            runCatching {
                                source.spectatorTarget = destination
                                true
                            }
                                .fold(result::complete, result::completeExceptionally)
                        },
                        Runnable { result.complete(false) },
                    )
                    if (task == null) result.complete(false)
                }
            },
        )
        return result
    }
    override fun stopSpectating(player: GamePlayerId) = onMain(player) { it.spectatorTarget = null }
    override fun showTabListEntry(viewer: GamePlayerId, target: GamePlayerId, visible: Boolean) = onMain(viewer) { source ->
        resolve(target)?.let { targetPlayer ->
            if (visible) source.showPlayer(plugin, targetPlayer) else source.hidePlayer(plugin, targetPlayer)
        }
    }
    private fun resolve(id: GamePlayerId): Player? = runCatching { Bukkit.getPlayer(UUID.fromString(id.value)) }.getOrNull()
    private fun onMain(id: GamePlayerId, action: (Player) -> Unit) {
        scheduler.global(
            Runnable {
                val target = resolve(id) ?: return@Runnable
                scheduler.entity(target, Runnable { runCatching { action(target) } })
            },
        )
    }
}

@Suppress("UNCHECKED_CAST")
private fun World.setTypedGameRule(rule: GameRule<*>, value: Any): Boolean = when (rule.type) {
    Boolean::class.javaObjectType -> setGameRule(rule as GameRule<Boolean>, value as Boolean)
    Int::class.javaObjectType -> setGameRule(rule as GameRule<Int>, value as Int)
    else -> false
}

private fun GameLocation.toPaper(): Location = Location(Bukkit.getWorld(world) ?: error("Unknown world $world"), x, y, z, yaw, pitch)
private fun Location.toGameLocation(): GameLocation = GameLocation(world.name, x, y, z, yaw, pitch)
private fun GameItem.toPaper(): ItemStack {
    val stack = ItemStack(Material.matchMaterial(material) ?: error("Unknown material $material"), amount)
    stack.editMeta { meta ->
        displayName?.let { meta.customName(Component.text(it)) }
        if (lore.isNotEmpty()) meta.lore(lore.map(Component::text))
        data.forEach { (key, value) ->
            meta.persistentDataContainer.set(NamespacedKey("qavlen", key), PersistentDataType.STRING, value)
        }
    }
    return stack
}
