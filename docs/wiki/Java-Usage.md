# Java verwenden

**Deutsch** · [English](Java-Usage-EN.md)

Wende das Qavlen-Plugin einmal in den Settings an. Java nutzt statische Factories, Builder und funktionale Interfaces. Kotlin-Eigenschaften erscheinen als Getter. Asynchrone Methoden liefern häufig `CompletableFuture`. Schließe eigene Clients und Scheduler mit try-with-resources.

```kotlin
// settings.gradle.kts
plugins { id("io.github.quadrixyt18.qavlen") version "0.6.3" }
```

```kotlin
// build.gradle.kts
plugins {
    java
}

qavlen { platform("paper") }
```

```java
@Command(name = "greet", aliases = {"hello"})
public final class GreetCommand {
    @Subcommand(path = "user")
    public void user(CommandContext context, String name, @Optional Integer count) {
        context.replyTranslated("greet.friendly", Placeholder.of("name", name));
    }
}
```

## Projekt und Befehle

Wähle die Plattform und verwende eine öffentliche Befehlsklasse. Bei Paper entdeckt Qavlen sie beim Build. Die Klasse kann auch über `PaperCommands.register` registriert werden, wenn du den Lebenszyklus selbst verwaltest. Für den vollständigen Einstieg siehe [Paper-Schnellstart](Paper-Quickstart.md).

Der Befehlsname `greet` und der Alias `hello` führen zum selben Befehl. `/greet user Alex` lässt `count` leer, `/greet user Alex 3` übergibt den Wert 3. Optionale Zahlen verwenden in Java einen Wrapper wie `Integer`. `CommandContext` wird von Qavlen eingesetzt. Lege `greet.friendly` in deinen Sprachdateien an, beispielsweise als `Hallo {name}!`.

## Java und Kotlin zusammen verwenden

Kotlin-Eigenschaften werden in Java über Getter gelesen. `messages.getTranslations()` liefert etwa den Katalog eines `AdventureMessages`-Objekts. Kotlin-Funktionen mit `@JvmStatic` sind direkt als statische Methoden erreichbar, zum Beispiel `Placeholder.of`. Für fehlende Werte akzeptieren die Java-Überladungen die Standardwerte der Kotlin-API.

```java
try (TaskScheduler scheduler = new TaskScheduler("jobs", 1)) {
    ScheduledTask task = scheduler.runLater(Duration.ofSeconds(5), () -> System.out.println("Ready"));
    // Keep the scheduler open for as long as the task should run.
}
```

Das Beispiel zeigt die Lebensdauer der Ressource. Beim Verlassen des Blocks beendet `close()` den Scheduler. Halte ihn in einer laufenden Anwendung bis zum Herunterfahren offen. Weitere Beispiele für Ressourcen und Zeitangaben stehen unter [Core](Core.md).
