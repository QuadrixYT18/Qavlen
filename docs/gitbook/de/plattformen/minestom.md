---
icon: server
---

# Minestom

Minestom ist eine **Plattform**, die du mit `platform("minestom")` wählst. Sie hat kein eigenes Adapter-Artefakt. Stattdessen wählen die Module [Menu](../module/menu.md) und [Game-Framework](../module/game.md) ihren passenden Minestom-Adapter automatisch.

## Installation

{% tabs %}
{% tab title="build.gradle.kts" %}
```kotlin
plugins {
    kotlin("jvm") version "2.4.21"
    application
}

qavlen {
    platform("minestom")
    modules { game(); menu() }
}

dependencies { implementation("net.minestom:minestom:2026.12.07b-26.3") }
application { mainClass.set("example.MainKt") }
```
{% endtab %}

{% tab title="build.gradle" %}
```groovy
plugins {
    id 'java'
    id 'application'
}

qavlen {
    platform 'minestom'
    modules { game(); menu() }
}

dependencies { implementation 'net.minestom:minestom:2026.12.07b-26.3' }
application { mainClass = 'example.Main' }
```
{% endtab %}

{% tab title="pom.xml" %}
```xml
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-game-minestom</artifactId>
</dependency>
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-menu-minestom</artifactId>
</dependency>
<dependency>
  <groupId>net.minestom</groupId>
  <artifactId>minestom</artifactId>
  <version>2026.12.07b-26.3</version>
</dependency>
```
{% endtab %}
{% endtabs %}

{% hint style="warning" %}
Minestom ist ein eigenständiger Server, du deklarierst ihn also selbst mit `implementation` (Maven: normaler Compile-Scope). Qavlen fügt ihn nicht hinzu.
{% endhint %}

## Was auf Minestom funktioniert

| Funktion                        | Wie                                                                                    |
| ------------------------------- | -------------------------------------------------------------------------------------- |
| Menüs                           | `MinestomMenus.menu(...)`, dieselbe Kotlin-Syntax wie auf Paper                        |
| Spiele                          | `MinestomGamePlatform()` bereitet Arenen als **Instanzen** vor                         |
| Config, Storage, Cache, Network | Plattformunabhängige Module funktionieren unverändert                                  |
| Updates                         | Brauchen einen Launcher, der bereitgestellte Updates nach dem Ende der JVM installiert |
