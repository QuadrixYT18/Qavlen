# Kompatibilität

**Deutsch** · [English](Compatibility-EN.md)

Qavlen 0.6 benötigt JDK 25 zum Kompilieren und Ausführen. Der Wrapper verwendet Gradle 9.9.1. Die Projektversionen sind Kotlin 2.4.21, KSP 2.3.14, Paper 26.3 Build 256, Velocity 4.3.1, Minestom 2026.12.07b-26.3 und JDA 6.7.0. Prüfe für den produktiven Server zusätzlich dessen eigene Kompatibilitätsangaben. Automatische Tests ersetzen keinen vollständigen Live-Server-Test.

| Komponente | Im Projekt verwendete Version |
| --- | --- |
| Kotlin | 2.4.21 |
| KSP | 2.3.14 |
| Paper-API | 26.3 Build 256 |
| Velocity-API | 4.3.1 |
| Minestom | `2026.12.07b-26.3` |
| JDA | 6.7.0 |
| SQLite JDBC (optionales Modul) | 3.55.0.0 |
| MongoDB Java Sync Driver (optionales Modul) | 5.17.0 |

## Abhängigkeitsgrenzen

Die BOM verwaltet die Versionen aller 20 Bibliotheken. Erst die Auswahl einer Funktion fügt sie hinzu. Paper und Velocity stellen ihre API bereit. Minestom und JDA benötigen die Laufzeit in der Anwendung. SQLite braucht ein beschreibbares Verzeichnis und eine passende native Bibliothek. MongoDB-Transaktionen benötigen ein Replica Set oder einen Shard-Verbund.
