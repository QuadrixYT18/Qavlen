# Game Framework

Qavlen's game modules are optional. `qavlen-game-api` has no Paper or Minestom dependency. Add `qavlen-game-paper` or `qavlen-game-minestom` only when using that platform.

```kotlin
repositories {
    mavenCentral()
    maven("https://jitpack.io")
}

dependencies {
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-game-api:VERSION")
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-game-minestom:VERSION") // or qavlen-game-paper
}
```

## Shared match logic

`GameDefinition` sets a stable game id, player limits, display metadata and the automatic start countdown. Kotlin callers can use `gameDefinition { ... }`, and Java callers can use `GameDefinitionBuilder`. With `autoStart = true`, joining the minimum player count starts the configured countdown; when it completes the match moves to `STARTING`. Set `countdown = Duration.ZERO` for immediate start, or `autoStart = false` to manage the start yourself. A `GameInstance` tracks membership, teams, eliminations, lifecycle state, results, events and countdown subscriptions:

```kotlin
val platform = MinestomGamePlatform() // use PaperGamePlatform(plugin) on Paper
val game = platform.createGame(definition)
game.listen { event -> logger.info("Game event: $event") }
game.join(playerId)
game.start() // only needed when autoStart = false
game.begin() // STARTING -> RUNNING
game.end() // RUNNING -> ENDING
game.finish(GameResult(definition.id, winners = setOf(playerId)))
```

The model-level `arenaDefinition { ... }` builder creates a validated arena layout without platform types; Java callers can use `ArenaDefinitionBuilder`. `GameArenaManager` prepares a world or allocates an isolated instance by name. Team spawn locations are remapped when the arena is cloned. A complete map reset needs a template: Paper copies an offline world directory, while Minestom clones a registered template instance. An arena without a template can still be closed, but reset reports that no clean map source is available. `finishForPlayer` and `finishForTeam` run the cancellable end event before recording a result.

Disconnect handling retains a player's match membership through `disconnect` and `reconnect`; the game mode chooses its grace period and schedules permanent removal with `leave`. The Paper and Minestom examples use 30 seconds.

Java callers can use `GameInstanceJava`, `GameRegistryJava`, `GameResultJava`, `GameEventJava`, `GameProgressionJava`, `GamePlayerDirectoryJava`, `GamePlayerVisibilityJava`, `GamePresentationJava`, `GameSchedulerJava`, and `GameArenaJava` where Kotlin inline identifiers would otherwise require a mangled JVM method name. These helpers take player, team, and game IDs as ordinary strings; Java can also use the `GameDefinitionBuilder` and `ArenaDefinitionBuilder` constructors.

Valid lifecycle transitions are `WAITING -> STARTING -> RUNNING -> ENDING -> CLOSED`; call `end()` and then `finish(result)` to complete a match. A closed instance can be reset to `WAITING`. Closing an instance cancels its countdowns and clears event listeners.

## Platform services

`GamePlatform` provides player lookup and controls, flight and spectator visibility, main game-thread scheduling, world and instance access, resource-pack delivery and status subscriptions, and titles, action bars, sounds, boss bars, tab-list and scoreboards. `GameLocation`, `GameItem` and `GameResourcePack` keep shared game code free of server API types. A game instance tracks team membership, eliminations and per-player scores and emits typed events for those changes. Arena definitions provide waiting, player and spectator spawns with optional bounds and a platform-specific template name. The adapters can prepare and allocate individual worlds or instances.

The Paper adapter uses Paper's global, region and entity schedulers through Qavlen's shared `PaperScheduler`. Player changes run on the player's entity scheduler, block operations run on the owning region, and global world settings run on the global scheduler. The Minestom adapter uses its server scheduler; Minestom has no Folia-style region or entity scheduler, so all four scheduling methods use that server scheduler. `PaperGames.factory(plugin)` and `MinestomGames.factory(server)` create one tracked platform per factory and release its games and arenas when the factory is closed.

On Folia, worlds must be loaded before the server starts. `createWorld` can only return an already loaded world; it fails with an explanation if the requested world is absent. `removeWorld` returns `false` because runtime world unloading is not supported by this adapter. This means dynamic arena allocation works only when its named world was preloaded. The adapter does not clone map templates. World-wide entity enumeration is rejected on Folia because it would cross region ownership; use region-scoped entity work through `executeAt`/`laterAt` instead. For calls made outside a known owner thread, prefer the `*Async` player, world, and entity methods. Synchronous entity and block methods require the caller to already be on the owning entity or region thread.

Paper and Folia use the same `plugin.yml` entry, `folia-supported: true`, only for plugins whose own event listeners and other server API calls also meet Folia's threading rules. The framework cannot make unrelated plugin code Folia-safe automatically. Minestom adapter tests start a real Minestom server; Paper adapter tests cover the adapter lifecycle with a test plugin proxy, and the Java scheduler facade is compile- and signature-tested. A live Folia server is not available in the automated test environment, so no live Folia startup or operation test has been completed.

For Paper, templates are copied from offline world directories, then loaded as separate named worlds. Folia cannot load or unload worlds dynamically, so arena worlds must be preloaded; runtime template copying and resets are rejected. Minestom templates are registered template instances: loaded chunks are copied into an allocated instance and can be restored by discarding changed chunks and loading clean copies again. Minestom currently returns `false` for generic game-rule changes because its instance API does not expose a compatible generic rule setter.

## Current scope

`GameProgressionProvider` is an optional boundary for external statistics and reward storage. `GameProgression` connects it to a match completion event; provider implementations own persistence, idempotency and reward policy. The framework does not bundle a database, economy, matchmaking queue or cross-server Redis coordination.
