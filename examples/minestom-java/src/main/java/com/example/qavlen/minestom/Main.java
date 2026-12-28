package com.example.qavlen.minestom;

import de.quadrixyt.qavlen.commands.ArgumentTypes;
import de.quadrixyt.qavlen.commands.CommandDefinition;
import de.quadrixyt.qavlen.commands.CommandDispatcher;
import de.quadrixyt.qavlen.game.minestom.MinestomGamePlatform;
import de.quadrixyt.qavlen.game.model.ArenaDefinition;
import de.quadrixyt.qavlen.game.model.ArenaDefinitionBuilder;
import de.quadrixyt.qavlen.game.model.GameDefinitionBuilder;
import de.quadrixyt.qavlen.game.model.GameLocation;
import de.quadrixyt.qavlen.game.model.GameState;
import de.quadrixyt.qavlen.game.runtime.GameArena;
import de.quadrixyt.qavlen.game.runtime.GameArenaJava;
import de.quadrixyt.qavlen.game.runtime.GameEvent;
import de.quadrixyt.qavlen.game.runtime.GameInstanceJava;
import de.quadrixyt.qavlen.game.platform.GamePlayerDirectoryJava;
import de.quadrixyt.qavlen.game.platform.GamePresentationJava;
import de.quadrixyt.qavlen.game.platform.GameScoreboardLine;
import de.quadrixyt.qavlen.game.platform.GameSchedulerJava;
import de.quadrixyt.qavlen.game.runtime.DefaultGameInstance;
import de.quadrixyt.qavlen.menu.MenuClickContext;
import de.quadrixyt.qavlen.menu.MenuSpec;
import de.quadrixyt.qavlen.menu.MenusApi;
import de.quadrixyt.qavlen.menu.minestom.MinestomMenus;
import de.quadrixyt.qavlen.minestom.MinestomCommands;
import de.quadrixyt.qavlen.minestom.MinestomPermissions;
import de.quadrixyt.qavlen.minestom.MinestomPlayerArgument;
import net.minestom.server.MinecraftServer;
import net.minestom.server.entity.Player;
import net.minestom.server.event.player.PlayerSpawnEvent;
import net.minestom.server.event.player.PlayerDisconnectEvent;
import net.minestom.server.item.ItemStack;
import net.minestom.server.item.Material;
import net.kyori.adventure.text.Component;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

public final class Main {
    private Main() { }

