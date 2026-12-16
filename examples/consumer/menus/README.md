# Unabhängige Menü-Beispiele

**Deutsch** · [English](README.en.md)

Dieser eigenständige Gradle-Build nutzt Plugin Portal und JitPack. Er enthält Java- und Kotlin-Beispiele für Paper/Folia und Minestom. Kopiere bei Paper das `-all.jar` nach `plugins` und führe `/qavlenmenukotlin` oder `/qavlenmenujava` aus. Starte Minestom mit `:minestom-kotlin:run` oder `:minestom-java:run` und verbinde dich mit `localhost:25565`. Für lokale Veröffentlichungen übergib `-PqavlenVerificationRepository=<absoluter-pfad>` und `-PqavlenVerificationVersion=0.6.1`. Das Verzeichnis benötigt Plugin-Marker, Implementierung, BOM und Menü-Artefakte.

## Ausführen

```powershell
.\gradlew.bat build
```
