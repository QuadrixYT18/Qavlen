# Beispiele

**Deutsch** · [English](README.en.md)

Die Projekte sind Teil des Qavlen-Builds und benötigen JDK 25. Starte die Aufgaben mit dem Wrapper aus dem Repository-Verzeichnis. Die [unabhängigen Projekte](consumer/README.md) prüfen die Installation aus veröffentlichten Artefakten.

## Einstieg

Das [JVM-Beispiel](../docs/gitbook/de/einfuhrung/quickstart.md) lädt eine Konfiguration ohne Plattformadapter. Für ein Server-Plugin beginne mit dem [Paper-Schnellstart](../docs/gitbook/de/plattformen/paper.md).

## Projekte

| Projekte | Inhalt | Gradle-Aufgabe |
| --- | --- | --- |
| `jvm-kotlin`, `jvm-java` | Befehle, in Kotlin zusätzlich typisierte Konfiguration und Übersetzungen | `:examples:jvm-kotlin:run`, `:examples:jvm-java:run` |
| `paper-kotlin`, `paper-java` | Paper, Befehle, Menüs und Spiele | `:examples:paper-kotlin:shadowJar`, `:examples:paper-java:shadowJar` |
| `velocity-kotlin`, `velocity-java` | Proxy-Befehle und Metadaten | jeweilige `shadowJar`-Aufgabe |
| `minestom-kotlin`, `minestom-java` | Eigenständiger Server mit Arena und Teams | jeweilige `run`-Aufgabe |
| `jda-kotlin`, `jda-java` | Discord-Slash-Befehle | jeweilige `run`-Aufgabe |

Für JDA setzt du unter PowerShell `$env:DISCORD_TOKEN = "dein-token"`. Optional begrenzt `DISCORD_GUILD` die Registrierung im Kotlin-Beispiel auf einen Server. Übernimm Tokens nicht in Git.

## Weitere Anleitungen

Jedes Projekt enthält eine eigene README. Die Plattform-APIs werden im Beispiel deklariert. Siehe [Paper](../docs/gitbook/de/plattformen/paper.md), [Velocity](../docs/gitbook/de/plattformen/velocity.md) und [Spiele](../docs/gitbook/de/module/game.md). Kotlin verwendet bei annotierten Befehlen KSP, Java den javac-Prozessor.
