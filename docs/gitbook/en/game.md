---
icon: gamepad
---

# Game framework

The optional game framework gives **Paper and Minestom** games the same match model: games, arenas, teams, scores and rounds.

{% hint style="info" %}
`qavlen-game-api` has no Minecraft dependency. The matching adapter (`qavlen-game-paper` or `qavlen-game-minestom`) is added **automatically** by the Gradle plugin, depending on your platform.
{% endhint %}

## Installation

{% tabs %}
{% tab title="build.gradle.kts" %}
```kotlin
qavlen {
    platform("paper") // or "minestom"
    modules { game() }
}
```
{% endtab %}

{% tab title="build.gradle" %}
```groovy
qavlen {
    platform 'paper'
    modules { game() }
}
```
{% endtab %}

{% tab title="pom.xml" %}
```xml
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-game-api</artifactId>
</dependency>
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-game-paper</artifactId>
</dependency>
```

Use `qavlen-game-minestom` on Minestom.
{% endtab %}
{% endtabs %}

Paper needs its API as `compileOnly`. Minestom needs `net.minestom:minestom` as `implementation`; Qavlen does not add it.

## A match, step by step

### 1. Define the game

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val definition = GameDefinition(
    id = GameId("capture"),
    name = "Capture the Flag",
    minPlayers = 2,
    maxPlayers = 16,
    countdown = Duration.ofSeconds(10),
)
```
{% endtab %}

{% tab title="Java" %}
```java
GameDefinition definition = new GameDefinitionBuilder("capture")
    .name("Capture the Flag")
    .minPlayers(2)
    .maxPlayers(16)
    .countdown(Duration.ofSeconds(10))
    .build();
```
{% endtab %}
{% endtabs %}

`autoStart` defaults to `true`: once enough players join, the countdown starts automatically.

### 2. Create the platform and the game

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val platform = PaperGamePlatform(this)   // MinestomGamePlatform() on Minestom
val match = platform.createGame(definition)
```
{% endtab %}

{% tab title="Java" %}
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
{% endtab %}
{% endtabs %}

Keep the platform for the plugin or server lifetime and close it on shutdown.

### 3. Prepare an arena

{% tabs %}
{% tab title="Kotlin" %}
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
{% endtab %}

{% tab title="Java" %}
```java
var arenaDefinition = new ArenaDefinitionBuilder("capture-map", "capture-world")
    .waitingSpawn(new GameLocation("capture-world", 0.5, 65, 0.5))
    .playerSpawn(new GameLocation("capture-world", -4.5, 65, 0.5))
    .playerSpawn(new GameLocation("capture-world", 4.5, 65, 0.5))
    .spectatorSpawn(new GameLocation("capture-world", 0.5, 70, 0.5))
    .build();
var arena = platform.getArenas().prepare(arenaDefinition).join();
```
{% endtab %}
{% endtabs %}

Paper prepares a **world**, Minestom prepares an **instance**. On Folia, worlds must be loaded before startup.

### 4. Add players

Call `match.join(GamePlayerId(playerId))` when the platform reports a player joining. Use the player's UUID string as the ID. The call returns `false` if the game is full or not joinable.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val playerId = GamePlayerId(player.uniqueId.toString())
if (match.join(playerId)) {
    platform.players.teleport(playerId, arena.spawnFor(0))
}
```
{% endtab %}

{% tab title="Java" %}
```java
String playerId = player.getUniqueId().toString();
if (GameInstanceJava.join(match, playerId)) {
    GamePlayerDirectoryJava.teleport(platform.getPlayers(), playerId, arena.spawnFor(0));
}
```
{% endtab %}
{% endtabs %}

### 5. Countdown and round start

With `autoStart` the countdown begins at `minPlayers`. When it ends the state changes from `WAITING` to `STARTING`. Call `match.begin()` once your mode is ready; it changes `STARTING` to `RUNNING`.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
match.listen { event ->
    if (event is GameEvent.StateChanged && event.current == GameState.STARTING) {
        match.begin()
    }
}
```
{% endtab %}

{% tab title="Java" %}
```java
match.listen(event -> {
    if (event instanceof GameEvent.StateChanged changed
            && changed.getCurrent() == GameState.STARTING) {
        match.begin();
    }
});
```
{% endtab %}
{% endtabs %}

To control the countdown yourself (`autoStart = false`), start it by hand. The returned `AutoCloseable` cancels it:

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val countdown = match.startCountdown { remaining ->
    logger.info("Starting in ${remaining.seconds}s")
}
// countdown.close() cancels it
```
{% endtab %}

{% tab title="Java" %}
```java
AutoCloseable countdown = GameInstanceJava.startCountdown(match,
    remaining -> getLogger().info("Starting in " + remaining.toSeconds() + "s"));
// countdown.close() cancels it
```
{% endtab %}
{% endtabs %}

### 6. Teams and points

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
match.addTeam(GameTeam(TeamId("red"), "Red", maxPlayers = 8))
match.addTeam(GameTeam(TeamId("blue"), "Blue", maxPlayers = 8))
val team = match.assignTeamBalanced(playerId)
match.addScore(playerId, 1)
```
{% endtab %}

{% tab title="Java" %}
```java
GameInstanceJava.addTeam(match, "red", "Red", 8);
GameInstanceJava.addTeam(match, "blue", "Blue", 8);
String teamId = GameInstanceJava.assignTeamBalanced(match, playerId);
GameInstanceJava.addScore(match, playerId, 1);
```
{% endtab %}
{% endtabs %}

### 7. Winner, cleanup and reset

- `finishForTeam(teamId)` or `finishForPlayer(playerId)` records the winner and closes the match.
- A finished match reaches `CLOSED`. Close the match or platform on shutdown.
- `match.reset()` returns the logical state to `WAITING`. `arena.reset()` restores the world or instance from its template. These are two separate operations.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
match.finishForTeam(TeamId("red"))              // a team wins
match.finishForPlayer(playerId)                // or a single player wins
match.draw("Time ran out")                     // or nobody wins

match.reset()          // logical state back to WAITING
arena.reset()          // world or instance back to its template
```
{% endtab %}

{% tab title="Java" %}
```java
GameInstanceJava.finishForTeam(match, "red");      // a team wins
GameInstanceJava.finishForPlayer(match, playerId);  // or a single player wins
match.draw("Time ran out");                         // or nobody wins

match.reset();          // logical state back to WAITING
arena.reset();          // world or instance back to its template
```
{% endtab %}
{% endtabs %}
