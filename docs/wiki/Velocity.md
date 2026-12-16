# Velocity

**English** · [Deutsch am Ende der Seite](#deutsch)

`qavlen-velocity` targets the Velocity API 4.3. Declare `velocity-api` as `compileOnly`.

```kotlin
class MyPlugin @Inject constructor(private val server: ProxyServer) {
    @Subscribe
    fun onInitialize(event: ProxyInitializeEvent) {
        val commands = VelocityCommands(server, this, CommandDispatcher(translations))
        commands.register(HubCommand(commands.messages))
    }
}
```

```java
@Subscribe
public void onInitialize(ProxyInitializeEvent event) {
    VelocityCommands commands = new VelocityCommands(server, this, new CommandDispatcher(translations));
    commands.register(new HubCommand(commands.getMessages()));
}
```

Commands are registered as Brigadier commands with their aliases. Arguments of type `Player` (connected players) and `RegisteredServer` (backend servers) are available. Velocity runs commands on its own thread pool, so executors must be thread-safe; blocking briefly is acceptable, long-running work should use Velocity's scheduler or asynchronous APIs. Messages render as MiniMessage in the player's locale.

## Localization and MiniMessage

Use the shared `Translations` API for proxy messages. Resolve replies using the
Velocity audience locale (`Identity.LOCALE`) so the same command can answer
players in different languages. Translation keys used in command descriptions
and arguments are also included in Discord metadata when the command is used
with JDA; Velocity's native command tree has one description at registration,
so it uses the configured default locale.

```kotlin
val messages = AdventureMessages(translations)
messages.send(player, "proxy.connected", placeholder("server", serverName))
messages.title(player, "proxy.welcome", "proxy.subtitle")
```

```java
AdventureMessages messages = new AdventureMessages(translations);
messages.send(player, "proxy.connected", Placeholder.of("server", serverName));
messages.title(player, "proxy.welcome", "proxy.subtitle");
```

Adventure is supplied by Velocity. No extra Adventure dependency is needed for
the platform adapter.

Server switching uses Velocity's API directly:

```kotlin
player.createConnectionRequest(target).connect().thenAccept { result ->
    logger.info("Connection result: $result")
}
```

## Scheduling and updates

Use Velocity's scheduler for delayed work and for moving long-running work off command threads. Do not access proxy state from arbitrary worker threads. For release checks and launcher-managed staged updates, see the [Updater guide](Updater.md#velocity-minestom-and-jda).

## Configuration files

Velocity uses the same call with the plugin class and its data directory (see [Configuration](Configuration.md#bundled-default-files)):

```kotlin
@Plugin(id = "example")
class ExamplePlugin @Inject constructor(@DataDirectory private val dataDirectory: Path) {
    val messages = YamlConfig.load(dataDirectory.resolve("messages.yml"), ExamplePlugin::class.java)
}
```

## Plugin messaging

```kotlin
val channel = PluginChannel(server, this, MinecraftChannelIdentifier.create("myplugin", "main")) { connection, data ->
    // a message from the backend server behind `connection`
}
channel.send(player, bytes)   // to the server the player is on
channel.send(registeredServer, bytes)
channel.close()
```

```java
PluginChannel channel = new PluginChannel(server, this, MinecraftChannelIdentifier.create("myplugin", "main"),
    (connection, data) -> { /* message from connection.getServerInfo() */ });
```

Messages on the channel are always marked as handled and never forwarded. On the backend, use the [Paper](Paper.md) `PluginChannel` with the same channel name. Only messages from backend servers reach the handler; messages sent by clients are dropped, because any client can send arbitrary data on any channel.

The Kotlin example writes `velocity-plugin.json` by hand because Velocity's annotation processor does not see Kotlin sources; Java plugins can use `annotationProcessor("com.velocitypowered:velocity-api:...")`.

## Deutsch

Das Velocity-Modul ergänzt Proxy-Commands, Events, Konfiguration, Plugin-Messaging und Localization. Wähle `platform("velocity", version)`; die API wird automatisch als `compileOnly` eingebunden. Für Antworten kann die Sprache des jeweiligen Spielers verwendet werden, obwohl Proxy-Commands global registriert sind. MiniMessage und Localization sind optional. Behandle Netzwerk- und Spielerzugriffe gemäß dem Proxy-Lifecycle und schließe Ressourcen beim Deaktivieren des Plugins.
