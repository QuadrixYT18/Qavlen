package com.example.qavlen.minestom

import de.quadrixyt.qavlen.commands.ArgumentTypes
import de.quadrixyt.qavlen.commands.CommandDispatcher
import de.quadrixyt.qavlen.commands.argument
import de.quadrixyt.qavlen.commands.command
import de.quadrixyt.qavlen.game.minestom.MinestomGamePlatform
import de.quadrixyt.qavlen.game.model.ArenaDefinition
import de.quadrixyt.qavlen.game.model.GameDefinition
import de.quadrixyt.qavlen.game.model.GameId
import de.quadrixyt.qavlen.game.model.GameLocation
import de.quadrixyt.qavlen.game.model.GamePlayerId
import de.quadrixyt.qavlen.game.model.GameState
import de.quadrixyt.qavlen.game.model.TeamId
import de.quadrixyt.qavlen.game.runtime.GameTeam
import de.quadrixyt.qavlen.menu.menu
import de.quadrixyt.qavlen.menu.minestom.MinestomMenus
import de.quadrixyt.qavlen.minestom.MinestomCommands
import de.quadrixyt.qavlen.minestom.MinestomPermissions
import de.quadrixyt.qavlen.minestom.MinestomPlayerArgument
import net.minestom.server.MinecraftServer
import net.minestom.server.entity.Player
import net.minestom.server.event.player.PlayerDisconnectEvent
import net.minestom.server.event.player.PlayerSpawnEvent
import net.minestom.server.item.ItemStack
import net.minestom.server.item.Material
import net.kyori.adventure.text.Component
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

fun main() {
    val server = MinecraftServer.init()
    val menus = MinestomMenus()
    val welcomeMenu = menu<Player, ItemStack>("welcome", Component.text("Example server"), 1) {
        item(4, ItemStack.of(Material.DIAMOND)) { click ->
            click.player.sendMessage(Component.text("This menu is private to your session."))
            menus.runtime.close(click.player, closeInventory = true)
        }
    }

    // Commands: Minestom has no permission system, so a development server allows everything.
    val commands = MinestomCommands(
        MinecraftServer.getCommandManager(),
        MinecraftServer.getConnectionManager(),
        CommandDispatcher(),
        MinestomPermissions.ALLOW_ALL,
    )
    commands.register(
        command("menu") { root ->
            root.description("Opens the welcome menu")
            root.executes { menus.open(it.sender(Player::class.java), welcomeMenu) }
        },
    )
    commands.register(
        command("tell") { root ->
            root.description("Sends a private message")
            root.argument("target", MinestomPlayerArgument(MinecraftServer.getConnectionManager()))
            root.argument("message", ArgumentTypes.greedyString())
            root.executes {
                it.argument<Player>("target").sendMessage(Component.text("${it.source.name}: ${it.argument<String>("message")}"))
                it.reply("Sent.")
            }
        },
    )

    val platform = MinestomGamePlatform()
    val arenaDefinition = ArenaDefinition(
        id = "example-arena",
        world = "example-arena-world",
        waitingSpawn = GameLocation("example-arena-world", 0.5, 65.0, 0.5),
        playerSpawns = listOf(
            GameLocation("example-arena-world", -3.5, 65.0, 0.5),
            GameLocation("example-arena-world", 3.5, 65.0, 0.5),
        ),
        spectatorSpawn = GameLocation("example-arena-world", 0.5, 70.0, 0.5),
        teamSpawns = mapOf(
            TeamId("red") to listOf(GameLocation("example-arena-world", -3.5, 65.0, 0.5)),
            TeamId("blue") to listOf(GameLocation("example-arena-world", 3.5, 65.0, 0.5)),
        ),
    )
    val arena = platform.arenas.prepare(arenaDefinition).join()
    for (x in -8..8) {
        for (z in -8..8) {
            arena.block(x, 63, z, "stone")
        }
    }

    val match = platform.createGame(
        GameDefinition(
            id = GameId("example-round"),
            name = "Example Round",
            minPlayers = 2,
            maxPlayers = 16,
            countdown = Duration.ofSeconds(15),
        ),
    )
    match.addTeam(GameTeam(TeamId("red"), "Red", 8, "#d94a4a"))
    match.addTeam(GameTeam(TeamId("blue"), "Blue", 8, "#4779d1"))
    match.listen { event ->
        if (event is de.quadrixyt.qavlen.game.runtime.GameEvent.StateChanged && event.current == GameState.STARTING) {
            match.begin()
        }
    }
    val reconnectTimeouts = ConcurrentHashMap<String, AutoCloseable>()

    MinecraftServer.getGlobalEventHandler().addListener(PlayerSpawnEvent::class.java) { event ->
        if (!event.isFirstSpawn) return@addListener
        menus.open(event.player, welcomeMenu)
        val playerId = GamePlayerId(event.player.uuid.toString())
        val joined = match.join(playerId)
        if (!joined && !match.reconnect(playerId)) return@addListener
        reconnectTimeouts.remove(playerId.value)?.close()
        val team = match.teamOf(playerId) ?: match.assignTeamBalanced(playerId)
        val spawn = team?.let { arena.spawnFor(it, 0) } ?: arena.definition.waitingSpawn
        platform.players.teleport(playerId, spawn).thenAccept { moved ->
            if (moved) {
                platform.presentation.scoreboard(
                    playerId,
                    "Example Round",
                    listOf(
                        de.quadrixyt.qavlen.game.platform.GameScoreboardLine("players", "Players: ${match.players.size}", 2),
                        de.quadrixyt.qavlen.game.platform.GameScoreboardLine("state", "State: ${match.state.name}", 1),
                    ),
                )
            }
        }
    }
    MinecraftServer.getGlobalEventHandler().addListener(PlayerDisconnectEvent::class.java) { event ->
        val playerId = GamePlayerId(event.player.uuid.toString())
        if (match.disconnect(playerId)) {
            reconnectTimeouts[playerId.value] = platform.scheduler.later(Duration.ofSeconds(30)) {
                reconnectTimeouts.remove(playerId.value)?.let { timeout ->
                    match.leave(playerId)
                    timeout.close()
                }
            }
        }
    }

    Runtime.getRuntime().addShutdownHook(Thread {
        reconnectTimeouts.values.forEach(AutoCloseable::close)
        commands.unregisterAll()
        menus.close()
        platform.close()
        MinecraftServer.stopCleanly()
    })
    server.start("0.0.0.0", 25565)
}
