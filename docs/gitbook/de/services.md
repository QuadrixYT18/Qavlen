---
icon: magnifying-glass
---

# Dienste und Erkennung

Qavlen kann deine **Dienste, Befehle und Listener beim Build finden**, du musst sie also nicht von Hand verdrahten. Die Plattformauswahl Paper, Velocity und JDA aktiviert das automatisch.

{% hint style="info" %}
Java nutzt javac. Für Kotlin wendet Qavlen sein verwaltetes KSP-Plugin automatisch an. Zum Abschalten setzt du `automaticDiscovery.set(false)` vor `platform(...)` im `qavlen`-Block.
{% endhint %}

## Dienste

Markiere eine Klasse mit `@Service`. Befehle und Listener können sie dann in ihrem öffentlichen Konstruktor anfordern.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
@Service
class GreetingService {
    fun greeting(name: String) = "Hello, $name!"
}

@Command("hello")
class HelloCommand(private val greetings: GreetingService) {
    @Execute
    fun hello(source: CommandSource) {
        source.sendMessage(greetings.greeting(source.name))
    }
}
```
{% endtab %}

{% tab title="Java" %}
```java
@Service
public final class GreetingService {
    public String greeting(String name) {
        return "Hello, " + name + "!";
    }
}

public final class JoinListener implements Listener {
    private final GreetingService greetings;

    public JoinListener(GreetingService greetings) {
        this.greetings = greetings;
    }
}
```
{% endtab %}
{% endtabs %}

## Listener

Bukkit-Listener implementieren das native `Listener`-Interface. Eine Qavlen-Annotation ist nicht nötig.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
class JoinListener(private val greetings: GreetingService) : Listener {
    @EventHandler
    fun onJoin(event: PlayerJoinEvent) {
        event.player.sendMessage(greetings.greeting(event.player.name))
    }
}
```
{% endtab %}

{% tab title="Java" %}
```java
public final class JoinListener implements Listener {
    private final GreetingService greetings;

    public JoinListener(GreetingService greetings) {
        this.greetings = greetings;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        event.getPlayer().sendMessage(greetings.greeting(event.getPlayer().getName()));
    }
}
```
{% endtab %}
{% endtabs %}

Dieselbe Erkennung findet JDA-`EventListener`-Implementierungen und Velocity-Klassen mit `@Subscribe`-Methoden.

## Pro Plattform

| Plattform | So aktivierst du es |
| --- | --- |
| Paper | `QavlenPaperPlugin` erweitern |
| Velocity | `VelocityIntegration.install(plugin, server, services)` bei der Proxy-Initialisierung aufrufen und das Handle beim Herunterfahren schließen |
| JDA | `JdaIntegration.install(jda, classLoader, services)` aufrufen, dann `installation.commands.syncGlobal(jda)` oder `syncGuild(guild)`, und beim Herunterfahren schließen |

## Explizite Konfiguration

Für Dienste mit eigener Konstruktion nutzt du die Kotlin-Receiver-DSL.

```kotlin
val appServices = services {
    instance(settings)
    singleton<DatabaseService>()
    factory<Client> { container -> Client(container.get<DatabaseService>()) }
}
appServices.discover(javaClass.classLoader)
```

Auf Paper überschreibst du `configureServices(services: Services)`, um solche Bindungen hinzuzufügen. Schließbare Singletons werden in umgekehrter Erstellungsreihenfolge geschlossen. Instanzen, die du übergeben hast, bleiben in deinem Besitz.

## Regeln

- Jede Konstruktor-Abhängigkeit braucht genau eine passende Bindung.
- Zyklische Abhängigkeiten und mehrdeutige Konstruktoren führen zu einem Fehler.
- Die Erkennung nutzt generierte Indizes und braucht den Prozessor in der Anwendung, die die Komponenten deklariert.
