---
icon: discord
---

# JDA (Discord)

`qavlen-jda` macht aus Qavlen-Befehlen **Discord-Slash-Commands** mit JDA 6. Du schreibst den Befehl einmal, und er funktioniert auch auf Paper und Velocity.

## Installation

{% tabs %}
{% tab title="build.gradle.kts" %}
```kotlin
qavlen {
    platform("jda")
    modules { commands() }
}

dependencies { implementation("net.dv8tion:JDA:6.7.0") }
```
{% endtab %}

{% tab title="build.gradle" %}
```groovy
qavlen {
    platform 'jda'
    modules { commands() }
}

dependencies { implementation 'net.dv8tion:JDA:6.7.0' }
```
{% endtab %}

{% tab title="pom.xml" %}
```xml
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-jda</artifactId>
</dependency>
<dependency>
  <groupId>net.dv8tion</groupId>
  <artifactId>JDA</artifactId>
  <version>6.7.0</version>
</dependency>
```
{% endtab %}
{% endtabs %}

JDA deklarierst **du** selbst mit `implementation`.

## Befehle registrieren

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val commands = JdaCommands(CommandDispatcher(translations))
commands.register(PollCommand())
val jda = JDABuilder.createLight(token).addEventListeners(commands).build().awaitReady()
commands.syncGlobal(jda).join()   // oder syncGuild(guild) während der Entwicklung
```
{% endtab %}

{% tab title="Java" %}
```java
JdaCommands commands = new JdaCommands(new CommandDispatcher(translations));
commands.register(new PollCommand());
JDA jda = JDABuilder.createLight(token).addEventListeners(commands).build().awaitReady();
commands.syncGlobal(jda).join();
```
{% endtab %}
{% endtabs %}

{% hint style="success" %}
Nutze während der Entwicklung `syncGuild(guild)`. Guild-Befehle aktualisieren sich sofort, globale Befehle brauchen manchmal eine Weile.
{% endhint %}

## Struktur

Ein Wurzelbefehl hat entweder Optionen oder Unterbefehle. Unterbefehle dürfen eine weitere Ebene enthalten, die zu einer Discord-Unterbefehlsgruppe wird.

## Optionen

| Qavlen-Typ | Discord-Option |
| --- | --- |
| `Int`, `Long` | Ganzzahl mit Min/Max |
| `Double` | Zahl mit Min/Max |
| `Boolean` | Boolean |
| `String` (auch greedy) | String |
| Enums | String mit Auswahl (Autovervollständigung ab 25 Konstanten) |
| `User`, `Member`, `Role`, `GuildChannel`, `Message.Attachment` | Nutzer, Rolle, Kanal, Anhang |
| andere Typen | String mit Autovervollständigung aus `ArgumentType.suggest` |

## Lokalisierung und Berechtigungen

- Beschreibungen sind Übersetzungsschlüssel oder einfacher Text. Die Standardsprache ist die Beschreibung, jede weitere von Discord unterstützte Sprache wird als Lokalisierung gesendet.
- Berechtigungs-Strings sind Namen von JDA-`Permission`-Konstanten, zum Beispiel `@Permission("MANAGE_MESSAGES")`. Eine Wurzel-Berechtigung wird auch zur Standard-Mitgliedsberechtigung des Befehls.

## Antworten und Fristen

Ausführende Methoden laufen auf **virtuellen Threads**, nicht auf JDAs Event-Thread. Discord verlangt innerhalb von drei Sekunden eine Antwort. Hat die Methode nach `deferAfter` (standardmäßig zwei Sekunden) nicht geantwortet, wird die Interaktion automatisch verzögert.

## Registrierung und Ratenlimits

`syncGlobal` und `syncGuild` vergleichen die registrierten Befehle mit deinen lokalen Definitionen und senden nur ein Update, wenn sich etwas geändert hat. Ein Neustart des Bots verbraucht nicht Discords tägliches Limit für das Anlegen von Befehlen.

{% hint style="info" %}
Buttons, Select-Menüs und Modals werden nicht umschlossen. Nutze dafür JDAs eigene Listener.
{% endhint %}
