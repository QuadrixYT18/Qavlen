# Dienste und automatische Erkennung

**Deutsch** · [English](Services-and-Discovery-EN.md)

Paper, Velocity und JDA aktivieren die Erkennung beim Build. Kotlin verwendet automatisch KSP, Java javac. Setze `automaticDiscovery.set(false)` vor der Plattformauswahl, wenn du selbst verdrahten möchtest. Mit `platformApi` kannst du eine andere native API angeben, mit `managePlatformApi.set(false)` die Verwaltung abschalten.

## Dienste

Markiere eine Klasse mit `@Service` und übergib Abhängigkeiten über ihren öffentlichen Konstruktor. Qavlen erstellt einen Dienst bei der ersten Verwendung. Bukkit-Listener implementieren das native `Listener`-Interface, Velocity verwendet `@Subscribe` und JDA seine Event-Interfaces. `QavlenPaperPlugin` registriert sie automatisch. Bei Velocity und JDA rufst du die jeweilige Integration auf und schließt sie beim Herunterfahren. Die Befehlsprozessoren schreiben einen Index beim Kompilieren. Für eigenständige Java-Projekte wähle `processors { commandsJavac() }`.

Bei Velocity rufst du während der Initialisierung `VelocityIntegration.install(plugin, server, services)` auf. Schließe das zurückgegebene Handle beim Herunterfahren. Für JDA verwendest du `JdaIntegration.install(jda, classLoader, services)`. Mit `installation.commands.syncGlobal(jda)` oder `syncGuild(guild)` veröffentlichst du die Slash-Befehle, sobald die Verbindung bereit ist. Beide Integrationen übernehmen den übergebenen Dienstcontainer.

Die Erkennung nutzt den beim Kompilieren erzeugten Index. Der Prozessor muss deshalb im Projekt aktiviert sein, das die Klassen deklariert. Java-Klassen verwenden dieselbe `@Service`-Annotation und normale Konstruktoren. In einem eigenständigen Java-Projekt erzeugt `commandsJavac()` den Index.

Paper, Velocity und JDA erhalten ihre native API standardmäßig als `compileOnly` in der von Qavlen verwendeten Version. Für eine andere Paper-Version setzt du beispielsweise `platformApi.set("io.papermc.paper:paper-api:DEINE_VERSION")`. Mit `managePlatformApi.set(false)` vor `platform(...)` verwaltest du diese Abhängigkeit selbst.

```kotlin
import de.quadrixyt.qavlen.core.Service

@Service
class GreetingService {
    fun greeting(name: String) = "Hello, $name!"
}
```

```kotlin
@Command("hello")
class HelloCommand(private val greetings: GreetingService) {
    @Execute
    fun hello(source: CommandSource) {
        source.sendMessage(greetings.greeting(source.name))
    }
}
```

```kotlin
class JoinListener(private val greetings: GreetingService) : Listener {
    @EventHandler
    fun onJoin(event: PlayerJoinEvent) {
        event.player.sendMessage(greetings.greeting(event.player.name))
    }
}
```

```java
import de.quadrixyt.qavlen.core.Service;
import org.bukkit.event.Listener;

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

## Explizite Konfiguration

Überschreibe auf Paper `configureServices` für eigene Bindungen. `instance` registriert extern verwaltete Objekte, `singleton` und `factory` erzeugen besessene Dienste bei Bedarf. Schließbare Dienste werden in umgekehrter Erstellungsreihenfolge geschlossen. Mehrdeutige oder zyklische Konstruktorabhängigkeiten führen zu einem Fehler.

Für Java kannst du beispielsweise `new Services().singleton(MyService.class)` verwenden und den Dienst über `services.get(MyService.class)` abrufen. Eine explizite Factory lässt sich mit `new Services().instance(greeting).factory(JoinListener.class, container -> new JoinListener(container.get(GreetingService.class)))` angeben. Über `instance` übergebene Objekte bleiben im Besitz des Aufrufers.

```kotlin
val appServices = services {
    instance(settings)
    singleton<DatabaseService>()
    factory<Client> { container -> Client(container.get<DatabaseService>()) }
}
appServices.discover(javaClass.classLoader)
```
