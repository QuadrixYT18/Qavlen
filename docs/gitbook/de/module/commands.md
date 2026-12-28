---
icon: terminal
---

# Commands

`qavlen-commands` lässt dich **einen Befehl einmal definieren und auf jeder Plattform ausführen**. Die Plattform-Adapter übersetzen dieselbe Definition in Brigadier-Bäume ([Paper](../plattformen/paper.md), [Velocity](../plattformen/velocity.md)) [Minestom](../plattformen/minestom.md)-Befehle oder Discord-Slash-Commands ([JDA](../plattformen/jda.md)).

## Installation

{% tabs %}
{% tab title="build.gradle.kts" %}
```kotlin
qavlen {
    platform("paper")
    modules { commands() }
}
```
{% endtab %}

{% tab title="build.gradle" %}
```groovy
qavlen {
    platform 'paper'
    modules { commands() }
}
```
{% endtab %}

{% tab title="pom.xml" %}
```xml
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-commands</artifactId>
</dependency>
```

Für Annotationen fügst du zusätzlich `qavlen-commands-processor` als **Annotation-Processor** (Java) oder KSP-Prozessor (Kotlin) hinzu, nie als normale Abhängigkeit. Siehe [Einrichtung](../einfuhrung/setting-up.md).
{% endtab %}
{% endtabs %}

{% hint style="success" %}
Mit dem Gradle-Plugin und der Plattform Paper, Velocity, Minestom oder JDA ist die Befehlsverarbeitung **automatisch** aktiv: javac für Java, Qavlens verwaltetes KSP für Kotlin.
{% endhint %}

## Dein erster Befehl

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
@Command("ping")
class PingCommand {
    @Execute
    fun ping(context: CommandContext) = context.reply("Pong!")
}
```
{% endtab %}

{% tab title="Java" %}
```java
@Command(name = "ping")
public final class PingCommand {
    @Execute
    public void ping(CommandContext context) {
        context.reply("Pong!");
    }
}
```
{% endtab %}
{% endtabs %}

Auf Paper erweiterst du `QavlenPaperPlugin`, dann werden deine `@Command`-Klassen beim Start gefunden und registriert. Bei einem bestehenden `JavaPlugin` rufst du einmal `PaperCommands.discover(this)` in `onEnable` auf.

## Annotationen

| Annotation                                | Ziel                | Bedeutung                                                                        |
| ----------------------------------------- | ------------------- | -------------------------------------------------------------------------------- |
| `@Command(name, aliases, description)`    | Klasse              | Wurzelbefehl                                                                     |
| `@Execute`                                | Methode             | Läuft, wenn der Befehl ohne Unterbefehl benutzt wird                             |
| `@Subcommand(path, aliases, description)` | Methode             | Fügt einen Unterbefehl hinzu; `admin reset` erzeugt verschachtelte Knoten        |
| `@Permission(value)`                      | Klasse oder Methode | Verlangt eine Berechtigung. Eine Klassen-Berechtigung gilt auch für Unterbefehle |
| `@Require(Condition::class)`              | Klasse oder Methode | Verlangt eine eigene Bedingung                                                   |
| `@Cooldown(seconds)`                      | Methode             | Abklingzeit pro Befehlsquelle                                                    |
| `@Arg(name, description)`                 | Parameter           | Name oder Beschreibung des Arguments                                             |
| `@Optional`                               | Parameter           | Optionales Argument (Java: Wrapper-Typ, kein Primitive)                          |
| `@Greedy`                                 | Parameter           | Das letzte `String`-Argument nimmt den Rest der Eingabe                          |
| `@Range(min, max)`                        | Parameter           | Begrenzt ein numerisches Argument                                                |
| `@Length(min, max)`                       | Parameter           | Begrenzt die Länge eines Strings                                                 |
| `@Sender`                                 | Parameter           | Injiziert einen typisierten Befehlssender                                        |

`CommandContext`- und `CommandSource`-Parameter werden injiziert, alle anderen Parameter werden zu Befehlsargumenten. Argumentnamen sind standardmäßig der Parametername in Kebab-Case (`playerName` wird zu `player-name`).

### Unterbefehle und Argumente

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
@Command("greet", aliases = ["hello"])
class GreetCommand {
    @Subcommand("user")
    fun user(context: CommandContext, name: String, @Optional count: Int?) {
        context.replyTranslated("greet.friendly", placeholder("name", name))
    }
}
```
{% endtab %}

