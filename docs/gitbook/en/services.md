---
icon: magnifying-glass
---

# Services and discovery

Qavlen can find your **services, commands and listeners at build time**, so you do not need to wire them up by hand. The Paper, Velocity and JDA platform selections enable this automatically.

{% hint style="info" %}
Java uses javac. For Kotlin, Qavlen applies its managed KSP plugin automatically. To opt out set `automaticDiscovery.set(false)` before `platform(...)` in the `qavlen` block.
{% endhint %}

## Services

Mark a class with `@Service`. Commands and listeners can then request it in their public constructor.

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

## Listeners

Bukkit listeners implement the native `Listener` interface. No Qavlen annotation is needed.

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

The same discovery recognizes JDA `EventListener` implementations and Velocity classes with `@Subscribe` methods.

## Per platform

| Platform | How to enable |
| --- | --- |
| Paper | Extend `QavlenPaperPlugin` |
| Velocity | Call `VelocityIntegration.install(plugin, server, services)` during proxy initialization and close the handle on shutdown |
| JDA | Call `JdaIntegration.install(jda, classLoader, services)`, then `installation.commands.syncGlobal(jda)` or `syncGuild(guild)`, and close it on shutdown |

## Explicit configuration

For services that need custom construction use the Kotlin receiver DSL.

```kotlin
val appServices = services {
    instance(settings)
    singleton<DatabaseService>()
    factory<Client> { container -> Client(container.get<DatabaseService>()) }
}
appServices.discover(javaClass.classLoader)
```

On Paper, override `configureServices(services: Services)` to add such bindings. Closeable singletons are closed in reverse creation order. Instances you supplied stay owned by you.

## Rules

- Every constructor dependency needs exactly one matching binding.
- Circular dependencies and ambiguous constructors produce an error.
- Discovery uses generated indexes and needs the processor in the application that declares the components.
