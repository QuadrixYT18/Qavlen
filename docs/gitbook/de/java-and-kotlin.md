---
icon: mug-hot
---

# Java und Kotlin

Qavlen ist in Kotlin geschrieben, aber so gebaut, dass sich auch **Java natürlich anfühlt**. Beide Sprachen nutzen dieselben Module und dieselbe Build-Einrichtung.

| | Java | Kotlin |
| --- | --- | --- |
| Build-Plugin | `java` | `kotlin("jvm") version "2.4.21"` |
| Befehlsverarbeitung | javac (automatisch) | KSP, von Qavlen verwaltet (automatisch) |
| Stil | Statische Factories, Builder, `CompletableFuture` | DSL-Builder, reified Helfer, `use { }` |
| Optionales Befehlsargument | `@Optional Integer count` | `@Optional count: Int?` |

## Derselbe Befehl in beiden Sprachen

{% tabs %}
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
{% endtabs %}

Beide akzeptieren `/greet user Alex` und `/greet user Alex 3`. Trage `greet.friendly: Hallo {name}!` in deine Sprachdatei ein.

## Tipps für Java

- Factories sind statisch: `YamlConfig.load(path)`, `CommandDefinition.builder("coins")`, `Database.mariadb(...)`.
- Befehlsklassen und -methoden müssen `public` sein, verschachtelte Befehlsklassen `static`.
- Optionale Argumente nutzen Wrapper-Typen wie `Integer`.
- Asynchrone Methoden liefern `CompletableFuture`.
- Schließe eigene Clients und Scheduler mit try-with-resources.

## Tipps für Kotlin

- Lambdas werden automatisch umgewandelt: `command("coins") { it.permission("coins.use") }`.
- Reified Helfer: `context.argument<Int>("amount")`, `context.sender<Player>()`.
- Nutze `use { }` für Ressourcen, die dir gehören.

{% hint style="success" %}
Die Java-Nutzung wird laufend getestet: Ein eigenes Testprojekt ruft die APIs für Konfiguration, Befehle, Storage, Cache, Scheduler, Serialisierung und Netzwerk aus reinem Java auf.
{% endhint %}

Weiter: [Einrichtung](setting-up.md) oder die [Modulübersicht](modules.md).
