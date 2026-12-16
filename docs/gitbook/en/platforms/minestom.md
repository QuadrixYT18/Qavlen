---
icon: server
---

# Minestom

Minestom is a **platform** you can select with `platform("minestom")`. It has no adapter artifact of its own. Instead, the [Menu](../modules/menu.md) and [Game framework](../modules/game.md) modules pick their matching Minestom adapter automatically.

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
Minestom is a standalone server, so you declare it yourself with `implementation` (Maven: normal compile scope). Qavlen does not add it.
{% endhint %}

## What works on Minestom

| Feature                         | How                                                              |
| ------------------------------- | ---------------------------------------------------------------- |
| Menus                           | `MinestomMenus.menu(...)`, same Kotlin syntax as on Paper        |
| Games                           | `MinestomGamePlatform()` prepares arenas as **instances**        |
| Config, storage, cache, network | Platform-independent modules work unchanged                      |
| Updates                         | Need a launcher that installs staged updates after the JVM exits |
