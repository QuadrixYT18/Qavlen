package de.quadrixyt.qavlen.game.minestom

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
import net.kyori.adventure.bossbar.BossBar
import net.kyori.adventure.nbt.CompoundBinaryTag
import net.kyori.adventure.resource.ResourcePackInfo
import net.kyori.adventure.resource.ResourcePackRequest
import net.kyori.adventure.text.Component
import net.minestom.server.MinecraftServer
import net.minestom.server.coordinate.Pos
import net.minestom.server.entity.EntityType
import net.minestom.server.entity.Player
import net.minestom.server.instance.ChunkLoader
import net.minestom.server.instance.InstanceContainer
import net.minestom.server.instance.block.Block
import net.minestom.server.item.ItemStack
import net.minestom.server.item.Material
import net.minestom.server.item.component.CustomData
import net.minestom.server.network.socket.Server
import net.minestom.server.scoreboard.Sidebar
import net.minestom.server.timer.Task
import net.minestom.server.timer.TaskSchedule
import net.minestom.server.world.DimensionType
import java.time.Duration
import java.time.temporal.ChronoUnit
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import net.minestom.server.entity.Entity as MinestomEntity
import net.minestom.server.entity.GameMode as MinestomGameMode

/** Complete Minestom-backed game platform services. */
public class MinestomGamePlatform(public val server: Server = MinecraftServer.getServer()) : GamePlatform, AutoCloseable {
    private val worlds = MinestomWorlds()
    override val players: GamePlayerDirectory = MinestomPlayers(worlds)
    override val scheduler: GameScheduler = MinestomGameScheduler()
    override val world: GameWorldAccess = worlds
    override val presentation: GamePresentation = MinestomPresentation()
    override val visibility: GamePlayerVisibility = MinestomVisibility()
    public val arenas: GameArenaManager = MinestomGameArenaManager(world)
    private val instances = ConcurrentHashMap.newKeySet<DefaultGameInstance>()

    /** Creates and tracks an independent game state machine. */
    public fun createGame(definition: GameDefinition): DefaultGameInstance =
        DefaultGameInstance(
            definition,
            GameCountdownScheduler { duration, tick, complete -> (scheduler as MinestomGameScheduler).countdown(duration, tick, complete) },
            GameClockTaskScheduler { period, task -> scheduler.repeating(period, period, task) },
        )
            .also(instances::add)

    override fun close() {
        instances.forEach(DefaultGameInstance::close)
        instances.clear()
        arenas.active().forEach { runCatching { it.close() } }
    }
}

