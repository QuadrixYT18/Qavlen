# Game Framework

**English** · [Deutsch am Ende der Seite](#deutsch)

The optional Game Framework gives Paper and Minestom games the same match model. `qavlen-game-api` has no Minecraft dependency. `qavlen-game-paper` and `qavlen-game-minestom` provide the platform operations. A simple match needs only a definition, a platform adapter and an arena.

## Install

With the Gradle plugin:

```kotlin
qavlen {
    platform("paper") // or "minestom"
    modules { game() }
}
```

Paper also needs its API as `compileOnly`. Minestom needs `net.minestom:minestom` as `implementation`; the Qavlen plugin does not add it. For manual installation, add `qavlen-game-api` and one adapter using the same version from a JitPack tag that contains these modules. Confirm that tag exists before resolving the dependencies. See [Installation](Installation.md).

## A match, step by step

### 1. Define the game

Kotlin can use the typed model directly:

```kotlin
val definition = GameDefinition(
    id = GameId("capture"),
    name = "Capture the Flag",
    minPlayers = 2,
    maxPlayers = 16,
    countdown = Duration.ofSeconds(10),
)
```

Java uses `GameDefinitionBuilder` so it does not have to construct a Kotlin value class:

```java
GameDefinition definition = new GameDefinitionBuilder("capture")
    .name("Capture the Flag")
    .minPlayers(2)
    .maxPlayers(16)
    .countdown(Duration.ofSeconds(10))
    .build();
```

`autoStart` defaults to `true`. Once enough players join, the configured countdown starts automatically. Set `autoStart = false` if your mode controls when the countdown starts.

### 2. Create the platform and game

Paper plugin:

```kotlin
val platform = PaperGamePlatform(this)
val match = platform.createGame(definition)
```

Java uses the same adapters and can observe the shared lifecycle through the
Java facade. This example shows the Paper setup; use `MinestomGamePlatform`
for Minestom:

```java
var platform = new PaperGamePlatform(this);
var match = platform.createGame(definition);
var events = match.listen(event -> {
    if (event instanceof GameEvent.StateChanged changed
            && changed.getCurrent() == GameState.STARTING) {
        match.begin();
    }
});
```

Minestom server:

```kotlin
val platform = MinestomGamePlatform()
val match = platform.createGame(definition)
```

Keep the platform for the plugin or server lifetime, then close it during shutdown.

### 3. Prepare an arena

```kotlin
val arenaDefinition = ArenaDefinition(
    id = "capture-map",
    world = "capture-world",
    waitingSpawn = GameLocation("capture-world", 0.5, 65.0, 0.5),
    playerSpawns = listOf(
        GameLocation("capture-world", -4.5, 65.0, 0.5),
        GameLocation("capture-world", 4.5, 65.0, 0.5),
    ),
    spectatorSpawn = GameLocation("capture-world", 0.5, 70.0, 0.5),
)
val arena = platform.arenas.prepare(arenaDefinition).join()
```

Java builds the same model with `ArenaDefinitionBuilder` and uses the returned
`CompletableFuture` to prepare it:

```java
var arenaDefinition = new ArenaDefinitionBuilder("capture-map", "capture-world")
    .waitingSpawn(new GameLocation("capture-world", 0.5, 65, 0.5))
    .playerSpawn(new GameLocation("capture-world", -4.5, 65, 0.5))
    .playerSpawn(new GameLocation("capture-world", 4.5, 65, 0.5))
    .spectatorSpawn(new GameLocation("capture-world", 0.5, 70, 0.5))
    .build();
var arena = platform.getArenas().prepare(arenaDefinition).join();
```

Paper prepares a world; Minestom prepares an instance. Register an appropriate clean template if the arena must be reset between rounds. On Folia, worlds must be loaded before startup and dynamic world creation or removal is unavailable. See the [Paper and Folia limits](#platform-differences).

### 4. Add players

Call `match.join(GamePlayerId(playerId))` after the platform reports a player joining. Use the player's UUID string as the ID on Minecraft platforms. The join returns `false` if the game is full, not waiting, already contains that player, or an event listener cancels the join.

The Java facade `GameInstanceJava.join(match, playerId)` accepts a regular string. The full Paper and Minestom Java examples show platform event registration and teleporting players to the selected spawn.

For example, after a Paper player join event, add the UUID and teleport only
when the match accepts them:

```java
String playerId = player.getUniqueId().toString();
if (GameInstanceJava.join(match, playerId)) {
    GamePlayerDirectoryJava.teleport(platform.getPlayers(), playerId, arena.spawnFor(0));
}
```

### 5. Start the countdown

With `autoStart = true`, the match starts a countdown when `minPlayers` is reached. To manage it manually, use `match.startCountdown { remaining -> ... }` after enough players have joined. The returned `AutoCloseable` cancels that countdown. A player leaving below the minimum also cancels an automatic countdown.

When `autoStart` is disabled, Java can start the countdown explicitly. The facade accepts a `Consumer<Duration>`:

```java
AutoCloseable countdown = GameInstanceJava.startCountdown(match,
    remaining -> getLogger().info("Starting in " + remaining.toSeconds()));
```

### 6. Start the round

When the countdown expires, the state changes from `WAITING` to `STARTING`. Listen for that state and call `match.begin()` after the mode has finished preparing its round:

```kotlin
match.listen { event ->
    if (event is GameEvent.StateChanged && event.current == GameState.STARTING) {
        match.begin()
    }
}
```

`begin()` changes `STARTING` to `RUNNING`. It returns `false` if the match is in another state.

### 7. Teams and points

Create teams before play starts and assign players with `assignTeam` or `assignTeamBalanced`:

```kotlin
match.addTeam(GameTeam(TeamId("red"), "Red", maxPlayers = 8))
match.addTeam(GameTeam(TeamId("blue"), "Blue", maxPlayers = 8))
val team = match.assignTeamBalanced(playerId)
match.addScore(playerId, 1)
```

Team capacity, locks, player score, elimination and respawn are part of the shared match model. Platform scoreboards and team presentation are separate services on `GamePlatform`. `GamePresentation` currently accepts plain `String` values for titles, action bars, boss bars, tablist and scoreboards. Resolve each key with `Translations.format(playerLocale, key, placeholders)` before calling it to show per-player language. These methods wrap the string as literal text; MiniMessage tags and rich Components are not supported through this shared game presentation API. Use the native Paper/Minestom component APIs when the output needs formatting. For example, build the title and each `GameScoreboardLine.text` separately using the locale of that player before calling `presentation.scoreboard(...)`.

Java can create teams and update score without constructing Kotlin inline ID
types:

```java
GameInstanceJava.addTeam(match, "red", "Red", 8);
GameInstanceJava.addTeam(match, "blue", "Blue", 8);
String teamId = GameInstanceJava.assignTeamBalanced(match, playerId);
GameInstanceJava.addScore(match, playerId, 1);
```

### 8. Choose a winner

Use `finishForTeam(teamId)` or `finishForPlayer(playerId)` to record a winner and close the match. These methods run the cancellable end event before saving the result. `draw(reason)` records a draw. A custom `GameResult` can be passed to `end()` and `finish(result)` when the mode needs explicit winner validation.

### 9. Finish and clean up

A completed match reaches `CLOSED`. Close the match or platform during shutdown. Use a listener to clear temporary mode state or distribute rewards through your own service.

### 10. Reset the arena

After the match closes, `match.reset()` returns its logical state to `WAITING`. `arena.reset()` restores the world or instance from its registered template. These are separate operations. Without a clean template, arena reset cannot restore changed blocks or map state. Paper copies an offline world directory; Minestom copies a registered template instance.

## Complete examples

Start with the complete runnable code for your platform and language:

| Platform | Kotlin | Java |
| --- | --- | --- |
| Paper | [Paper Kotlin example](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/paper-kotlin) | [Paper Java example](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/paper-java) |
| Minestom | [Minestom Kotlin example](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/minestom-kotlin) | [Minestom Java example](https://github.com/QuadrixYT18/Qavlen/tree/master/examples/minestom-java) |

These examples include platform lifecycle wiring, team setup, arena preparation, player joins, reconnect handling and presentation. The examples compile in CI. Extensive live Minecraft server runtime tests were not performed for this release.

## Platform differences

| Concern | Paper | Minestom |
| --- | --- | --- |
| Adapter | `PaperGamePlatform(plugin)` | `MinestomGamePlatform()` |
| Player and world work | Paper global, region and entity schedulers | Minestom server scheduler |
| Arena | Named Paper world | Minestom instance |
| Template reset | Copies an offline world directory; not available as dynamic loading/unloading on Folia | Clones a registered template instance |
| Server API | Provided by Paper; declare as `compileOnly` | Add Minestom as `implementation` |

Use the platform's scheduler for entity and world changes. On Folia, synchronous calls must run on the owning entity or region thread. The adapter does not make unrelated plugin code Folia-safe.

## Advanced features

- **Reconnect:** `disconnect(playerId)` retains match membership; `reconnect(playerId)` restores it. Your mode chooses the grace period and schedules `leave` after expiry.
- **Spectators:** use the configured spectator spawn and platform player APIs to set spectator mode, visibility and presentation. Game logic does not automatically add late joiners as spectators.
- **Map voting:** `GameMapVoting` stores one map vote per player and returns the winning map ID. Your mode decides when voting opens and allocates the selected arena.
- **Resource packs:** `GameResourcePack` describes an HTTP(S) pack, hash and prompt. Platform status callbacks report the client's response; the mode chooses whether refusal blocks play.
- **Scheduling:** use the game scheduler for countdowns and platform scheduler for server operations. Paper/Folia and Minestom have different thread ownership rules.
- **Rewards and statistics:** `GameProgressionProvider` is an optional integration boundary. Qavlen does not include an economy, database, reward policy or persistent statistics implementation.

## Java API

Kotlin model properties stay typed with `GameId`, `TeamId` and `GamePlayerId`. Java-facing helpers such as `GameInstanceJava`, `GameResultJava`, `GameEventJava`, `GameRegistryJava`, `GameArenaJava`, `GamePlayerDirectoryJava` and `GamePresentationJava` accept ordinary string IDs where value-class mangling would otherwise make a method awkward to call. Use `GameDefinitionBuilder` and `ArenaDefinitionBuilder` when creating definitions from Java.

## Limits

The shared API handles one in-process game instance. It does not provide matchmaking, a multi-server coordinator, a module loader, an economy, a persistence backend or automatic spectator policy. Statistics and rewards need an application-owned `GameProgressionProvider`.

## Deutsch

Das Game-Framework stellt eine plattformneutrale Match- und Arena-API bereit. Die gemeinsame `GamePresentation` akzeptiert für Titel, Actionbar, Bossbar, Tablist und Scoreboard derzeit einfache `String`-Werte. Übersetze sie vor dem Aufruf je Spieler mit `Translations.format(locale, key, placeholders)`. Die Ausgabe wird als Klartext behandelt; MiniMessage-Tags und formatierte Components unterstützt diese gemeinsame API nicht. Erzeuge Titel und jede `GameScoreboardLine.text` für den jeweiligen Spieler mit dessen Locale, bevor du `presentation.scoreboard(...)` aufrufst. Für formatierten Rich Text musst du derzeit die nativen Paper- oder Minestom-Component-APIs verwenden. Wähle im Gradle-Plugin `game()` sowie den passenden Adapter `gamePaper()` oder `gameMinestom()`. Der Ablauf ist: Spielregeln definieren, Arena bereitstellen, Spieler hinzufügen, Countdown starten, Runde ausführen und beim Ende aufräumen. Teams, Punkte, Siegerermittlung und Reset sind Teil des Beispiels. Die Adapter unterscheiden sich bei Spieler- und Weltzugriff; gemeinsame Spiellogik bleibt in der API. Das Framework verwaltet keine Serverinstanzen und ersetzt keine persistente Datenbank.
