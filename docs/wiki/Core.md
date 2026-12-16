# Grundfunktionen

**Deutsch** · [English](Core-EN.md)

`qavlen-core` enthält Hilfen für Ressourcen, Dienste, Dateien, Zeitangaben und Aufgaben. Die Bibliothek benötigt keine Minecraft- oder Datenbank-API. Wähle im Gradle-Plugin `modules { core() }`. Bei manueller Installation verwende `qavlen-core` aus der BOM.

## Ressourcen schließen

`ResourceScope` besitzt die mit `own` registrierten Ressourcen. `close()` schließt sie in umgekehrter Reihenfolge. Schlägt das Schließen einer Ressource fehl, werden die übrigen trotzdem geschlossen. Weitere Fehler werden als unterdrückte Ausnahmen angehängt. Eine nach dem Schließen registrierte Ressource wird sofort geschlossen.

```kotlin
import de.quadrixyt.qavlen.core.ResourceScope
import de.quadrixyt.qavlen.scheduler.TaskScheduler

ResourceScope().use { scope ->
    val scheduler = scope.own(TaskScheduler("backups", 1))
    // Verwende scheduler während der Lebensdauer des Scopes.
}
```

```java
try (ResourceScope scope = new ResourceScope()) {
    TaskScheduler scheduler = scope.own(new TaskScheduler("backups", 1));
}
```

In einem Server-Plugin behältst du den Scope über die Plugin-Lebensdauer und schließt ihn beim Deaktivieren. Registriere dieselbe Ressource nur einmal.

## Dienste und Abhängigkeiten

`Services` verwaltet typisierte Instanzen und erzeugt registrierte Singletons bei der ersten Verwendung. `instance` übergibt eine extern verwaltete Instanz. `singleton` nutzt einen öffentlichen Konstruktor, `factory` eine eigene Erzeugungsfunktion. Von der Fabrik erzeugte `AutoCloseable`-Dienste werden beim Schließen des Containers geschlossen.

```kotlin
import de.quadrixyt.qavlen.core.Services

class ClockService
class GreetingService(val clock: ClockService)

Services().use { services ->
    services.singleton(ClockService::class.java)
    services.singleton(GreetingService::class.java)
    val greeting = services.get(GreetingService::class.java)
}
```

```java
try (Services services = new Services()) {
    services.singleton(ClockService.class);
    services.singleton(GreetingService.class);
    GreetingService greeting = services.get(GreetingService.class);
}
```

Jede Konstruktorabhängigkeit braucht genau eine passende Bindung. Zyklen und mehrdeutige Konstruktoren werden gemeldet. Auf unterstützten Plattformen kann Qavlen `@Service`-Klassen beim Build entdecken. Siehe [Dienste und Erkennung](Services-and-Discovery.md).

## Aufgaben in JVM-Anwendungen

`TaskScheduler` eignet sich für eigenständige Anwendungen und Bots. `runLater` führt eine Aufgabe verzögert aus. `runRepeating` plant nach fester Rate, `runWithFixedDelay` wartet nach Ende eines Durchlaufs. Beide wiederholen sich ohne überlappende Ausführung derselben Aufgabe. `cancel()` verhindert weitere Durchläufe. Bei einer Ausnahme ruft der Scheduler den Fehlerhandler auf.

```kotlin
import de.quadrixyt.qavlen.scheduler.TaskScheduler
import java.time.Duration

TaskScheduler("jobs", 1).use { scheduler ->
    val task = scheduler.runRepeating(Duration.ZERO, Duration.ofMinutes(5)) {
        println("Sicherung starten")
    }
    scheduler.runLater(Duration.ofSeconds(30)) { println("Bereit") }
    val result = scheduler.submit { 42 }
    println(result.join())
    task.cancel()
}
```

```java
try (TaskScheduler scheduler = new TaskScheduler("jobs", 1)) {
    ScheduledTask task = scheduler.runRepeating(
        Duration.ZERO, Duration.ofMinutes(5), () -> System.out.println("Sicherung starten"));
    CompletableFuture<Integer> result = scheduler.submit(() -> 42);
    System.out.println(result.join());
    task.cancel();
}
```

Die Threads sind benannte Daemon-Threads. `close()` wartet standardmäßig bis zu fünf Sekunden auf das Ende. Auf Paper und Folia verwende für Serverobjekte [PaperScheduler](Paper.md), bei Velocity den Proxy-Scheduler.

## Dateien

`writeAtomically` schreibt in eine temporäre Datei im Zielverzeichnis und ersetzt anschließend das Ziel. POSIX-Rechte bleiben erhalten. Symbolische Links werden zum Ziel verfolgt. Falls das Dateisystem keine atomare Verschiebung unterstützt, erfolgt ein normaler Austausch.

```kotlin
import de.quadrixyt.qavlen.core.backupFile
import de.quadrixyt.qavlen.core.createIfMissing
import de.quadrixyt.qavlen.core.writeAtomically
import java.nio.file.Path

val path = Path.of("data", "state.json")
createIfMissing(path, "{}")
val backup = backupFile(path, "before-save")
writeAtomically(path, """{"ready":true}""")
```

```java
Path path = Path.of("data", "state.json");
QavlenFiles.createIfMissing(path, "{}");
Path backup = QavlenFiles.backupFile(path, "before-save");
QavlenFiles.writeAtomically(path, "{\"ready\":true}");
```

`createIfMissing` liefert false, wenn die Datei bereits existiert. `backupFile` erstellt eine neue Sicherung mit Zeitstempel. `readBundledResource(path, classLoader)` liest eine Ressource gleichen Dateinamens aus dem Klassenpfad und liefert null, wenn sie fehlt.

## Zeitangaben

`Durations.parse` liest kompakte Angaben mit `w`, `d`, `h`, `m`, `s` und `ms` sowie ISO-8601 wie `PT5M`. `format` erzeugt die kompakte Darstellung. Negative oder ungültige Werte werden abgelehnt.

```kotlin
val duration = Durations.parse("1h30m")
val text = Durations.format(duration)
```

```java
Duration duration = Durations.parse("1h30m");
String text = Durations.format(duration);
```
