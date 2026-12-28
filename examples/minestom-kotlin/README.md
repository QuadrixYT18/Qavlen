# Minestom-Beispiel in Kotlin

**Deutsch** · [English](README.en.md)

Der eigenständige Server erstellt eine Arena mit zwei Teams, startet den Countdown und zeigt ein Scoreboard. Nach einer Trennung bleiben 30 Sekunden für die Wiederverbindung. Der Server lauscht auf `0.0.0.0:25565`. Der Adapter wird zusätzlich zur gemeinsamen Spiel-API eingebunden.

## Ausführen

```shell
./gradlew :examples:minestom-kotlin:run
```

Im Spiel öffnet `/menu` das Willkommensmenü, und `/tell <Spieler> <Text>` sendet eine private Nachricht. Beide Befehle werden mit `MinestomCommands` aus `qavlen-minestom` registriert. Das Beispiel erlaubt jedem Spieler jeden Befehl (`MinestomPermissions.ALLOW_ALL`), das ist nur für die Entwicklung gedacht.