{% tab title="Java" %}
```java
@Command(name = "greet", aliases = {"hello"})
public final class GreetCommand {
    @Subcommand(path = "user")
    public void user(CommandContext context, String name, @Optional Integer count) {
        context.replyTranslated("greet.friendly", Placeholder.of("name", name));
    }
}
```
{% endtab %}
{% endtabs %}

{% hint style="info" %}
Der Prozessor prüft deine Annotationen **beim Kompilieren**: doppelte Namen, nicht unterstützte Parametertypen, optionale Argumente vor Pflichtargumenten und ungültige Greedy-Argumente lassen den Build fehlschlagen. Der erzeugte Code ruft deine Methoden direkt auf, **ohne Reflection**.
{% endhint %}

Merke dir: Befehlsklassen und -methoden müssen `public` sein, verschachtelte Befehlsklassen `static` (Java). Ausführende Methoden dürfen keine `suspend`- oder Extension-Funktionen sein.

## Argumenttypen

| Typ                                      | Factory                                                | Native Abbildung                              |
| ---------------------------------------- | ------------------------------------------------------ | --------------------------------------------- |
| `String`                                 | `word()`, `greedyString()`                             | Brigadier-String / Discord-String             |
| `Int`, `Long`, `Double`                  | `integer(min, max)`, `longNumber(...)`, `decimal(...)` | Brigadier-Zahlen / Discord-Zahlen mit Bereich |
| `Boolean`                                | `bool()`                                               | Brigadier / Discord Boolean                   |
| Enums                                    | `enumeration(Class)`                                   | Vorschläge / Discord-Auswahl                  |
| `UUID`, `Duration`                       | `uuid()`, `duration()`                                 | String mit Validierung                        |
| `Player`, `World`                        | von `PaperCommands` registriert                        | Paper-Selektor und Welt-Argumente             |
| `Player`, `RegisteredServer`             | von `VelocityCommands` registriert                     | String mit Vorschlägen                        |
| `User`, `Member`, `Role`, `GuildChannel` | von `JdaCommands` registriert                          | Discord-Entitätsoptionen                      |

Eigene Typen implementieren `ArgumentType<T>` (`parse` und optional `suggest`) und werden mit `dispatcher.argumentTypes.register(...)` registriert.

## Tab-Vervollständigung

Jedes Argument kann eine **Completion** benennen, die bestimmt, was der Client vorschlägt. Die Referenz ist ein kurzer Text im Stil von `@players`:

| Referenz          | Schlägt vor                                      | Verfügbar auf             |
| ----------------- | ------------------------------------------------ | ------------------------- |
| `@players`        | Online-Spieler                                   | Paper, Velocity, Minestom |
| `@worlds`         | Geladene Welten                                  | Paper                     |
| `@servers`        | Backend-Server                                   | Velocity                  |
| `@booleans`       | `true`, `false`                                  | überall                   |
| `@range:1-10`     | Die Zahlen 1 bis 10 (höchstens 100 Werte)        | überall                   |
| `@nothing`        | Keine Vorschläge                                 | überall                   |
| `red\|green\|blue` | Eine feste Liste von Werten                      | überall                   |

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
@Command(name = "paint")
class PaintCommand {
    @Execute
    fun paint(
        @Completion("red|green|blue") color: String,
        @Completion("@players") target: String,
        @Completion("@range:1-5") amount: Int,
    ) { /* ... */ }
}

