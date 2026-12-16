---
icon: forward
---

# Velocity

`qavlen-velocity` is the adapter for the **Velocity 4.3** proxy. Declare `velocity-api` as `compileOnly` (the Gradle plugin does it for you).

## Installation

{% tabs %}
{% tab title="build.gradle.kts" %}
```kotlin
qavlen {
    platform("velocity")
    modules { commands() }
}
```
{% endtab %}

{% tab title="build.gradle" %}
```groovy
qavlen {
    platform 'velocity'
    modules { commands() }
}
```
{% endtab %}

{% tab title="pom.xml" %}
```xml
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-velocity</artifactId>
</dependency>
<dependency>
  <groupId>com.velocitypowered</groupId>
  <artifactId>velocity-api</artifactId>
  <version>4.3.1</version>
  <scope>provided</scope>
</dependency>
```
{% endtab %}
{% endtabs %}

Test locally with `./gradlew runVelocity`.

## Commands

Commands are registered as Brigadier commands with their aliases. Arguments of type `Player` (connected players) and `RegisteredServer` (backend servers) are available.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
class MyPlugin @Inject constructor(private val server: ProxyServer) {
    @Subscribe
    fun onInitialize(event: ProxyInitializeEvent) {
        val commands = VelocityCommands(server, this, CommandDispatcher(translations))
        commands.register(HubCommand(commands.messages))
    }
}
```
{% endtab %}

{% tab title="Java" %}
```java
@Subscribe
public void onInitialize(ProxyInitializeEvent event) {
    VelocityCommands commands = new VelocityCommands(server, this, new CommandDispatcher(translations));
    commands.register(new HubCommand(commands.getMessages()));
}
```
{% endtab %}
{% endtabs %}

## Messages and MiniMessage

Use the shared `Translations` API. Replies use the player's locale, so one command can answer players in different languages. Adventure is provided by Velocity, so no extra dependency is needed.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val messages = AdventureMessages(translations)
messages.send(player, "proxy.connected", placeholder("server", serverName))
messages.title(player, "proxy.welcome", "proxy.subtitle")
```
{% endtab %}

{% tab title="Java" %}
```java
AdventureMessages messages = new AdventureMessages(translations);
messages.send(player, "proxy.connected", Placeholder.of("server", serverName));
messages.title(player, "proxy.welcome", "proxy.subtitle");
```
{% endtab %}
{% endtabs %}

## Configuration files

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
@Plugin(id = "example")
class ExamplePlugin @Inject constructor(@DataDirectory private val dataDirectory: Path) {
    val messages = YamlConfig.load(dataDirectory.resolve("messages.yml"), ExamplePlugin::class.java)
}
```
{% endtab %}

{% tab title="Java" %}
```java
@Plugin(id = "example")
public final class ExamplePlugin {
    private final YamlConfig messages;

    @Inject
    public ExamplePlugin(@DataDirectory Path dataDirectory) {
        this.messages = YamlConfig.load(dataDirectory.resolve("messages.yml"), ExamplePlugin.class);
    }
}
```
{% endtab %}
{% endtabs %}

## Plugin messaging

`PluginChannel` sends and receives messages between the proxy and backend servers.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val channel = PluginChannel(server, this, MinecraftChannelIdentifier.create("myplugin", "main")) { connection, data ->
    // a message from the backend server behind `connection`
}
channel.send(player, bytes)            // to the server the player is on
channel.send(registeredServer, bytes)
channel.close()
```
{% endtab %}

{% tab title="Java" %}
```java
PluginChannel channel = new PluginChannel(server, this, MinecraftChannelIdentifier.create("myplugin", "main"),
    (connection, data) -> {
        // a message from the backend server behind `connection`
    });
channel.send(player, bytes);            // to the server the player is on
channel.send(registeredServer, bytes);
channel.close();
```
{% endtab %}
{% endtabs %}

On the backend use the Paper `PluginChannel` with the same channel name. Only messages from backend servers are accepted.

{% hint style="info" %}
Use Velocity's own scheduler for delayed work. Do not access proxy state from arbitrary worker threads.
{% endhint %}
