# Beispiele

**Deutsch** · [English](Examples-EN.md)

Die ausführbaren Projekte unter `examples/` zeigen Java und Kotlin. Verwende JDK 25 und den Wrapper im Repository. Die unabhängigen Consumer prüfen die Auflösung veröffentlichter Artefakte. Hinterlege Bot-Tokens ausschließlich in der Umgebung.

## Minimale Beispiele

Der [Schnellstart](Getting-Started.md) zeigt eine einzelne Konfigurationsdatei in einer eigenständigen JVM-Anwendung. Für ein Server-Plugin beginne mit dem [Paper-Schnellstart](Paper-Quickstart.md).

## Praxisbeispiele

Die JVM-Projekte zeigen Befehle und Konfiguration. Paper demonstriert Menüs, Befehle und Spiele. Velocity zeigt Proxy-Befehle und Plugin-Messaging. Die JDA-Projekte verwenden lokalisierte Discord-Befehle. Die jeweiligen README-Dateien enthalten Startbefehle und Voraussetzungen.

## Datenbanken und Updates

SQLite-Beispiele verwenden eine Datei oder den Arbeitsspeicher. MongoDB-Beispiele laden die Verbindungs-URI aus der Umgebung. Die Paper-Update-Demos erklären die Freigabe und das Staging vor einem Neustart.

## Erweiterte Spielbeispiele

Paper und Minestom zeigen Arenen, Teams und Wiederverbindungen. Die Menü-Beispiele ergänzen Sitzungen, Inventare und Animationen. Siehe [Inventare und Menüs](Inventory-and-Menus.md).

## Unabhängige Projekte

Unter `examples/consumer` liegen getrennte Gradle-Builds. Sie verwenden veröffentlichte Plugin- und Bibliothekskoordinaten oder eine lokale Testveröffentlichung. Dadurch lässt sich die Installation außerhalb des Haupt-Builds prüfen.
