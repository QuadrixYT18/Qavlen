# Services and automatic discovery

**English** · [Deutsch am Ende der Seite](#deutsch)

Qavlen can discover application services, commands and native listeners at build time.
The Paper, Velocity and JDA platform selections enable the processor by default.
Java uses javac. For Kotlin, Qavlen applies its managed KSP plugin automatically;
you do not need to configure KSP separately. To opt out, set
`automaticDiscovery.set(false)` before calling `platform(...)` in the Qavlen block.

Paper, Velocity and JDA also receive their native API as `compileOnly`, using the
version from Qavlen's dependency catalog. For a different Paper build set
`platformApi.set("io.papermc.paper:paper-api:YOUR_VERSION")`. Set
`managePlatformApi.set(false)` before `platform(...)` to manage the dependency yourself.

## Services

Mark a class with `@Service` to make it available for constructor injection.

```kotlin
import de.quadrixyt.qavlen.core.Service

@Service
class GreetingService {
    fun greeting(name: String) = "Hello, $name!"
}
```

Commands and listeners can request services in their public constructors.

```kotlin
@Command("hello")
class HelloCommand(private val greetings: GreetingService) {
    @Execute
    fun hello(source: CommandSource) {
        source.sendMessage(greetings.greeting(source.name))
    }
}
```

Bukkit listeners implement the native interface. No Qavlen annotation is needed.

```kotlin
class JoinListener(private val greetings: GreetingService) : Listener {
    @EventHandler
    fun onJoin(event: PlayerJoinEvent) {
        event.player.sendMessage(greetings.greeting(event.player.name))
    }
}
```

The same discovery recognizes JDA `EventListener` implementations and Velocity
classes with `@Subscribe` methods. Use `QavlenPaperPlugin` for automatic Paper
installation. For Velocity call `VelocityIntegration.install(plugin, server, services)`
during proxy initialization and close the returned handle on shutdown. For JDA call
`JdaIntegration.install(jda, classLoader, services)`, then use
`installation.commands.syncGlobal(jda)` or `syncGuild(guild)` when ready to
publish slash commands. Close the installation on shutdown. Both installations
own the supplied service container.

Java components use the same `@Service` annotation and ordinary constructors. Platform projects select javac or KSP automatically. In a standalone Java project, enable processing explicitly with `processors { commandsJavac() }` so Qavlen writes the component index during compilation:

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

Qavlen discovers the indexed classes and supplies `GreetingService` to the listener constructor. Java callers that prefer explicit wiring can use `new Services().instance(greeting).factory(JoinListener.class, container -> new JoinListener(container.get(GreetingService.class)))`.

## Explicit configuration

Use a Kotlin receiver DSL for services that need custom construction or are not
indexed. Register externally owned instances with `instance` and owned lazy
singletons with `singleton` or `factory`.

```kotlin
val appServices = services {
    instance(settings)
    singleton<DatabaseService>()
    factory<Client> { container -> Client(container.get<DatabaseService>()) }
}
appServices.discover(javaClass.classLoader)
```

For Paper override `configureServices(services: Services)` to add these bindings.
Indexed services and listeners are already registered. Closeable singletons are
closed in reverse creation order. Externally supplied instances remain owned by
their caller. Java can use `new Services().singleton(MyService.class)` and
`services.get(MyService.class)`.

Constructor dependencies must have one matching binding. Circular dependencies and
ambiguous constructors produce an error. Discovery uses generated indexes and
requires the processor in the application that declares the components.

## Deutsch

Qavlen kann Services im Plugin-Lifecycle bereitstellen und annotierte Commands automatisch finden. Kotlin verwendet dafür KSP, Java den javac-Processor; der Gradle-Plugin-Weg richtet den passenden Prozessor automatisch ein. Konstruktorparameter werden aus den registrierten Services aufgelöst. Registriere eigene Services beim Start und beende sie beim Deaktivieren in umgekehrter Abhängigkeit. Wenn Discovery nicht zu deinem Projekt passt, zeigen die Abschnitte oben, wie du Prozessoren und Bindings explizit konfigurierst.
