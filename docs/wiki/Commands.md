# Befehle

**Deutsch** · [English](Commands-EN.md)

Definiere Befehle einmal für Paper, Velocity, JDA oder eine eigenständige JVM-Anwendung. Die Adapter übernehmen die Registrierung auf der Plattform. Der `CommandDispatcher` führt auch bei nativen Befehlen Berechtigungsprüfungen, Cooldowns und übersetzte Fehlermeldungen aus.

## Annotationen für feste Befehle

Annotiere die Klasse mit `@Command` und die ausführenden Methoden mit `@Execute` oder `@Subcommand`. Aliase und Beschreibung stehen an der jeweiligen Annotation. `CommandContext` und `CommandSource` werden automatisch eingesetzt, alle anderen Parameter werden als Argumente ausgewertet. Standardmäßig wird aus `playerName` der Name `player-name`. Mit `@Arg` legst du Namen und Beschreibung selbst fest. `@Optional` erlaubt fehlende Werte, `@Greedy` liest den Rest der Eingabe. `@Range` und `@Length` prüfen Zahlen und Textlängen. `@Sender` liefert den typisierten Absender.

```kotlin
@Command("ping")
class PingCommand {
    @Execute
    fun ping(context: CommandContext) = context.reply("Pong!")
}
```

```java
@Command(name = "ping")
public final class PingCommand {
    @Execute
    public void ping(CommandContext context) {
        context.reply("Pong!");
    }
}
```

| Annotation | Ziel | Bedeutung |
| --- | --- | --- |
| `@Command(name, aliases, description)` | Klasse | Wurzelbefehl. |
| `@Execute` | Methode | Läuft beim Aufruf ohne Unterbefehl. |
| `@Subcommand(path, aliases, description)` | Methode | Ergänzt einen Unterbefehl. `admin reset` erzeugt verschachtelte Knoten. |
| `@Permission(value)` | Klasse oder Methode | Prüft eine Berechtigung. Klassenberechtigungen gelten auch für Unterbefehle. |
| `@Require(Condition::class)` | Klasse oder Methode | Prüft eine eigene Bedingung. |
| `@Cooldown(seconds)` | Methode | Setzt einen Cooldown pro Absender. |
| `@Arg(name, description)` | Parameter | Setzt Namen oder Beschreibung des Arguments. |
| `@Optional` | Parameter | Markiert ein optionales Argument. Java verwendet einen Wrapper-Typ. |
| `@Greedy` | Parameter | Liest den Rest der Eingabe als letzten String. |
| `@Range(min, max)` | Parameter | Begrenzt einen Zahlenwert. |
| `@Length(min, max)` | Parameter | Begrenzt die Textlänge. |
| `@Sender` | Parameter | Setzt einen typisierten Absender ein. |

## Automatische Erkennung

Wähle die Plattform im Gradle-Plugin. Für Paper, Velocity und JDA richtet Qavlen die Verarbeitung automatisch ein. Kotlin verwendet KSP, Java den javac-Prozessor. Der Prozessor erzeugt Deskriptoren beim Kompilieren und prüft unter anderem doppelte Pfade, ungültige Aliase und Argumenttypen. Bei einer vorhandenen Paper-Hauptklasse auf Basis von `JavaPlugin` kannst du einmal `PaperCommands.discover(this)` aufrufen. `QavlenPaperPlugin` übernimmt das selbst.

Die generierten Deskriptoren rufen die Methoden direkt auf. Für die Erkennung ist deshalb kein Durchsuchen des Classpaths beim Serverstart nötig. In einem eigenständigen Projekt kannst du die Verarbeitung mit `processors { commands() }` aktivieren. Für Java steht auch `commandsJavac()` zur Verfügung.

```kotlin
class ExamplePlugin : QavlenPaperPlugin()

@Command("hello", aliases = ["hi"])
class HelloCommand {
    @Execute
    fun hello(source: CommandSource) {
        source.sendMessage("Hello!")
    }
}
```

```kotlin
qavlen {
    platform("paper", "26.3")
    paper { mainClass.set("de.example.ExamplePlugin") }
}
```

```java
@Command(name = "hello", aliases = {"hi"})
public final class HelloCommand {
    @Execute
    public void hello(CommandSource source) {
        source.sendMessage("Hello!");
    }
}
```