    public static void main(String[] args) {
        MinecraftServer server = MinecraftServer.init();
        MinestomMenus menus = new MinestomMenus();
        MenuSpec<Player, ItemStack> welcomeMenu = MenusApi.<Player, ItemStack>builder(
                "java-welcome", Component.text("Java example"), 1)
            .item(4, ItemStack.of(Material.DIAMOND), (MenuClickContext<Player, ItemStack> click) -> {
                click.getPlayer().sendMessage(Component.text("This is a Java menu."));
                menus.getRuntime().close(click.getPlayer(), true);
            })
            .build();

        // Commands: Minestom has no permission system, so a development server allows everything.
        MinestomCommands commands = new MinestomCommands(
            MinecraftServer.getCommandManager(),
            MinecraftServer.getConnectionManager(),
            new CommandDispatcher(),
            MinestomPermissions.ALLOW_ALL);
        commands.register(CommandDefinition.builder("menu")
            .description("Opens the welcome menu")
            .executes(context -> menus.open(context.sender(Player.class), welcomeMenu))
            .build());
        commands.register(CommandDefinition.builder("tell")
            .description("Sends a private message")
            .argument("target", new MinestomPlayerArgument(MinecraftServer.getConnectionManager()), "")
            .argument("message", ArgumentTypes.INSTANCE.greedyString(), "")
            .executes(context -> {
                Player target = context.argument("target", Player.class);
                target.sendMessage(Component.text(context.getSource().getName() + ": " + context.argument("message", String.class)));
                context.reply("Sent.");
            })
            .build());

        MinestomGamePlatform platform = new MinestomGamePlatform();
        ArenaDefinition definition = new ArenaDefinitionBuilder("java-example-arena", "java-example-world")
            .waitingSpawn(new GameLocation("java-example-world", 0.5, 65.0, 0.5, 0.0f, 0.0f))
            .playerSpawn(new GameLocation("java-example-world", -3.5, 65.0, 0.5, 0.0f, 0.0f))
            .playerSpawn(new GameLocation("java-example-world", 3.5, 65.0, 0.5, 180.0f, 0.0f))
            .spectatorSpawn(new GameLocation("java-example-world", 0.5, 70.0, 0.5, 0.0f, 0.0f))
            .teamSpawn("red", new GameLocation("java-example-world", -3.5, 65.0, 0.5, 0.0f, 0.0f))
            .teamSpawn("blue", new GameLocation("java-example-world", 3.5, 65.0, 0.5, 180.0f, 0.0f))
            .maxPlayers(16)
            .build();
        GameArena arena = platform.getArenas().prepare(definition).join();
        for (int x = -8; x <= 8; x++) {
            for (int z = -8; z <= 8; z++) {
                arena.block(x, 63, z, "stone");
            }
        }

        DefaultGameInstance match = platform.createGame(new GameDefinitionBuilder("java-example-round")
            .name("Java Example Round")
            .minPlayers(2)
            .maxPlayers(16)
            .countdown(Duration.ofSeconds(15))
            .build());
        GameInstanceJava.addTeam(match, "red", "Red", 8, "#d94a4a");
        GameInstanceJava.addTeam(match, "blue", "Blue", 8, "#4779d1");
        match.listen(event -> {
            if (event instanceof GameEvent.StateChanged changed && changed.getCurrent() == GameState.STARTING) {
                match.begin();
            }
        });
        var reconnectTimeouts = new ConcurrentHashMap<String, AutoCloseable>();

        MinecraftServer.getGlobalEventHandler().addListener(PlayerSpawnEvent.class, event -> {
            if (!event.isFirstSpawn()) return;
            menus.open(event.getPlayer(), welcomeMenu);
            String playerId = event.getPlayer().getUuid().toString();
            boolean joined = GameInstanceJava.join(match, playerId);
            if (!joined && !GameInstanceJava.reconnect(match, playerId)) return;
            var timeout = reconnectTimeouts.remove(playerId);
            if (timeout != null) closeQuietly(timeout);
            String teamId = GameInstanceJava.teamOf(match, playerId);
            if (teamId == null) teamId = GameInstanceJava.assignTeamBalanced(match, playerId);
            final String assignedTeam = teamId;
            GameLocation spawn = teamId == null
                ? arena.getDefinition().getWaitingSpawn()
                : GameArenaJava.spawnFor(arena, assignedTeam, 0);
            GamePlayerDirectoryJava.teleport(platform.getPlayers(), playerId, spawn).thenAccept(moved -> {
                if (moved) {
                    GamePresentationJava.scoreboard(platform.getPresentation(), playerId, "Java Example Round", List.of(
                        new GameScoreboardLine("players", "Players: " + match.getPlayers().size(), 2),
                        new GameScoreboardLine("state", "State: " + match.getState().name(), 1)));
                }
            });
        });
        MinecraftServer.getGlobalEventHandler().addListener(PlayerDisconnectEvent.class, event -> {
            String playerId = event.getPlayer().getUuid().toString();
            if (GameInstanceJava.disconnect(match, playerId)) {
                reconnectTimeouts.put(playerId, GameSchedulerJava.later(
                    platform.getScheduler(), Duration.ofSeconds(30), () -> {
                        AutoCloseable timeout = reconnectTimeouts.remove(playerId);
                        if (timeout != null) {
                            GameInstanceJava.leave(match, playerId);
                            closeQuietly(timeout);
                        }
                    }));
            }
        });

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            reconnectTimeouts.values().forEach(Main::closeQuietly);
            commands.unregisterAll();
            menus.close();
            platform.close();
            MinecraftServer.stopCleanly();
        }));
        server.start("0.0.0.0", 25565);
    }

    private static void closeQuietly(AutoCloseable closeable) {
        try {
            closeable.close();
        } catch (Exception exception) {
            throw new IllegalStateException("Could not cancel reconnect timeout", exception);
        }
    }
}
