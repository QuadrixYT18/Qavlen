---
icon: bolt
---

# Cache

Caching ist **optional**. Nutze `qavlen-cache` für einen schnellen Cache innerhalb eines Prozesses und füge `qavlen-cache-redis` nur hinzu, wenn mehrere Prozesse Werte teilen müssen.

| Modul | Artefakt | Selektor |
| --- | --- | --- |
| Lokaler Cache (Caffeine) | `qavlen-cache` | `cache()` |
| Redis-Cache | `qavlen-cache-redis` | `redis()` |

## Installation

{% tabs %}
{% tab title="build.gradle.kts" %}
```kotlin
qavlen {
    modules {
        cache()
        redis() // nur wenn Werte zwischen Prozessen geteilt werden
    }
}
```
{% endtab %}

{% tab title="build.gradle" %}
```groovy
qavlen {
    modules {
        cache()
        redis()
    }
}
```
{% endtab %}

{% tab title="pom.xml" %}
```xml
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-cache</artifactId>
</dependency>
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-cache-redis</artifactId>
</dependency>
```
{% endtab %}
{% endtabs %}

## Lokaler Cache

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val profiles = LocalCache.builder()
    .maximumSize(10_000)
    .expireAfterWrite(Duration.ofMinutes(10))
    .build<UUID, Profile>()
val profile = profiles.get(uuid) { loadProfile(it) }
```
{% endtab %}

{% tab title="Java" %}
```java
LocalCache<UUID, Profile> profiles = LocalCache.builder()
    .maximumSize(10_000)
    .expireAfterWrite(Duration.ofMinutes(10))
    .build();
Profile profile = profiles.get(uuid, this::loadProfile);
```
{% endtab %}
{% endtabs %}

- `getAsync` teilt **einen Ladevorgang** zwischen gleichzeitigen Aufrufern.
- `null`-Ergebnisse und Fehler werden **nicht gecacht**.
- Das Ablaufen kann nach Schreib- oder Zugriffszeit erfolgen.
- `stats()` meldet Treffer, Fehlzugriffe und Verdrängungen.

## Redis-Cache

Erzeuge und schließe den Redis-Client zusammen mit deiner Anwendung und nutze einen Namespace pro Cache.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val redis = RedisClient.create("redis://localhost:6379")
val sessions = RedisCache.builder<UUID, Session>(redis, "sessions", Session::class.java)
    .expireAfterWrite(Duration.ofMinutes(30))
    .build()
```
{% endtab %}

{% tab title="Java" %}
```java
RedisClient redis = RedisClient.create("redis://localhost:6379");
RedisCache<UUID, Session> sessions = RedisCache.<UUID, Session>builder(
        redis, "sessions", Session.class)
    .expireAfterWrite(Duration.ofMinutes(30))
    .build();
```
{% endtab %}
{% endtabs %}

- Werte werden als JSON codiert, TTLs werden atomar gesetzt.
- `invalidateAll()` nutzt Redis `SCAN`.
- Der Cache besitzt den Redis-Client und seine Lebensdauer **nicht**. Du schließt ihn selbst.
