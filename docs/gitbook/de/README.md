---
icon: house
---

# Qavlen

Qavlen ist eine modulare Bibliothek für **Java und Kotlin**. Du wählst nur die Bausteine, die du brauchst: Konfiguration, Befehle, Menüs, Spiele, Datenbanken, Caching, HTTP-Clients und Update-Prüfung. Fertige Integrationen gibt es für **Paper/Folia, Velocity, Minestom und Discord (JDA)**.

{% hint style="info" %}
Aktuelle Version: **0.6.3** · Java **25** · Gradle **9.9.1**
{% endhint %}

## Was möchtest du tun?

| Ich möchte… | Starte hier |
| --- | --- |
| mein Build mit `build.gradle.kts`, `build.gradle` oder `pom.xml` einrichten | [Einrichtung](setting-up.md) |
| mein erstes Paper- oder Folia-Plugin bauen | [Schnellstart: Paper-Plugin](quickstart.md) |
| sehen, welche Module es gibt und was sie können | [Modulübersicht](modules.md) |
| Qavlen mit Java oder Kotlin nutzen | [Java und Kotlin](java-and-kotlin.md) |
| Versionen und Voraussetzungen prüfen | [Kompatibilität](compatibility.md) |

## So ist Qavlen aufgebaut

Qavlen besteht aus **16 Modulen**. Jedes Modul ist optional. Das [Gradle-Plugin](setting-up.md) wählt die Module für dich aus, fügt die passenden Plattform-Adapter hinzu und hält alle Versionen über die **BOM** synchron. Ohne das Plugin fügst du die Module selbst hinzu, in Gradle oder Maven.

```text
Dein Projekt
  ├── Plattform  →  paper · velocity · minestom · jda · standalone
  └── Module     →  config · commands · menu · game · storage · cache · network · updater
```

## Quellcode

Der Quellcode liegt unter [github.com/QuadrixYT18/Qavlen](https://github.com/QuadrixYT18/Qavlen). Qavlen steht unter der Apache License 2.0.