## Programmgesteuerte Befehle

Für dynamische Befehle kannst du einen `CommandDefinition`-Builder oder die Kotlin-DSL verwenden. Eine Ebene enthält entweder Unterbefehle oder Argumente. Pflichtargumente stehen vor optionalen Argumenten, und nur das letzte Textargument darf den Rest übernehmen. Beschreibungen dürfen Übersetzungsschlüssel sein.

Ein Schlüssel in `.description("coins.description")` oder in `@Command`, `@Subcommand` und `@Arg` wird von der Übersetzungssuche berücksichtigt. `dispatcher.help(source)` löst die Beschreibung für den jeweiligen Absender auf. JDA kann Sprachvarianten in den Discord-Metadaten veröffentlichen. Paper und Velocity registrieren eine gemeinsame Beschreibung in der Standardsprache. Hilfe und Antworten bleiben für den Absender übersetzt.

```kotlin
val coins = command("coins") { root ->
    root.aliases("money").description("coins.description")
    root.subcommand("give") { give ->
        give.permission("coins.admin")
            .cooldown(Duration.ofSeconds(5))
            .argument("target", ArgumentTypes.word())
            .argument("amount", ArgumentTypes.integer(1, 1000))
            .optionalArgument("reason", ArgumentTypes.greedyString())
            .executes { context ->
                val amount = context.argument<Int>("amount")
                context.replyTranslated("coins.given", placeholder("amount", amount))
            }
    }
}
dispatcher.register(coins)
```

```java
CommandDefinition coins = CommandDefinition.builder("coins")
    .subcommand("give", give -> give
        .permission("coins.admin")
        .argument("amount", ArgumentTypes.integer(1, 1000))
        .executes(context -> context.reply("Gave " + context.argument("amount", Integer.class))))
    .build();
```

## Argumenttypen

Die Standardtypen umfassen Text, Ganzzahlen, Dezimalzahlen, Wahrheitswerte, UUID, Dauer und Enums. Paper ergänzt Spieler und Welten, Velocity Spieler und Server, JDA Discord-Benutzer, Mitglieder, Rollen, Kanäle und Anhänge. Registriere eigene `ArgumentType<T>` über `dispatcher.argumentTypes`, damit sie auch in annotierten Befehlen verfügbar sind.

| Typ | Factory | Native Zuordnung |
| --- | --- | --- |
| `String` | `word()`, `greedyString()` | Brigadier-Text / Discord-Text |
| `Int`, `Long`, `Double` | `integer(min, max)`, `longNumber(...)`, `decimal(...)` | Brigadier-Zahlen / Discord-Zahlen mit Grenzen |
| `Boolean` | `bool()` | Brigadier-Bool / Discord-Boolean |
| Enums | `enumeration(Class)` | Vorschläge / Discord-Auswahl |
| `UUID`, `Duration` | `uuid()`, `duration()` | Text mit Validierung |
| `Player`, `World` | Von `PaperCommands` registriert | Paper-Selektor und Weltargumente |
| `Player`, `RegisteredServer` | Von `VelocityCommands` registriert | Text mit Vorschlägen |
| `User`, `Member`, `Role`, `GuildChannel`, `Message.Attachment` | Von `JdaCommands` registriert | Discord-Entitätsoptionen |

## Bedingungen

`@Permission` prüft Berechtigungen, `@Require` ergänzt eigene Bedingungen. Bedingungen auf der Klasse gelten auch für Unterbefehle. Eine Bedingung kann mit `CommandException` einen übersetzten Ablehnungsgrund senden.

Eigene Bedingungen werden bei jedem Aufruf geprüft. Wenn ein Befehl Unterbefehle besitzt, platziere gemeinsame Berechtigungen und Bedingungen an der Klasse. Dadurch gelten sie auch für die Unterbefehle.

```kotlin
command("arena") { root ->
    root.condition { source ->
        if (!source.hasPermission("arena.join")) throw CommandException("arena.no-permission")
    }
    root.subcommand("join") { node ->
        node.executes { context -> context.reply("Joined the arena") }
    }
}
```

