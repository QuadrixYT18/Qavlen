# Minestom-Beispiel in Java

**Deutsch** · [English](README.en.md)

Der eigenständige Java-Server erstellt eine Arena mit zwei Teams, startet einen Countdown und zeigt ein Scoreboard. Nach einer Trennung bleiben 30 Sekunden für die Wiederverbindung. Der Server lauscht auf `0.0.0.0:25565`. Der Minestom-Adapter ist eine ausdrückliche Abhängigkeit.

## Ausführen

```shell
./gradlew :examples:minestom-java:run
```

Im Spiel öffnet `/menu` das Willkommensmenü, und `/tell <Spieler> <Text>` sendet eine private Nachricht. Beide Befehle werden mit `MinestomCommands` aus `qavlen-minestom` registriert. Das Beispiel erlaubt jedem Spieler jeden Befehl (`MinestomPermissions.ALLOW_ALL`), das ist nur für die Entwicklung gedacht.
