---
icon: house
description: Modulare Java- und Kotlin-Bibliothek für Paper, Folia, Velocity, Minestom und Discord.
---

# Qavlen

**Baue Minecraft-Plugins, Server und Discord-Bots aus kleinen, optionalen Bausteinen.** Qavlen bringt Java- und Kotlin-Projekten Konfiguration, Befehle, Menüs, Spiele, Datenbanken, Caching, HTTP-Clients und Update-Prüfung. Du wählst nur, was du brauchst.

{% hint style="info" %}
Aktuelle Version **0.6.3** · Java **25** · Gradle **9.9.1** · Apache License 2.0
{% endhint %}

## Starte hier

<table data-view="cards"><thead><tr><th></th><th></th><th data-hidden data-card-target data-type="content-ref"></th></tr></thead><tbody><tr><td><strong>Einrichtung</strong></td><td>Qavlen mit dem Gradle-Plugin einbinden, oder ohne. Gradle und Maven.</td><td><a href="setting-up.md">setting-up.md</a></td></tr><tr><td><strong>Schnellstart</strong></td><td>Dein erstes Paper-Plugin in vier Schritten bauen und starten.</td><td><a href="quickstart.md">quickstart.md</a></td></tr><tr><td><strong>Modulübersicht</strong></td><td>Welche Module es gibt, was sie tun und welche du brauchst.</td><td><a href="modules.md">modules.md</a></td></tr><tr><td><strong>Java und Kotlin</strong></td><td>Dieselbe API in beiden Sprachen, nebeneinander.</td><td><a href="java-and-kotlin.md">java-and-kotlin.md</a></td></tr></tbody></table>

## Ein erster Blick

Definiere einen Befehl einmal. Er läuft auf Paper, Velocity und Discord.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
class MyPlugin : QavlenPaperPlugin()

@Command("hello")
class HelloCommand {

    @Execute
    fun hello(source: CommandSource) {
        source.sendMessage("Hallo!")
    }
}
```
{% endtab %}

{% tab title="Java" %}
```java
public final class MyPlugin extends QavlenPaperPlugin {
}

@Command(name = "hello")
public final class HelloCommand {

    @Execute
    public void hello(CommandSource source) {
        source.sendMessage("Hallo!");
    }
}
```
{% endtab %}
{% endtabs %}

## Das bekommst du

| Ich möchte… | Modul | Seite |
| --- | --- | --- |
| Konfigdateien sicher lesen und speichern | `config` | [Config](config.md) |
| Befehle einmal für jede Plattform schreiben | `commands` | [Commands](commands.md) |
| Inventar-Menüs pro Spieler öffnen | `menu` | [Menu](menu.md) |
| Matches, Arenen und Runden betreiben | `game` | [Game-Framework](game.md) |
| Mit MariaDB, PostgreSQL, SQLite oder MongoDB sprechen | `storage` | [Storage](storage.md) |
| Werte lokal oder in Redis cachen | `cache` | [Cache](cache.md) |
| REST-APIs aufrufen | `network` | [Network](network.md) |
| Plugin-Updates prüfen und installieren | `updater` | [Updater](updater.md) |

## Deine Plattform

| Plattform | Seite |
| --- | --- |
| Paper und Folia | [Paper und Folia](paper.md) |
| Velocity-Proxy | [Velocity](velocity.md) |
| Minestom-Server | [Minestom](minestom.md) |
| Discord-Bot | [JDA (Discord)](jda.md) |
| Normale JVM-Anwendung | [Einrichtung](setting-up.md) |

## Warum Qavlen

- **Eine Definition, viele Plattformen:** Befehle und Menüs schreibst du einmal, und sie werden an Paper, Velocity, Minestom und Discord angepasst.
- **Keine Reflection zur Laufzeit:** Annotationen werden beim Kompilieren geprüft, und der erzeugte Code ruft deine Methoden direkt auf.
- **Standardmäßig sicher:** Konfigdateien werden atomar geschrieben, kaputte Dateien nie überschrieben, und blockierende Datenbankaufrufe lassen sich im Main-Thread verbieten.
- **Alles optional:** Jedes Modul ist optional, und nichts wird heruntergeladen oder installiert, solange du es nicht aktivierst.
- **Java und Kotlin:** Beide sind gleichberechtigt, und jedes Beispiel zeigt beide.

## Quellcode

Der Code liegt unter [github.com/QuadrixYT18/Qavlen](https://github.com/QuadrixYT18/Qavlen).
