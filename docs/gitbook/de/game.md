---
icon: gamepad
---

# Game-Framework

Das optionale Game-Framework gibt **Paper- und Minestom**-Spielen dasselbe Match-Modell: Spiele, Arenen, Teams, Punkte und Runden.

{% hint style="info" %}
`qavlen-game-api` hat keine Minecraft-Abhängigkeit. Den passenden Adapter (`qavlen-game-paper` oder `qavlen-game-minestom`) fügt das Gradle-Plugin je nach Plattform **automatisch** hinzu.
{% endhint %}

## Installation

{% tabs %}
{% tab title="build.gradle.kts" %}
```kotlin
qavlen {
    platform("paper") // oder "minestom"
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

Auf Minestom nimmst du `qavlen-game-minestom`.
{% endtab %}
{% endtabs %}

Paper braucht seine API als `compileOnly`. Minestom braucht `net.minestom:minestom` als `implementation`. Qavlen fügt es nicht hinzu.

## Ein Match, Schritt für Schritt

### 1. Das Spiel definieren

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

`autoStart` ist standardmäßig `true`: Sobald genug Spieler beigetreten sind, startet der Countdown automatisch.

### 2. Plattform und Spiel erzeugen

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val platform = PaperGamePlatform(this)   // MinestomGamePlatform() auf Minestom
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

Behalte die Plattform für die Plugin- oder Server-Laufzeit und schließe sie beim Herunterfahren.

### 3. Eine Arena vorbereiten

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

Paper bereitet eine **Welt** vor, Minestom eine **Instanz**. Auf Folia müssen Welten vor dem Start geladen sein.

### 4. Spieler hinzufügen

Rufe `match.join(GamePlayerId(playerId))` auf, wenn die Plattform einen Spielerbeitritt meldet. Nutze den UUID-String des Spielers als ID. Der Aufruf liefert `false`, wenn das Spiel voll oder nicht beitretbar ist.

```java
String playerId = player.getUniqueId().toString();
if (GameInstanceJava.join(match, playerId)) {
    GamePlayerDirectoryJava.teleport(platform.getPlayers(), playerId, arena.spawnFor(0));
}
```

### 5. Countdown und Rundenstart

Mit `autoStart` beginnt der Countdown bei `minPlayers`. Wenn er endet, wechselt der Zustand von `WAITING` zu `STARTING`. Rufe `match.begin()` auf, sobald dein Modus bereit ist. Es wechselt von `STARTING` zu `RUNNING`.

```kotlin
match.listen { event ->
    if (event is GameEvent.StateChanged && event.current == GameState.STARTING) {
        match.begin()
    }
}
```

### 6. Teams und Punkte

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

### 7. Sieger, Aufräumen und Zurücksetzen

- `finishForTeam(teamId)` oder `finishForPlayer(playerId)` hält den Sieger fest und schließt das Match.
- Ein beendetes Match erreicht `CLOSED`. Schließe Match oder Plattform beim Herunterfahren.
- `match.reset()` setzt den logischen Zustand auf `WAITING` zurück. `arena.reset()` stellt Welt oder Instanz aus ihrer Vorlage wieder her. Das sind zwei getrennte Vorgänge.
