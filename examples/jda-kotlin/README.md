# JDA-Beispiel in Kotlin

**Deutsch** · [English](README.en.md)

Ein Discord-Bot mit übersetzten Slash-Befehlen, einem Unterbefehl mit `MANAGE_MESSAGES`-Berechtigung und einer Rollenoption. Mit `DISCORD_GUILD` registriert der Bot die Befehle nur auf diesem Server. Änderungen erscheinen dort schneller. Übertragen werden nur geänderte Befehle. Halte den Bot-Token außerhalb des Quellcodes.

## Ausführen

```shell
DISCORD_TOKEN=... DISCORD_GUILD=... ./gradlew :examples:jda-kotlin:run
```
