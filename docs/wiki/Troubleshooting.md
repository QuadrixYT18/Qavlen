# Fehlerbehebung

**Deutsch** · [English](Troubleshooting-EN.md)

Prüfe zuerst JDK, Plugin-Version und die tatsächlich wirksamen Repositories. Mit `qavlenVerifyJar` kannst du die Verpackung kontrollieren.

## Plugin nicht gefunden

Prüfe Plugin-ID und veröffentlichte Version im Gradle Plugin Portal. Ergänze `gradlePluginPortal()` in `pluginManagement.repositories`. Eine unveröffentlichte Version kann dort nicht aufgelöst werden.

## JitPack-Abhängigkeiten fehlen

Wende Qavlen in den Settings an oder ergänze JitPack in den wirksamen Repositories. Bibliotheksversionen verwenden den Tag `v0.6.5`. Prüfe im JitPack-Buildlog, ob BOM und Module für diesen Tag erstellt wurden.

## Falsche Java-Version

Bei `UnsupportedClassVersionError` prüfe `./gradlew --version`. Qavlen benötigt JDK 25. Die lokale Server-Startversion ändert den Bytecode der Bibliothek nicht.

## Fehlender Befehlsprozessor

Paper, Velocity und JDA aktivieren die Erkennung automatisch. Bei eigenständigen Projekten wähle `processors { commands() }`. Manuell gehört der Prozessor in `ksp` oder `annotationProcessor`.

## Ungültige Plattformauswahl

Wähle genau eine Plattform. Spiel- und Menüadapter werden für Paper und Minestom ergänzt. Für eigene Integrationen verwende die gemeinsame API.

## Plattform-API fehlt

Bei manueller Installation gehören Paper und Velocity auf `compileOnly`. Minestom und JDA werden als Laufzeitabhängigkeiten benötigt.

## Shadow und Relokation

Nutze bei Paper das Shadow-JAR und prüfe es mit `qavlenVerifyJar`. Halte SQLite-Pakete und native Ressourcen unverändert. Service-Dateien und Kotlin-Metadaten müssen zusammengeführt werden.

## Plugin-Metadaten fehlen

Setze die Hauptklasse im `paper`- oder `velocity`-Block und aktiviere die Metadatengenerierung. Alternativ lege eine gültige Datei unter `src/main/resources` ab.

## Configuration Cache

Starte die betroffene Aufgabe mit `--configuration-cache` und öffne den Bericht unter `build/reports/configuration-cache`. Prüfe, welches Plugin oder Skript den Eintrag verhindert. Wiederhole die Aufgabe nach der Korrektur.
