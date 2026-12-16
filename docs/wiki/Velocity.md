# Velocity

**Deutsch** · [English](Velocity-EN.md)

Der Velocity-Adapter registriert native Brigadier-Befehle mit Aliasen. Spieler und registrierte Server stehen als typisierte Argumente bereit. Befehle laufen auf dem Velocity-Threadpool, daher müssen gemeinsam genutzte Dienste threadsicher sein. Verwende die Proxy-Scheduler für verzögerte Aufgaben. Die Proxy-API wird vom Server bereitgestellt.

Mit `./gradlew runVelocity` baust du das Plugin und startest einen lokalen Velocity-Proxy. Version, Verzeichnis und JVM-Optionen konfigurierst du im [Gradle-Plugin](Gradle-Plugin.md#lokalen-server-starten).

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

## Lokalisierung und MiniMessage

Verwende `Translations` und `AdventureMessages` für Antworten in der Sprache des Absenders. Die native Befehlsbeschreibung wird einmal in der Standardsprache registriert. Velocity stellt Adventure bereit.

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

```kotlin
player.createConnectionRequest(target).connect().thenAccept { result ->
    logger.info("Connection result: $result")
}
```

## Scheduling und Updates

Plane längere Aufgaben über Velocitys Scheduler. Für Updates nutze die Prüffunktionen oder eine externe Installation nach dem Beenden des Prozesses. Details stehen unter [Updater](Updater.md).

## Konfigurationsdateien

Lade mit dem Classloader und Datenverzeichnis deines Plugins. Die Konfigurations-API ergänzt fehlende Standardwerte und bewahrt vorhandene Einstellungen.

```kotlin
@Plugin(id = "example")
class ExamplePlugin @Inject constructor(@DataDirectory private val dataDirectory: Path) {
    val messages = YamlConfig.load(dataDirectory.resolve("messages.yml"), ExamplePlugin::class.java)
}
```

## Plugin-Messaging

Registriere denselben Kanal auf Proxy und Backend. Markiere eingehende Nachrichten als verarbeitet und akzeptiere nur Nachrichten von Backend-Servern. Clients können beliebige Kanalinhalte senden.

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