// oder im Code
command("paint") { root ->
    root.argument("color", ArgumentTypes.word()).completion("red|green|blue")
    root.argument("target", ArgumentTypes.word()).completion("@players")
    root.executes { /* ... */ }
}
```
{% endtab %}

{% tab title="Java" %}
```java
@Command(name = "paint")
public class PaintCommand {
    @Execute
    public void paint(
            @Completion("red|green|blue") String color,
            @Completion("@players") String target,
            @Completion("@range:1-5") int amount) { /* ... */ }
}

// oder im Code
CommandDefinition.builder("paint")
    .argument("color", ArgumentTypes.INSTANCE.word())
    .completion("red|green|blue")
    .argument("target", ArgumentTypes.INSTANCE.word())
    .completion("@players")
    .executes(context -> { /* ... */ })
    .build();
```
{% endtab %}
{% endtabs %}

Eigene Completions registrierst du mit `dispatcher.completions.register("pets") { parameter, input, source -> listOf("cat", "dog") }` und nutzt sie als `@pets`. Groß- und Kleinschreibung der Namen ist egal. Eine unbekannte Referenz wird beim Registrieren des Befehls gemeldet, mit der Liste der bekannten, ein Tippfehler erreicht deine Spieler also nie. Completions ersetzen die Vorschläge des Argumenttyps. Sie schlagen nur vor, den Wert prüft weiterhin der Argumenttyp.

## Befehle im Code bauen

Für dynamische Befehle kannst du dieselbe Struktur ohne Annotationen bauen.

{% tabs %}
{% tab title="Kotlin" %}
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
{% endtab %}

{% tab title="Java" %}
```java
CommandDefinition coins = CommandDefinition.builder("coins")
    .subcommand("give", give -> give
        .permission("coins.admin")
        .argument("amount", ArgumentTypes.integer(1, 1000))
        .executes(context -> context.reply("Gave " + context.argument("amount", Integer.class))))
    .build();
```
{% endtab %}
{% endtabs %}

Ein Knoten hat entweder Unterbefehle **oder** Argumente. Optionale Argumente folgen auf Pflichtargumente, und nur das letzte Argument darf greedy sein.

## Kotlin-Receiver-DSL und `CommandModule`

Implementiere `CommandModule`, dann findet Qavlen die Klasse, injiziert ihre Konstruktor-Abhängigkeiten und registriert ihre Definitionen auf Paper, Velocity, Minestom oder JDA.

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

Markiere `CoinsService` mit `@Service`, damit er injiziert wird (siehe [Dienste und Erkennung](services.md)).

## Bedingungen, Hilfe und Ausführung

* **Bedingungen** sind zusätzliche Anforderungen, die bei jedem Aufruf geprüft werden. Eine Bedingung wirft `CommandException` mit übersetztem Grund und gilt auch für Unterbefehle.
* **Hilfe:** `dispatcher.help(source)` listet die Befehle auf, die eine Quelle nutzen darf, übersetzt für ihre Sprache. `context.sendHelp()` sendet sie aus einer Methode heraus.
* **Ausführung:** Jeder Lauf geht durch `CommandDispatcher.invoke`. Das prüft Berechtigungen und Cooldown und führt dann die Methode aus. `CommandException(key, placeholders)` beendet die Ausführung mit einer übersetzten Meldung. Andere Ausnahmen gehen an `dispatcher.errorHandler`.
* **Cooldowns** gelten pro Befehlsquelle und Befehlspfad. Quellen mit Bypass-Berechtigung überspringen sie.
* **Nachrichten:** Eingebaute Nachrichten nutzen den Namespace `qavlen` (`qavlen:command.no-permission`, ...). Englisch und Deutsch sind enthalten. Definiere dieselben Schlüssel in deinen Übersetzungen, um sie zu überschreiben.
