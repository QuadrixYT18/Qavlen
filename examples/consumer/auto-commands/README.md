# Automatische Paper-Befehle

**Deutsch** · [English](README.en.md)

Baue beide Beispiele mit JDK 25 aus dem Repository-Verzeichnis. Für eine lokale Veröffentlichung übergib `qavlenVerificationVersion` und `qavlenVerificationRepository` mit einem absoluten Maven-Pfad. Die Projekte prüfen Befehlsindex und Plugin-Metadaten im JAR. Für die Bereitstellung verwende Shadow.

## Ausführen

```sh
./gradlew -p examples/consumer/auto-commands verifyDiscovery
```
