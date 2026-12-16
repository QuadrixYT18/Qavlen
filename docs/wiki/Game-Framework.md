# Spiel-Framework

**Deutsch** · [English](Game-Framework-EN.md)

Das optionale Spiel-Framework beschreibt Partien unabhängig von Minecraft. Paper und Minestom stellen die jeweiligen Adapter. Wähle im Gradle-Plugin `game()` zusammen mit der Plattform. Für eigene Integrationen kannst du nur die gemeinsame API auswählen.

## Installation

Paper erhält seine API als `compileOnly`, Minestom benötigt seine Laufzeit als `implementation`. Bei manueller Installation brauchst du die gemeinsame Spiel-API und genau den passenden Adapter in derselben Version.

```kotlin
qavlen {
    platform("paper") // or "minestom"
    modules { game() }
}
```

## Eine Partie Schritt für Schritt

Die folgenden Schritte bauen eine Partie mit Arena und Teams auf. Halte den Adapter während der Laufzeit geöffnet und schließe ihn beim Herunterfahren.

### 1. Spiel definieren

`GameDefinition` legt Kennung, Spielergrenzen und Countdown fest. Java verwendet `GameDefinitionBuilder`. Standardmäßig startet der Countdown automatisch, sobald genügend Spieler beigetreten sind. Mit `autoStart = false` steuerst du ihn selbst.

```kotlin
val definition = GameDefinition(
    id = GameId("capture"),
    name = "Capture the Flag",
    minPlayers = 2,
    maxPlayers = 16,
    countdown = Duration.ofSeconds(10),
)
```

```java
GameDefinition definition = new GameDefinitionBuilder("capture")
    .name("Capture the Flag")
    .minPlayers(2)
    .maxPlayers(16)
    .countdown(Duration.ofSeconds(10))
    .build();
```

### 2. Plattform und Spiel erstellen

Erstelle `PaperGamePlatform` mit deinem Plugin oder `MinestomGamePlatform` für den Server. Erzeuge daraus die Partie. Schließe Plattform und Partie am Ende ihrer Lebensdauer.

```kotlin
val platform = PaperGamePlatform(this)
val match = platform.createGame(definition)
```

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

```kotlin
val platform = MinestomGamePlatform()
val match = platform.createGame(definition)
```

### 3. Arena vorbereiten

Eine Arena beschreibt Welt oder Instanz und die Spawnpunkte. Für einen vollständigen Reset brauchst du eine saubere Vorlage. Paper kopiert eine Offline-Welt, Minestom eine registrierte Vorlage. Auf Folia müssen Welten vor dem Start geladen sein.

Auf Paper darf die Vorlage ein Dimensionsordner von Paper 26 (mit `region`) oder ein älterer Weltordner mit `level.dat` sein. Sie liegt unter `<Welt-Container>/<Name>` oder unter `<Level>/dimensions/minecraft/<Name>`. Lässt sich die Vorlage nicht übernehmen, schlägt das Klonen mit einem Fehler fehl. Vorhandene Weltordner mit dem Namen der Arena werden beim Klonen nicht überschrieben.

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

```java
var arenaDefinition = new ArenaDefinitionBuilder("capture-map", "capture-world")
    .waitingSpawn(new GameLocation("capture-world", 0.5, 65, 0.5))
    .playerSpawn(new GameLocation("capture-world", -4.5, 65, 0.5))
    .playerSpawn(new GameLocation("capture-world", 4.5, 65, 0.5))
    .spectatorSpawn(new GameLocation("capture-world", 0.5, 70, 0.5))
    .build();
var arena = platform.getArenas().prepare(arenaDefinition).join();
```

### 4. Spieler hinzufügen

Verwende die UUID als `GamePlayerId` und rufe `join` nach dem Plattformereignis auf. Ein abgelehnter Beitritt liefert false, etwa bei voller Partie oder abgebrochenem Ereignis. Teleportiere erst nach erfolgreichem Beitritt. Java kann Zeichenketten über `GameInstanceJava.join` übergeben.

```java
String playerId = player.getUniqueId().toString();
if (GameInstanceJava.join(match, playerId)) {
    GamePlayerDirectoryJava.teleport(platform.getPlayers(), playerId, arena.spawnFor(0));
}
```

### 5. Countdown starten

Mit automatischem Start beginnt der Countdown ab der Mindestzahl. Bei manuellem Start liefert `startCountdown` einen schließbaren Abbruch-Handle. Sinkt die Spielerzahl unter das Minimum, wird ein automatischer Countdown abgebrochen.

```java
AutoCloseable countdown = GameInstanceJava.startCountdown(match,
    remaining -> getLogger().info("Starting in " + remaining.toSeconds()));
```

### 6. Runde beginnen

Nach dem Countdown wechselt die Partie von `WAITING` zu `STARTING`. Bereite die Runde vor und rufe dann `begin()` auf. Erst damit beginnt `RUNNING`.

