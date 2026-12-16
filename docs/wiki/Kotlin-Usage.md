# Kotlin verwenden

**Deutsch** · [English](Kotlin-Usage-EN.md)

Wende das Kotlin-JVM-Plugin im Projekt und Qavlen in den Settings an. Bei aktivierter Befehlsverarbeitung richtet Qavlen KSP automatisch ein. Die Kotlin-DSL bietet Receiver, reifizierte Helfer und `use` für Ressourcen. `placeholder` erzeugt Platzhalter, `ConfigOptions { ... }` konfiguriert Dateien. Optionale Befehlsargumente sind nullable und tragen `@Optional`. Suspend-Funktionen sind keine direkten Befehlsmethoden. Starte benötigte Coroutines aus dem Executor.

```kotlin
// settings.gradle.kts
plugins { id("io.github.quadrixyt18.qavlen") version "0.6.5" }
```

```kotlin
// build.gradle.kts
plugins {
    kotlin("jvm") version "2.4.21"
}

qavlen { platform("paper") }
```

## Befehle mit Kotlin

Lege die Klasse unter `src/main/kotlin` ab. Beim Build erzeugt der Prozessor die Befehlsbeschreibung. Die Paper-Integration registriert sie beim Start. Der Alias `hello` verwendet dieselbe Ausführung wie `greet`.

```kotlin
@Command("greet", aliases = ["hello"])
class GreetCommand {
    @Subcommand("user")
    fun user(context: CommandContext, name: String, @Optional count: Int?) {
        context.replyTranslated("greet.friendly", placeholder("name", name))
    }
}
```

Importiere `Command`, `Subcommand` und `Optional` aus `de.quadrixyt.qavlen.commands.annotations`, `CommandContext` aus `de.quadrixyt.qavlen.commands` und `placeholder` aus `de.quadrixyt.qavlen.language`. Hinterlege `greet.friendly` in deinen Sprachdateien. `/greet user Alex` lässt `count` leer. Die Sprache der Antwort wird für den Absender gewählt.

## Ressourcen und Java

Verwende `use` für selbst geöffnete Ressourcen und schließe langfristige Dienste beim Herunterfahren. Die [Java-Anleitung](Java-Usage.md) zeigt die entsprechenden Builder und Callback-Schnittstellen. Für Menüs stehen sowohl Kotlin-DSL als auch Java-Builder zur Verfügung.
