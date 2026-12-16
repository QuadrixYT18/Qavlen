# Discord mit JDA

**Deutsch** · [English](JDA-EN.md)

Der JDA-Adapter überträgt Qavlen-Befehle auf Discord-Slash-Commands. Füge JDA zur Laufzeit deiner Anwendung hinzu und wähle `platform("jda")`. Der Bot-Token gehört in eine Umgebungsvariable. Qavlen entdeckt Befehle beim Build.

```kotlin
val commands = JdaCommands(CommandDispatcher(translations))
commands.register(PollCommand())
val jda = JDABuilder.createLight(token).addEventListeners(commands).build().awaitReady()
commands.syncGlobal(jda).join()          // or syncGuild(guild) while developing
```

```java
JdaCommands commands = new JdaCommands(new CommandDispatcher(translations));
commands.register(new PollCommand());
JDA jda = JDABuilder.createLight(token).addEventListeners(commands).build().awaitReady();
commands.syncGlobal(jda).join();
```

## Struktur

Ein Discord-Befehl enthält entweder Optionen oder Unterbefehle. Eine zusätzliche Ebene wird zur Unterbefehlsgruppe. Ein Knoten mit Unterbefehlen kann nicht selbst ausgeführt werden. Discord kennt keine Befehlsaliase, daher lehnt die Registrierung nicht darstellbare Strukturen ab.

## Optionen

Ganzzahlen, Dezimalzahlen, Boolean und String werden auf passende Discord-Optionen abgebildet. Enums werden zu Auswahlwerten, bei mehr als 25 Werten zu Autovervollständigung. Benutzer, Mitglieder, Rollen, Kanäle und Anhänge haben native Typen. Andere Typen verwenden Text mit Vorschlägen. Discord begrenzt Ganzzahlen auf den exakt darstellbaren Bereich bis 2^53.

| Qavlen-Typ | Discord-Option |
| --- | --- |
| `Int`, `Long` | Ganzzahl mit Grenzen bis ±2^53 |
| `Double` | Zahl mit Grenzen |
| `Boolean` | Wahrheitswert |
| `String` (einschließlich Greedy) | Text |
| Enums | Text mit Auswahl, ab mehr als 25 Werten Autovervollständigung |
| `User`, `Member`, `Role`, `GuildChannel`, `Message.Attachment` | Benutzer, Rolle, Kanal, Anhang |
| Andere Typen | Text mit Vorschlägen aus `ArgumentType.suggest` |

## Übersetzung

Beschreibungen können Übersetzungsschlüssel sein. Discord erhält die Standardsprache sowie verfügbare, unterstützte Sprachvarianten. Antworten verwenden die Discord-Sprache des Benutzers.

## Berechtigungen

`@Permission("MANAGE_MESSAGES")` verwendet die Namen der JDA-Berechtigungen. Eine Berechtigung am Wurzelbefehl wird auch als Standard für Discord gesetzt. Eigene Regeln lassen sich über `DiscordPermissions` abbilden.

## Antworten und Fristen

Executors laufen auf virtuellen Threads. Discord erwartet innerhalb von drei Sekunden eine Antwort. Nach standardmäßig zwei Sekunden wird eine noch offene Interaktion zurückgestellt. Spätere Antworten sind Follow-ups. Antworten sind standardmäßig nur für den Benutzer sichtbar, Fehler immer. Über den nativen Event-Handle kannst du Embeds oder Modals verwenden.

## Registrierung und Limits

`syncGlobal` und `syncGuild` vergleichen bestehende Befehle und übertragen nur Änderungen. Globale Befehle können verzögert erscheinen. Guild-Befehle sind für die Entwicklung schneller verfügbar. Buttons und Modals bearbeitest du über JDA-Listener.