```kotlin
match.listen { event ->
    if (event is GameEvent.StateChanged && event.current == GameState.STARTING) {
        match.begin()
    }
}
```

### 7. Teams und Punkte

Erstelle Teams vor Rundenbeginn. Mit `assignTeam` oder `assignTeamBalanced` verteilst du Spieler. Punkte, Ausscheiden und Wiederbelebung gehören zum Spielmodell. Für Scoreboard, Tablist und Titel verwende die Präsentation des Adapters oder die nativen Komponenten der Plattform.

```kotlin
match.addTeam(GameTeam(TeamId("red"), "Red", maxPlayers = 8))
match.addTeam(GameTeam(TeamId("blue"), "Blue", maxPlayers = 8))
val team = match.assignTeamBalanced(playerId)
match.addScore(playerId, 1)
```

```java
GameInstanceJava.addTeam(match, "red", "Red", 8);
GameInstanceJava.addTeam(match, "blue", "Blue", 8);
String teamId = GameInstanceJava.assignTeamBalanced(match, playerId);
GameInstanceJava.addScore(match, playerId, 1);
```

### 8. Sieger auswählen

`finishForTeam` und `finishForPlayer` prüfen das abbrechbare Endereignis und speichern das Ergebnis. `draw(reason)` beendet die Runde unentschieden. Für eigene Ergebnisse stehen `end()` und `finish(result)` bereit.

### 9. Beenden und aufräumen

Eine abgeschlossene Partie erreicht `CLOSED`. Räume temporäre Zustände in einem Listener auf. Belohnungen und dauerhafte Statistiken verwaltet deine Anwendung.

### 10. Arena zurücksetzen

`match.reset()` setzt den logischen Zustand zurück. `arena.reset()` stellt die Welt aus der Vorlage wieder her. Ohne Vorlage lassen sich geänderte Blöcke nicht rekonstruieren.

## Vollständige Beispiele

Die Paper- und Minestom-Projekte im Repository zeigen Lebenszyklus, Beitritt, Teams und Wiederverbindung in Java und Kotlin. Die Links führen zu den ausführbaren Beispielen.

| Plattform | Kotlin | Java |
| --- | --- | --- |
| Paper | [Paper Kotlin Beispiel](https://github.com/QuadrixYT18/Qavlen/tree/master/Beispiels/paper-kotlin) | [Paper Java Beispiel](https://github.com/QuadrixYT18/Qavlen/tree/master/Beispiels/paper-java) |
| Minestom | [Minestom Kotlin Beispiel](https://github.com/QuadrixYT18/Qavlen/tree/master/Beispiels/minestom-kotlin) | [Minestom Java Beispiel](https://github.com/QuadrixYT18/Qavlen/tree/master/Beispiels/minestom-java) |

## Unterschiede der Plattformen

Paper verwendet Welt- und Entity-Scheduler, Minestom seinen Server-Scheduler. Auf Folia gehören Zugriffe auf die zuständigen Regionen oder Entitäten. Die Adapter machen beliebigen eigenen Code nicht automatisch threadsicher.

| Bereich | Paper | Minestom |
| --- | --- | --- |
| Adapter | `PaperGamePlatform(plugin)` | `MinestomGamePlatform()` |
| Spieler- und Weltoperationen | Globale, regionale und Entity-Scheduler | Minestom-Server-Scheduler |
| Arena | Benannte Paper-Welt | Minestom-Instanz |
| Zurücksetzen aus Vorlage | Kopiert ein Offline-Weltverzeichnis. Dynamisches Laden und Entladen ist auf Folia nicht verfügbar | Klont eine registrierte Vorlageninstanz |
| Server-API | Von Paper bereitgestellt, als `compileOnly` deklarieren | Minestom als `implementation` hinzufügen |

## Erweiterte Funktionen

`disconnect` behält die Mitgliedschaft für eine mögliche Wiederverbindung, `reconnect` stellt sie wieder her. Deine Spielregel legt die Frist fest. `GameMapVoting` erfasst eine Stimme pro Spieler. Ressourcenpakete können mit Statusmeldungen angeboten werden. Für dauerhafte Statistiken und Belohnungen implementierst du bei Bedarf `GameProgressionProvider`.

## Java-API

Die Java-Fassaden wie `GameInstanceJava`, `GameResultJava` und `GamePresentationJava` verwenden normale Zeichenketten für IDs. Erstelle Definitionen mit `GameDefinitionBuilder` und `ArenaDefinitionBuilder`.

## Grenzen

Die API verwaltet eine Partie im laufenden Prozess. Matchmaking, serverübergreifende Koordination, Wirtschaft und dauerhafte Speicherung liegen in deiner Anwendung. Auch Zuschauer und deren Sichtbarkeit konfigurierst du über die Plattform.
