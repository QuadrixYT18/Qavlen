package com.example.qavlen.paper;

import de.quadrixyt.qavlen.commands.CommandDispatcher;
import de.quadrixyt.qavlen.config.ConfigOptions;
import de.quadrixyt.qavlen.config.YamlConfig;
import de.quadrixyt.qavlen.language.Placeholder;
import de.quadrixyt.qavlen.language.Translations;
import de.quadrixyt.qavlen.menu.paper.PaperMenus;
import de.quadrixyt.qavlen.game.model.ArenaDefinitionBuilder;
import de.quadrixyt.qavlen.game.model.GameDefinitionBuilder;
import de.quadrixyt.qavlen.game.model.GameLocation;
import de.quadrixyt.qavlen.game.model.GameState;
import de.quadrixyt.qavlen.game.paper.PaperGamePlatform;
import de.quadrixyt.qavlen.game.platform.GamePlayerDirectoryJava;
import de.quadrixyt.qavlen.game.platform.GamePresentationJava;
import de.quadrixyt.qavlen.game.platform.GameSchedulerJava;
import de.quadrixyt.qavlen.game.platform.GameScoreboardLine;
import de.quadrixyt.qavlen.game.runtime.DefaultGameInstance;
import de.quadrixyt.qavlen.game.runtime.GameArena;
import de.quadrixyt.qavlen.game.runtime.GameArenaJava;
import de.quadrixyt.qavlen.game.runtime.GameEvent;
import de.quadrixyt.qavlen.game.runtime.GameInstanceJava;
import de.quadrixyt.qavlen.paper.Events;
import de.quadrixyt.qavlen.paper.PaperCommands;
import de.quadrixyt.qavlen.updater.UpdateChecker;
import de.quadrixyt.qavlen.updater.UpdateOptions;
import de.quadrixyt.qavlen.updater.UpdateResult;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public final class ExamplePlugin extends JavaPlugin {
    private UpdateChecker updates;
    private PaperGamePlatform gamePlatform;
    private PaperMenus menus;
    private DefaultGameInstance match;
    private CompletableFuture<GameArena> arena;
    private final Map<String, AutoCloseable> reconnectTimeouts = new ConcurrentHashMap<>();

    @Override
    public void onEnable() {
        updates = UpdateChecker.hangar("ExampleAuthor/ExamplePlugin", getPluginMeta().getVersion(),
            UpdateOptions.builder().platform("paper").build());
        updates.checkAsync().thenAccept(result -> {
            if (result instanceof UpdateResult.Available update) {
                getLogger().info("Version " + update.getLatestVersion() + " is available: " + update.getReleaseUrl());
            } else if (result instanceof UpdateResult.Failed failed) {
                getLogger().warning("Update check failed: " + failed.getReason());
            }
        });

        Translations translations = Translations.builder()
            .messages(Locale.ENGLISH, Map.of(
                "heal.done", "<green>Healed <white>{player}</white>.",
                "welcome", "<gray>Welcome, <white>{player}</white>!"))
            .directory(getDataPath().resolve("lang"))
            .build();
        // MiniMessage texts can also live in the configuration; getComponent renders them with safe placeholders.
        YamlConfig config = YamlConfig.load(getDataPath().resolve("config.yml"), ConfigOptions.builder()
            .defaults(Map.of("first-join", "<gold>{player} joined for the first time!"))
            .build());
        PaperCommands commands = new PaperCommands(this, new CommandDispatcher(translations));
        commands.register(new HealCommand(commands.getMessages()));
        menus = new PaperMenus(this);
        commands.register(new MenuCommand(menus));

        gamePlatform = new PaperGamePlatform(this);
        match = gamePlatform.createGame(new GameDefinitionBuilder("java-example-round")
            .name("Java Example Round")
            .description("A small team match created from Java")
            .minPlayers(2)
            .maxPlayers(16)
            .countdown(Duration.ofSeconds(10))
            .build());
        GameInstanceJava.addTeam(match, "red", "Red", 8, "#d94a4a");
        GameInstanceJava.addTeam(match, "blue", "Blue", 8, "#4779d1");
        arena = gamePlatform.getArenas().prepare(new ArenaDefinitionBuilder("java-example-arena", "qavlen-java-example-arena")
            .waitingSpawn(new GameLocation("qavlen-java-example-arena", 0.5, 65.0, 0.5, 0.0f, 0.0f))
            .playerSpawn(new GameLocation("qavlen-java-example-arena", -3.5, 65.0, 0.5, 0.0f, 0.0f))
            .playerSpawn(new GameLocation("qavlen-java-example-arena", 3.5, 65.0, 0.5, 180.0f, 0.0f))
            .teamSpawn("red", new GameLocation("qavlen-java-example-arena", -3.5, 65.0, 0.5, 0.0f, 0.0f))
            .teamSpawn("blue", new GameLocation("qavlen-java-example-arena", 3.5, 65.0, 0.5, 180.0f, 0.0f))
            .build());
        match.listen(event -> {
            if (event instanceof GameEvent.StateChanged changed && changed.getCurrent() == GameState.STARTING) {
                match.begin();
            }
        });

        Events.listen(this, PlayerJoinEvent.class, event -> {
            Player player = event.getPlayer();
            commands.getMessages().send(player, "welcome", Placeholder.of("player", player.getName()));
            String playerId = player.getUniqueId().toString();
            boolean joined = GameInstanceJava.join(match, playerId);
            if (joined || GameInstanceJava.reconnect(match, playerId)) {
                closeQuietly(reconnectTimeouts.remove(playerId));
                String teamId = GameInstanceJava.teamOf(match, playerId);
                if (teamId == null) teamId = GameInstanceJava.assignTeamBalanced(match, playerId);
                final String assignedTeam = teamId;
                arena.whenComplete((prepared, error) -> {
                    if (error != null) {
                        getLogger().severe("Could not prepare the example arena: " + error.getMessage());
                    } else {
                        GameLocation spawn = assignedTeam == null
                            ? prepared.getDefinition().getWaitingSpawn()
                            : GameArenaJava.spawnFor(prepared, assignedTeam, 0);
                        GamePlayerDirectoryJava.teleport(gamePlatform.getPlayers(), playerId, spawn);
                    }
                });
                GamePresentationJava.scoreboard(gamePlatform.getPresentation(), playerId, "Java Example Round", List.of(
                    new GameScoreboardLine("players", "Players: " + match.getPlayers().size(), 2),
                    new GameScoreboardLine("state", "State: " + match.getState().name(), 1)));
            }
            if (!player.hasPlayedBefore()) {
                getServer().broadcast(config.getComponent("first-join", Map.of("player", player.getName())));
            }
        });
        Events.listen(this, PlayerQuitEvent.class, event -> {
            String playerId = event.getPlayer().getUniqueId().toString();
            if (GameInstanceJava.disconnect(match, playerId)) {
                reconnectTimeouts.put(playerId, GameSchedulerJava.later(
                    gamePlatform.getScheduler(), Duration.ofSeconds(30), () -> {
                        AutoCloseable timeout = reconnectTimeouts.remove(playerId);
                        if (timeout != null) {
                            GameInstanceJava.leave(match, playerId);
                            closeQuietly(timeout);
                        }
                    }));
            }
        });
    }

    @Override
    public void onDisable() {
        if (updates != null) {
            updates.close();
        }
        if (menus != null) menus.close();
        reconnectTimeouts.values().forEach(ExamplePlugin::closeQuietly);
        reconnectTimeouts.clear();
        if (gamePlatform != null) {
            gamePlatform.close();
        }
    }

    private static void closeQuietly(AutoCloseable closeable) {
        if (closeable == null) return;
        try {
            closeable.close();
        } catch (Exception exception) {
            throw new IllegalStateException("Could not cancel reconnect timeout", exception);
        }
    }
}
