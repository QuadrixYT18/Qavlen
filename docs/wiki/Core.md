# Core

**English** · [Deutsch am Ende der Seite](#deutsch)

`qavlen-core` is deliberately small and has no dependencies besides the Kotlin standard library.

## ResourceScope

Owns `AutoCloseable` resources and closes them once, in reverse registration order. A failure while closing one resource does not prevent the others from closing; later failures are added as suppressed exceptions.

```kotlin
val scope = ResourceScope()
val database = scope.own(Database.postgresql("localhost", 5432, "app").connect())
val scheduler = scope.own(TaskScheduler())
// on shutdown
scope.close()
```

```java
ResourceScope scope = new ResourceScope();
Database database = scope.own(Database.postgresql("localhost", 5432, "app").connect());
Duration wait = Durations.parse("1h30m");
QavlenFiles.writeAtomically(Path.of("state.json"), json);
```

Resources registered after `close()` are closed immediately.

## Standalone task scheduler

The scheduler in `qavlen-core` runs delayed and repeating tasks in plain JVM applications and bots.

```kotlin
TaskScheduler("backups", threads = 1).use { scheduler ->
    val task = scheduler.runRepeating(Duration.ZERO, Duration.ofMinutes(5)) { backup() }
    scheduler.runLater(Duration.ofSeconds(30)) { announce() }
    task.cancel()
}
```

```java
try (TaskScheduler scheduler = new TaskScheduler("backups", 1)) {
    ScheduledTask task = scheduler.runRepeating(Duration.ZERO, Duration.ofMinutes(5), this::backup);
    scheduler.runLater(Duration.ofSeconds(30), this::announce);
}
```

- `runLater`, `runRepeating` (fixed rate) and `runWithFixedDelay` return a `ScheduledTask` that can be cancelled.
- An exception in a repeating task is passed to the error handler and the task keeps running. A plain `ScheduledExecutorService` would silently stop it.
- Threads are named daemon threads; `close()` waits up to five seconds for running tasks.

Minecraft servers have their own threading rules. Use `PaperScheduler` on Paper and Folia, and Velocity's scheduler on Velocity.

## writeAtomically

`writeAtomically(path, text)` (Java: `QavlenFiles.writeAtomically`) writes to a temporary file in the same directory, flushes it to disk and moves it over the target, so readers never see a partially written file and a crash leaves either the old or the new content. The target's POSIX permissions are kept, and a symbolic link is written through instead of being replaced. If the file system does not support atomic moves, a regular replace is used.

## Durations

`Durations.parse("1h30m")` accepts compact durations with the units `w`, `d`, `h`, `m`, `s` and `ms`, separated by optional spaces, as well as ISO-8601 (`PT5M`). `Durations.format` produces the same compact form. Negative and malformed input is rejected with `IllegalArgumentException`.

## Deutsch

### Aufgabenplanung in JVM-Anwendungen

`TaskScheduler` eignet sich für eigenständige JVM-Anwendungen, etwa Bots und Hintergrunddienste. `runLater`, `runRepeating` und `runWithFixedDelay` liefern abbrechbare Tasks. Fehler in wiederholten Tasks werden an den Fehlerhandler weitergegeben; der Task läuft anschließend weiter. Die Threads sind Daemon-Threads und werden mit `close()` beendet. In Minecraft-Plugins solltest du stattdessen den Scheduler der Plattform verwenden: Paper/Folia stellt `PaperScheduler` bereit, Velocity seinen eigenen Scheduler. Die Details stehen in den jeweiligen Plattformkapiteln.


`qavlen-core` ist klein und benötigt außer der Kotlin-Standardbibliothek keine
Dependencies. `ResourceScope` verwaltet `AutoCloseable`-Ressourcen und schließt
sie in umgekehrter Registrierungsreihenfolge. Ein Fehler verhindert nicht, dass
die übrigen Ressourcen geschlossen werden. Ressourcen, die nach `close()`
registriert werden, schließt Qavlen sofort.

`QavlenFiles.writeAtomically` schreibt zunächst in eine temporäre Datei und
ersetzt das Ziel anschließend. Dadurch bleibt die Datei bei einem Absturz
entweder vollständig alt oder vollständig neu. `Durations.parse` liest kompakte
Werte wie `1h30m` und ISO-8601-Dauern; `Durations.format` erzeugt die kompakte
Schreibweise. Java- und Kotlin-Beispiele stehen oben.
