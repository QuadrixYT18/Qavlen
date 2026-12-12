package com.example.qavlen.paper

import de.quadrixyt.qavlen.adventure.AdventureMessages
import de.quadrixyt.qavlen.commands.CommandDispatcher
import de.quadrixyt.qavlen.config.ConfigOptions
import de.quadrixyt.qavlen.config.YamlConfig
import de.quadrixyt.qavlen.game.model.ArenaDefinition
import de.quadrixyt.qavlen.game.model.GameDefinition
import de.quadrixyt.qavlen.game.model.GameId
import de.quadrixyt.qavlen.game.model.GameLocation
import de.quadrixyt.qavlen.game.model.GamePlayerId
import de.quadrixyt.qavlen.game.model.GameState
import de.quadrixyt.qavlen.game.model.TeamId
import de.quadrixyt.qavlen.game.paper.PaperGamePlatform
import de.quadrixyt.qavlen.game.runtime.DefaultGameInstance
import de.quadrixyt.qavlen.game.runtime.GameArena
import de.quadrixyt.qavlen.game.runtime.GameTeam
import de.quadrixyt.qavlen.language.Translations
import de.quadrixyt.qavlen.menu.paper.PaperMenus
import de.quadrixyt.qavlen.paper.PaperCommands
import de.quadrixyt.qavlen.paper.PaperScheduler
import de.quadrixyt.qavlen.paper.PersistentKey
import de.quadrixyt.qavlen.paper.listen
import de.quadrixyt.qavlen.updater.UpdateChecker
import de.quadrixyt.qavlen.updater.UpdateResult
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.persistence.PersistentDataType
import org.bukkit.plugin.java.JavaPlugin
import java.time.Duration
import java.util.Locale
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap

class ExamplePlugin : JavaPlugin() {
    private lateinit var updates: UpdateChecker
    private lateinit var gamePlatform: PaperGamePlatform
    private lateinit var menus: PaperMenus
    private lateinit var match: DefaultGameInstance
    private lateinit var arena: CompletableFuture<GameArena>
    private val reconnectTimeouts = ConcurrentHashMap<String, AutoCloseable>()

    override fun onEnable() {
        // Runs on an HTTP thread; logging is thread-safe, game objects would need the scheduler.
        updates = UpdateChecker.modrinth("example-plugin", pluginMeta.version) { platform("paper") }
        updates.checkAsync().thenAccept { result ->
            when (result) {
                is UpdateResult.Available -> logger.info("Version ${result.latestVersion} is available: ${result.releaseUrl}")
                is UpdateResult.UpToDate -> logger.info("Running the latest version")
                is UpdateResult.Failed -> logger.warning("Update check failed: ${result.reason}")
            }
        }

        val config = YamlConfig.load(
            dataPath.resolve("config.yml"),
            ConfigOptions {
                defaults(
                    mapOf(
                        "coins" to mapOf("starting-balance" to 100),
                        "prefix" to "<gray>[Example]</gray>",
                        // MiniMessage from the config; {player} is inserted as plain text and cannot inject tags.
                        "join-message" to "<prefix> <gradient:gold:yellow>Welcome, {player}!</gradient>",
                    ),
                )
            },
        )
        val translations = Translations.builder()
            .defaultLocale(Locale.ENGLISH)
            .resources(javaClass.classLoader, "lang", listOf(Locale.ENGLISH, Locale.GERMAN))
            .directory(dataPath.resolve("lang"))
            .build()
        val messages = AdventureMessages(translations)
        val commands = PaperCommands(this, CommandDispatcher(translations), messages)
        val coins = PersistentKey(this, "coins", PersistentDataType.LONG)

        gamePlatform = PaperGamePlatform(this)
        val definition = GameDefinition(
            id = GameId("example-round"),
            name = "Example Round",
            minPlayers = 2,
            maxPlayers = 16,
            autoStart = true,
            countdown = Duration.ofSeconds(10),
        )
        match = gamePlatform.createGame(definition)
        match.addTeam(GameTeam(TeamId("red"), "Red", maxPlayers = 8, color = "#d94a4a"))
        match.addTeam(GameTeam(TeamId("blue"), "Blue", maxPlayers = 8, color = "#4779d1"))
        arena = gamePlatform.arenas.prepare(
            ArenaDefinition(
                id = "example-arena",
                world = "qavlen-example-arena",
                waitingSpawn = GameLocation("qavlen-example-arena", 0.5, 65.0, 0.5),
                playerSpawns = listOf(
                    GameLocation("qavlen-example-arena", -3.5, 65.0, 0.5),
                    GameLocation("qavlen-example-arena", 3.5, 65.0, 0.5),
                ),
                teamSpawns = mapOf(
                    TeamId("red") to listOf(GameLocation("qavlen-example-arena", -3.5, 65.0, 0.5)),
                    TeamId("blue") to listOf(GameLocation("qavlen-example-arena", 3.5, 65.0, 0.5)),
                ),
            ),
        )
        match.listen { event ->
            if (event is de.quadrixyt.qavlen.game.runtime.GameEvent.StateChanged && event.current == GameState.STARTING) {
                match.begin()
            }
        }

        menus = PaperMenus(this)
        val scheduler = PaperScheduler(this)
        commands.register(CoinsCommand(coins, scheduler, messages, config.getLong("coins.starting-balance", 100)))
        commands.register(PlayersCommand(messages, menus))
        commands.register(SpawnCommand(scheduler, messages))
        listen<PlayerJoinEvent> { event ->
            event.joinMessage(config.getComponent("join-message", "player" to event.player.name))
            val id = GamePlayerId(event.player.uniqueId.toString())
            val joined = match.join(id)
            if (!joined && !match.reconnect(id)) return@listen
            reconnectTimeouts.remove(id.value)?.close()
            val team = match.teamOf(id) ?: match.assignTeamBalanced(id)
            arena.whenComplete { prepared, error ->
                if (error != null) {
                    logger.severe("Could not prepare the example arena: ${error.message}")
                } else {
                    val playerIndex = match.players.indexOf(id).coerceAtLeast(0)
                    val spawn = team?.let { prepared.spawnFor(it, playerIndex) } ?: prepared.definition.waitingSpawn
                    gamePlatform.players.teleport(id, spawn)
                }
            }
            gamePlatform.presentation.scoreboard(
                id,
                "Example Round",
                listOf(
                    de.quadrixyt.qavlen.game.platform.GameScoreboardLine("players", "Players: ${match.players.size}", 2),
                    de.quadrixyt.qavlen.game.platform.GameScoreboardLine("state", "State: ${match.state.name}", 1),
                ),
            )
        }
        listen<PlayerQuitEvent> { event ->
            val id = GamePlayerId(event.player.uniqueId.toString())
            if (match.disconnect(id)) {
                reconnectTimeouts[id.value] = gamePlatform.scheduler.later(Duration.ofSeconds(30)) {
                    reconnectTimeouts.remove(id.value)?.let { timeout ->
                        match.leave(id)
                        timeout.close()
                    }
                }
            }
        }
    }

    override fun onDisable() {
        if (::updates.isInitialized) updates.close()
        if (::menus.isInitialized) menus.close()
        reconnectTimeouts.values.forEach(AutoCloseable::close)
        reconnectTimeouts.clear()
        if (::gamePlatform.isInitialized) gamePlatform.close()
    }
}