private class MinestomGameArenaManager(private val worlds: GameWorldAccess) : GameArenaManager {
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
                    val arena = MinestomGameArena(definition, world, worlds, { current ->
                        definition.template?.let { template -> worlds.resetWorld(current.name, template) }
                            ?: CompletableFuture.failedFuture(
                                IllegalStateException("A full arena reset requires a registered template instance."),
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

private class MinestomGameArena(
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
    override fun close(): CompletableFuture<Boolean> = worlds.removeWorld(definition.world).whenComplete { removed, error ->
        if (error == null && removed == true) onClose()
    }
}

/** Minestom-specific factory for convenient server setup. */
public object MinestomGames {
    @JvmStatic
    public fun factory(server: Server = MinecraftServer.getServer()): GameFactory {
        val platform = MinestomGamePlatform(server)
        return object : GameFactory {
            override fun create(definition: GameDefinition) = platform.createGame(definition)
            override fun close() = platform.close()
        }
    }
}

private class MinestomPlayers(private val worlds: MinestomWorlds) : GamePlayerDirectory {
    override fun onlinePlayers(): Collection<GamePlayerId> = MinecraftServer.getConnectionManager().onlinePlayers.map {
        GamePlayerId(it.uuid.toString())
    }
    override fun name(player: GamePlayerId): String? = resolve(player)?.username
    override fun sendMessage(player: GamePlayerId, message: String) {
        resolve(player)?.sendMessage(Component.text(message))
    }
    override fun teleport(player: GamePlayerId, location: GameLocation): CompletableFuture<Boolean> {
        val target = resolve(player) ?: return CompletableFuture.completedFuture(false)
        val instance = worlds[location.world]?.instance
            ?: return CompletableFuture.completedFuture(false)
        return target.setInstance(instance, location.toPos()).thenApply { true }
    }
    override fun setGameMode(player: GamePlayerId, mode: GameMode) {
        resolve(player)?.gameMode = MinestomGameMode.valueOf(mode.name)
    }
    override fun setHealth(player: GamePlayerId, health: Double) {
        require(health >= 0.0 && health.isFinite())
        resolve(player)?.health = health.toFloat()
    }
    override fun setFood(player: GamePlayerId, food: Int) {
        require(food in 0..20)
        resolve(player)?.food = food
    }
    override fun setAllowFlight(player: GamePlayerId, allow: Boolean) {
        resolve(player)?.setAllowFlying(allow)
    }
    override fun setFlying(player: GamePlayerId, flying: Boolean) {
        resolve(player)?.isFlying = flying
    }
    override fun clearInventory(player: GamePlayerId) {
        resolve(player)?.inventory?.clear()
    }
    override fun setInventoryItem(player: GamePlayerId, slot: Int, item: GameItem) {
        val inventory = resolve(player)?.inventory ?: return
        require(slot in 0 until inventory.size)
        inventory.setItemStack(slot, item.toMinestom())
    }
    override fun giveItem(player: GamePlayerId, item: GameItem): CompletableFuture<Boolean> {
        val target = resolve(player) ?: return CompletableFuture.completedFuture(false)
        return CompletableFuture.completedFuture(target.inventory.addItemStack(item.toMinestom()))
    }
    override fun setExperience(player: GamePlayerId, level: Int, progress: Float) {
        require(level >= 0 && progress in 0f..1f)
        resolve(player)?.apply {
            setLevel(level)
            exp = progress
        }
    }
    override fun setFireTicks(player: GamePlayerId, ticks: Int) {
        require(ticks >= 0)
        resolve(player)?.setFireTicks(ticks)
    }
    override fun setInvulnerable(player: GamePlayerId, invulnerable: Boolean) {
        resolve(player)?.setInvulnerable(invulnerable)
    }
    override fun setGlowing(player: GamePlayerId, glowing: Boolean) {
        resolve(player)?.isGlowing = glowing
    }
    override fun setInvisible(player: GamePlayerId, invisible: Boolean) {
        resolve(player)?.isInvisible = invisible
    }
    override fun offerResourcePack(player: GamePlayerId, pack: GameResourcePack): CompletableFuture<Boolean> {
        val target = resolve(player) ?: return CompletableFuture.completedFuture(false)
        return runCatching {
            target.sendResourcePacks(pack.toResourcePackRequest())
            true
        }.fold(CompletableFuture<Boolean>::completedFuture, CompletableFuture<Boolean>::failedFuture)
    }
    override fun clearResourcePacks(player: GamePlayerId): CompletableFuture<Boolean> {
        val target = resolve(player) ?: return CompletableFuture.completedFuture(false)
        return runCatching {
            target.clearResourcePacks()
            true
        }.fold(CompletableFuture<Boolean>::completedFuture, CompletableFuture<Boolean>::failedFuture)
    }
    override fun listenResourcePackStatus(listener: (GameResourcePackStatusUpdate) -> Unit): AutoCloseable {
        val global = MinecraftServer.getGlobalEventHandler()
        val node = net.minestom.server.event.EventNode.all("qavlen-pack-${UUID.randomUUID()}")
        node.addListener(net.minestom.server.event.player.PlayerResourcePackStatusEvent::class.java) { event ->
            val status = when (event.status) {
                net.kyori.adventure.resource.ResourcePackStatus.ACCEPTED -> GameResourcePackStatus.ACCEPTED
                net.kyori.adventure.resource.ResourcePackStatus.DECLINED -> GameResourcePackStatus.DECLINED
                net.kyori.adventure.resource.ResourcePackStatus.DOWNLOADED,
                net.kyori.adventure.resource.ResourcePackStatus.SUCCESSFULLY_LOADED,
                -> GameResourcePackStatus.DOWNLOADED
                net.kyori.adventure.resource.ResourcePackStatus.DISCARDED -> GameResourcePackStatus.DISCARDED
                else -> GameResourcePackStatus.FAILED
            }
            listener(
                GameResourcePackStatusUpdate(
                    GamePlayerId(event.player.uuid.toString()),
                    event.packUuid,
                    status,
                ),
            )
        }
        global.addChild(node)
        return AutoCloseable { global.removeChild(node) }
    }
    private fun resolve(id: GamePlayerId): Player? = runCatching { UUID.fromString(id.value) }.getOrNull()?.let { uuid ->
        MinecraftServer.getConnectionManager().onlinePlayers.firstOrNull { it.uuid == uuid }
    }
}

private fun GameResourcePack.toResourcePackRequest(): ResourcePackRequest {
    val info = ResourcePackInfo.resourcePackInfo(id, java.net.URI(url), sha1.orEmpty())
    return ResourcePackRequest.resourcePackRequest()
        .packs(info)
        .required(required)
        .prompt(prompt?.let(Component::text))
        .build()
}

private class MinestomGameScheduler : GameScheduler {
    override fun execute(task: () -> Unit): AutoCloseable = schedule(Duration.ZERO, null, task)
    override fun later(delay: Duration, task: () -> Unit): AutoCloseable = schedule(delay, null, task)
    override fun repeating(initialDelay: Duration, period: Duration, task: () -> Unit): AutoCloseable {
        require(!period.isNegative && !period.isZero)
        return schedule(initialDelay, period, task)
    }

    override fun executeAt(location: GameLocation, task: () -> Unit): AutoCloseable = execute(task)

    override fun laterAt(location: GameLocation, delay: Duration, task: () -> Unit): AutoCloseable = later(delay, task)

    override fun executeForPlayer(player: GamePlayerId, task: () -> Unit): AutoCloseable = execute(task)

    override fun laterForPlayer(player: GamePlayerId, delay: Duration, task: () -> Unit): AutoCloseable = later(delay, task)
    fun countdown(duration: Duration, onTick: (Duration) -> Unit, onComplete: () -> Unit): AutoCloseable {
        require(!duration.isNegative && !duration.isZero)
        val started = System.nanoTime()
        val handle = java.util.concurrent.atomic.AtomicReference<Task?>()
        val task = scheduleTask(Duration.ZERO, Duration.ofMillis(50)) {
            val remaining = duration.minusNanos(System.nanoTime() - started)
            if (remaining.isNegative || remaining.isZero) {
                handle.getAndSet(null)?.cancel()
                onComplete()
            } else {
                onTick(remaining)
            }
        }
        handle.set(task)
        return AutoCloseable { handle.getAndSet(null)?.cancel() }
    }
    private fun schedule(delay: Duration, period: Duration?, task: () -> Unit): AutoCloseable {
        val handle = scheduleTask(delay, period, task)
        return AutoCloseable { handle.cancel() }
    }
    private fun scheduleTask(delay: Duration, period: Duration?, task: () -> Unit): Task {
        require(!delay.isNegative)
        val scheduler = MinecraftServer.getSchedulerManager()
        val builder = scheduler.buildTask(task).delay(delay.toMinestomSchedule())
        if (period != null) builder.repeat(period.toMinestomSchedule())
        return builder.schedule()
    }
    private fun Duration.toMinestomSchedule(): TaskSchedule =
        if (isZero) TaskSchedule.immediate() else TaskSchedule.duration(toMillis().coerceAtLeast(1), ChronoUnit.MILLIS)
}

private class MinestomWorlds : GameWorldAccess {
    private val worlds = ConcurrentHashMap<String, MinestomGameWorld>()
    operator fun get(name: String): MinestomGameWorld? = worlds[name]
    override fun createWorld(name: String): CompletableFuture<GameWorld> {
        requireWorldName(name)
        require(!worlds.containsKey(name)) { "Game world $name already exists" }
        val instance = MinecraftServer.getInstanceManager().createInstanceContainer(DimensionType.OVERWORLD)
        val wrapper = MinestomGameWorld(instance, name)
        check(worlds.putIfAbsent(name, wrapper) == null) { "Game world $name already exists" }
        return CompletableFuture.completedFuture(wrapper)
    }
    override fun world(name: String): GameWorld? = worlds[name]
    override fun removeWorld(name: String): CompletableFuture<Boolean> {
        val wrapper = worlds.remove(name) ?: return CompletableFuture.completedFuture(false)
        wrapper.instance.players.toList().forEach { it.kick("This game instance is closing") }
        MinecraftServer.getInstanceManager().unregisterInstance(wrapper.instance)
        return CompletableFuture.completedFuture(true)
    }
    override fun cloneWorld(template: String, name: String): CompletableFuture<GameWorld> {
        requireWorldName(template)
        requireWorldName(name)
        val source = worlds[template] ?: error("Minestom arena template $template is not registered")
        require(!worlds.containsKey(name)) { "Game world $name already exists" }
        val loader = object : ChunkLoader {
            override fun loadChunk(instance: net.minestom.server.instance.Instance, chunkX: Int, chunkZ: Int) =
                source.instance.getChunk(chunkX, chunkZ)?.let { sourceChunk ->
                    sourceChunk.lockReadLock()
                    try {
                        sourceChunk.copy(instance, chunkX, chunkZ)
                    } finally {
                        sourceChunk.unlockReadLock()
                    }
                } ?: throw IllegalStateException("Template $template has no loaded chunk at $chunkX,$chunkZ")

            override fun saveChunk(chunk: net.minestom.server.instance.Chunk) = Unit
        }
        val instance = MinecraftServer.getInstanceManager().createInstanceContainer(source.instance.dimensionType, loader)
        source.instance.chunks.forEach { chunk -> instance.loadChunk(chunk.chunkX, chunk.chunkZ).join() }
        val wrapper = MinestomGameWorld(instance, name)
        check(worlds.putIfAbsent(name, wrapper) == null) { "Game world $name already exists" }
        return CompletableFuture.completedFuture(wrapper)
    }
    override fun resetWorld(name: String, template: String): CompletableFuture<GameWorld> =
        run {
            requireWorldName(name)
            requireWorldName(template)
            removeWorld(name).thenCompose { removed ->
                if (removed) {
                    cloneWorld(template, name)
                } else {
                    CompletableFuture.failedFuture(IllegalStateException("World $name could not be removed for reset"))
                }
            }
        }

    private fun requireWorldName(name: String) {
        require(name.matches(Regex("[A-Za-z0-9._-]+")) && name != "." && name != "..") {
            "World and template names may contain only letters, numbers, '.', '_' and '-'."
        }
    }
}

private class MinestomGameWorld(internal val instance: InstanceContainer, override val name: String) : GameWorld {
    private var spawn = Pos(0.0, 64.0, 0.0)
    override fun spawnLocation(): GameLocation = spawn.toGameLocation(name)
    override fun setSpawnLocation(location: GameLocation) {
        require(location.world == name) { "Spawn location belongs to ${location.world}, expected $name" }
        spawn = location.toPos()
    }
    override fun setTime(time: Long) {
        instance.time = time
    }
    override fun setStorming(storming: Boolean) {
        instance.setWeather(if (storming) net.minestom.server.instance.Weather.RAIN else net.minestom.server.instance.Weather.CLEAR)
    }
    override fun setGameRule(rule: String, value: String): Boolean = false
    override fun reset(): CompletableFuture<Unit> {
        instance.entities.toList().forEach(MinestomEntity::remove)
        instance.chunks.toList().forEach { chunk -> instance.unloadChunk(chunk) }
        spawn = Pos(0.0, 64.0, 0.0)
        instance.time = 0L
        instance.setWeather(net.minestom.server.instance.Weather.CLEAR)
        return CompletableFuture.completedFuture(Unit)
    }
    override fun setBlock(x: Int, y: Int, z: Int, block: String): Boolean {
        val material = Material.fromKey("minecraft:${block.substringAfter(':').lowercase()}") ?: return false
        instance.setBlock(x, y, z, Block.fromKey(material.key()))
        return true
    }
    override fun block(x: Int, y: Int, z: Int): String? =
        instance.getBlock(x, y, z, Block.Getter.Condition.TYPE)?.key()?.asString()
    override fun entities(): Collection<GameEntity> = instance.entities.map { MinestomGameEntity(it, name) }
    override fun spawnEntity(type: String, location: GameLocation): GameEntity? {
        val entityType = EntityType.fromKey("minecraft:${type.substringAfter(':').lowercase()}") ?: return null
        return MinestomEntity(entityType).also { it.setInstance(instance, location.toPos()) }.let { MinestomGameEntity(it, name) }
    }
}

private class MinestomGameEntity(private val handle: MinestomEntity, private val worldName: String?) : GameEntity {
    override val id: UUID get() = handle.uuid
    override val type: String get() = handle.entityType.key().asString()
    override var location: GameLocation
        get() = handle.position.toGameLocation(worldName ?: handle.instance.dimensionName)
        set(value) {
            require(value.world == worldName) { "Entity belongs to $worldName, not ${value.world}" }
            handle.teleport(value.toPos())
        }
    override var name: String?
        get() = handle.get(net.minestom.server.component.DataComponents.CUSTOM_NAME)?.toString()
        set(value) {
            handle.set(net.minestom.server.component.DataComponents.CUSTOM_NAME, value?.let(Component::text) ?: Component.empty())
        }
    override fun remove() {
        handle.remove()
    }
}

private class MinestomPresentation : GamePresentation {
    private val bars = ConcurrentHashMap<Pair<UUID, UUID>, BossBar>()
    private val sidebars = ConcurrentHashMap<UUID, Sidebar>()
    private val playerTeams = ConcurrentHashMap<UUID, String>()
    override fun title(player: GamePlayerId, title: String, subtitle: String, fadeIn: Duration, stay: Duration, fadeOut: Duration) {
        val times = net.kyori.adventure.title.Title.Times.times(fadeIn, stay, fadeOut)
        resolve(player)?.showTitle(net.kyori.adventure.title.Title.title(Component.text(title), Component.text(subtitle), times))
    }
    override fun actionBar(player: GamePlayerId, message: String) {
        resolve(player)?.sendActionBar(Component.text(message))
    }
    override fun sound(player: GamePlayerId, key: String, volume: Float, pitch: Float) {
        require(volume.isFinite() && pitch.isFinite())
        val sound = runCatching { net.kyori.adventure.key.Key.key(key) }.getOrNull() ?: return
        val soundEffect = net.kyori.adventure.sound.Sound.sound(
            sound,
            net.kyori.adventure.sound.Sound.Source.MASTER,
            volume,
            pitch,
        )
        resolve(player)?.playSound(soundEffect)
    }
    override fun bossBar(player: GamePlayerId, id: UUID, title: String, progress: Float, color: String) {
        val target = resolve(player) ?: return
        val bar = bars.compute(target.uuid to id) { _, existing ->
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
    override fun removeBossBar(player: GamePlayerId, id: UUID) {
        val target = resolve(player) ?: return
        bars.remove(target.uuid to id)?.let(target::hideBossBar)
    }
    override fun scoreboard(player: GamePlayerId, title: String, lines: List<GameScoreboardLine>) {
        val target = resolve(player) ?: return
        val sidebar = sidebars.computeIfAbsent(target.uuid) { Sidebar(Component.text(title)) }
        sidebar.setTitle(Component.text(title))
        val retained = lines.take(16).map { it.id }.toSet()
        sidebar.lines.map { it.id }.filterNot(retained::contains).forEach(sidebar::removeLine)
        lines.take(16).forEachIndexed { index, line ->
            if (sidebar.getLine(line.id) == null) {
                sidebar.createLine(Sidebar.ScoreboardLine(line.id, Component.text(line.text), line.score))
            } else {
                sidebar.updateLineContent(line.id, Component.text(line.text))
                sidebar.updateLineScore(line.id, line.score)
            }
        }
        sidebar.addViewer(target)
    }
    override fun updateScoreboardLine(player: GamePlayerId, line: GameScoreboardLine) {
        sidebars[runCatching { UUID.fromString(player.value) }.getOrNull()]?.let { sidebar ->
            if (sidebar.getLine(line.id) == null) {
                sidebar.createLine(Sidebar.ScoreboardLine(line.id, Component.text(line.text), line.score))
            } else {
                sidebar.updateLineContent(line.id, Component.text(line.text))
                sidebar.updateLineScore(line.id, line.score)
            }
        }
    }
    override fun clearScoreboard(player: GamePlayerId) {
        val uuid = runCatching { UUID.fromString(player.value) }.getOrNull() ?: return
        val target = resolve(player) ?: return
        sidebars.remove(uuid)?.removeViewer(target)
    }
    override fun headerFooter(player: GamePlayerId, header: String, footer: String) {
        resolve(player)?.sendPlayerListHeaderAndFooter(Component.text(header), Component.text(footer))
    }
    override fun tabListName(player: GamePlayerId, name: String?) {
        resolve(player)?.displayName = name?.let(Component::text)
    }
    override fun teamNameTag(player: GamePlayerId, prefix: String, suffix: String) {
        val target = resolve(player) ?: return
        val teamName = playerTeams.computeIfAbsent(target.uuid) { "qv${it.toString().replace("-", "").take(14)}" }
        val manager = MinecraftServer.getTeamManager()
        val team = manager.getTeam(teamName)
            ?: manager.createTeam(teamName, Component.text(prefix), null, Component.text(suffix))
        if (manager.getTeam(teamName) === team) {
            team.updatePrefix(Component.text(prefix))
            team.updateSuffix(Component.text(suffix))
        }
        target.team = team
    }
    override fun resetTeamNameTag(player: GamePlayerId) {
        val target = resolve(player) ?: return
        target.team = null
        playerTeams.remove(target.uuid)?.let(MinecraftServer.getTeamManager()::deleteTeam)
    }
    private fun resolve(id: GamePlayerId): Player? = runCatching { UUID.fromString(id.value) }.getOrNull()?.let { uuid ->
        MinecraftServer.getConnectionManager().onlinePlayers.firstOrNull { it.uuid == uuid }
    }
}

private class MinestomVisibility : GamePlayerVisibility {
    override fun hide(viewer: GamePlayerId, target: GamePlayerId) {
        val source = resolve(viewer) ?: return
        resolve(target)?.removeViewer(source)
    }
    override fun show(viewer: GamePlayerId, target: GamePlayerId) {
        val source = resolve(viewer) ?: return
        resolve(target)?.addViewer(source)
    }
    override fun spectate(player: GamePlayerId, target: GamePlayerId): CompletableFuture<Boolean> {
        val source = resolve(player) ?: return CompletableFuture.completedFuture(false)
        val destination = resolve(target) ?: return CompletableFuture.completedFuture(false)
        source.spectate(destination)
        return CompletableFuture.completedFuture(true)
    }
    override fun stopSpectating(player: GamePlayerId) {
        resolve(player)?.stopSpectating()
    }
    override fun showTabListEntry(viewer: GamePlayerId, target: GamePlayerId, visible: Boolean) {
        resolve(target)?.isListed = visible
    }
    private fun resolve(id: GamePlayerId): Player? = runCatching { UUID.fromString(id.value) }.getOrNull()?.let { uuid ->
        MinecraftServer.getConnectionManager().onlinePlayers.firstOrNull { it.uuid == uuid }
    }
}

private fun GameLocation.toPos(): Pos = Pos(x, y, z, yaw, pitch)
private fun Pos.toGameLocation(world: String): GameLocation = GameLocation(world, x, y, z, yaw, pitch)
private fun GameItem.toMinestom(): ItemStack {
    val material = Material.fromKey("minecraft:${material.substringAfter(':').lowercase()}")
        ?: error("Unknown material ${this.material}")
    var stack = ItemStack.of(material, amount)
    displayName?.let { stack = stack.withCustomName(Component.text(it)) }
    if (lore.isNotEmpty()) stack = stack.withLore(lore.map(Component::text))
    if (data.isNotEmpty()) {
        val values = CompoundBinaryTag.builder()
        data.forEach { (key, value) -> values.putString(key, value) }
        val customData = CompoundBinaryTag.builder().put("qavlen", values.build()).build()
        stack = stack.with(net.minestom.server.component.DataComponents.CUSTOM_DATA, CustomData(customData))
    }
    return stack
}
