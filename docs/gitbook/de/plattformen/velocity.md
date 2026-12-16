---
icon: forward
---

# Velocity

`qavlen-velocity` ist der Adapter für den **Velocity-4.3**-Proxy. Deklariere `velocity-api` als `compileOnly` (das Gradle-Plugin erledigt das für dich).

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

Lokal testest du mit `./gradlew runVelocity`.

## Befehle

Befehle werden als Brigadier-Befehle samt Aliasen registriert. Argumente vom Typ `Player` (verbundene Spieler) und `RegisteredServer` (Backend-Server) sind verfügbar.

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

## Nachrichten und MiniMessage

Nutze die gemeinsame `Translations`-API. Antworten verwenden die Sprache des Spielers, ein Befehl kann also Spielern in verschiedenen Sprachen antworten. Adventure kommt von Velocity, du brauchst keine zusätzliche Abhängigkeit.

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

## Konfigurationsdateien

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

## Plugin-Messaging

`PluginChannel` sendet und empfängt Nachrichten zwischen Proxy und Backend-Servern.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val channel = PluginChannel(server, this, MinecraftChannelIdentifier.create("myplugin", "main")) { connection, data ->
    // eine Nachricht vom Backend-Server hinter `connection`
}
channel.send(player, bytes)            // an den Server, auf dem der Spieler ist
channel.send(registeredServer, bytes)
channel.close()
```
{% endtab %}

{% tab title="Java" %}
```java
PluginChannel channel = new PluginChannel(server, this, MinecraftChannelIdentifier.create("myplugin", "main"),
    (connection, data) -> {
        // eine Nachricht vom Backend-Server hinter `connection`
    });
channel.send(player, bytes);            // an den Server, auf dem der Spieler ist
channel.send(registeredServer, bytes);
channel.close();
```
{% endtab %}
{% endtabs %}

Auf dem Backend nutzt du den Paper-`PluginChannel` mit demselben Kanalnamen. Nur Nachrichten von Backend-Servern werden akzeptiert.

{% hint style="info" %}
Nutze Velocitys eigenen Scheduler für verzögerte Arbeit. Greife nicht von beliebigen Worker-Threads auf den Proxy-Zustand zu.
{% endhint %}
