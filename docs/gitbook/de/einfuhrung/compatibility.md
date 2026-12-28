---
icon: circle-check
---

# Kompatibilität

Qavlen 0.6 zielt auf **Java 25**. Nutze JDK 25 oder neuer, um Projekte mit Qavlen zu kompilieren und auszuführen. Der Wrapper im Repository verwendet **Gradle 9.9.1**.

| Komponente | Version, die dieses Projekt nutzt |
| --- | --- |
| Java | 25 |
| Gradle | 9.9.1 |
| Kotlin | 2.4.21 |
| KSP | 2.3.14 |
| Paper API | 26.3 (Build 256) |
| Velocity API | 4.3.1 |
| Minestom | `2026.12.07b-26.3` |
| JDA | 6.7.0 |
| SQLite JDBC (optional) | 3.55.0.0 |
| MongoDB Java Sync Driver (optional) | 5.17.0 |

## Gut zu wissen

- Plattform-API-Abhängigkeiten wählt **dein** Projekt: `compileOnly` für Paper und Velocity, `implementation` für Minestom und JDA.
- Kotlin ist für Java-Nutzer optional.
- Der SQLite-Dateimodus braucht ein beschreibbares Verzeichnis und eine native Bibliothek für dein Betriebssystem und deine CPU.
- MongoDB-Transaktionen und Change Streams benötigen ein Replica Set oder einen Sharded-Cluster.
- Paper und Folia nutzen den nativen Update-Ordner beim Neustart. Minestom und andere Anwendungen, die aus ihrer eigenen JAR laufen, nutzen `StandaloneUpdates` mit dem mitgelieferten `UpdateLauncher`. Velocity und JDA brauchen einen Launcher, der bereitgestellte Updates nach dem Ende der JVM installiert.

{% hint style="warning" %}
Kompilieren und automatisierte Adapter-Tests ersetzen keinen Test auf den Server-Versionen, die du produktiv einsetzt.
{% endhint %}