```java
CommandDefinition.builder("arena")
    .condition(source -> {
        if (!source.hasPermission("arena.join")) throw new CommandException("arena.no-permission");
    })
    .subcommand("join", join -> join.executes(context -> context.reply("Joined the arena")))
    .build();
```

## Validierung

Nutze die Grenzen der Argumenttypen oder `@Range` und `@Length`. Paper und Velocity geben Grenzen soweit möglich an Brigadier weiter, JDA an die Discord-Optionen. Der Prozessor meldet unzulässige Kombinationen beim Build, etwa primitive optionale Java-Parameter oder generische Listen als Argumente. Berechtigungen für eine ganze Befehlsgruppe gehören an die Klasse.

Auch ungültige Namen und Aliase, doppelte Unterbefehlspfade, nicht öffentliche oder statische Methoden sowie suspendierende und Erweiterungsfunktionen werden bei der Verarbeitung abgelehnt. Bei fehlerhafter Eingabe nennt die übersetzte Meldung das betroffene Argument.

## Hilfe

`dispatcher.help(source)` liefert nur nutzbare Befehle mit Beschreibung in der Sprache des Absenders. `dispatcher.sendHelp(source)` sendet sie direkt. Innerhalb eines Executors zeigt `context.sendHelp()` die Hilfe des aktuellen Befehls.

```kotlin
root.subcommand("help") { it.executes(CommandContext::sendHelp) }
```

## Ausführung

Der Dispatcher prüft alle Knoten des Pfads und anschließend den Cooldown. `CommandException` liefert eine erwartete übersetzte Meldung. Unerwartete Fehler gehen an `dispatcher.errorHandler`. Cooldowns gelten pro Absender-ID und Pfad. `cooldownBypassPermission` kann sie für berechtigte Absender ausnehmen.

Standardmäßig protokolliert der Fehlerhandler unerwartete Ausnahmen. Der Absender erhält `qavlen:command.failed`. Auch wenn ein eigener Fehlerhandler scheitert, wird die Fehlermeldung weiterhin gesendet. Für erwartete Abbrüche kannst du `CommandException(key, placeholders)` verwenden.

## Nachrichten

Qavlen liefert deutsche und englische Meldungen im Namensraum `qavlen`. Überschreibe einzelne Schlüssel in deinen Sprachdateien. `context.replyTranslated` verwendet die Sprache des Absenders. Paper und Velocity registrieren eine gemeinsame Beschreibung in der Standardsprache; die Hilfe und Antworten bleiben individuell. JDA kann Sprachvarianten an Discord übergeben.

Nicht überschriebene Schlüssel verwenden die mitgelieferten Texte. Zu den Schlüsseln gehören `qavlen:command.no-permission` und `qavlen:command.usage`. Für das Format der Hilfe kannst du `qavlen:command.help.header`, `qavlen:command.help.entry` und `qavlen:command.help.entry-plain` überschreiben. Ein vorhandener, leerer Wert erscheint als Hinweis mit dem fehlenden Schlüssel.

## Absender

`CommandSource` stellt Namen, ID, Sprache, Berechtigungsprüfung, Nachrichtenausgabe und den nativen Handle bereit. Mit `context.sender(Player::class.java)` erhältst du den typisierten Absender. Bei einem Konsolenaufruf wird ein unpassender Typ mit einer übersetzten Meldung abgelehnt.

## Kotlin-DSL

Implementiere `CommandModule` für Befehle, die beim Start automatisch entdeckt werden sollen. Abhängigkeiten lassen sich über `@Service` im Konstruktor einfügen. Für erst zur Laufzeit erzeugte Definitionen verwendest du dieselbe DSL und registrierst sie beim Plattformadapter. Ein beliebiges top-level `val` wird nicht automatisch entdeckt.

```kotlin
class CoinsCommands(private val coins: CoinsService) : CommandModule {
    override fun register(commands: CommandRegistry) {
        commands.command("coins") {
            aliases("money")
            sub("balance") {
                onExecute { reply("Dein Kontostand: ${coins.balance(source.name)}") }
            }
        }
    }
}
```

```kotlin
val coins = commandDsl("coins") {
    aliases("money")
    sub("balance") {
        onExecute { reply("Your balance") }
    }
}
dispatcher.register(coins)
```
