---
icon: bolt
---

# Cache

Caching is **optional**. Use `qavlen-cache` for a fast cache inside one process and add `qavlen-cache-redis` only when several processes must share cached values.

| Module | Artifact | Selector |
| --- | --- | --- |
| Local cache (Caffeine) | `qavlen-cache` | `cache()` |
| Redis cache | `qavlen-cache-redis` | `redis()` |

## Installation

{% tabs %}
{% tab title="build.gradle.kts" %}
```kotlin
qavlen {
    modules {
        cache()
        redis() // only if values are shared between processes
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

## Local cache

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

- `getAsync` shares **one load** between concurrent callers.
- `null` results and failures are **not cached**.
- Expiration can use write time or access time.
- `stats()` reports hits, misses and evictions.

## Redis cache

Create and close the Redis client together with your application and use one namespace per cache.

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

- Values are JSON-encoded and TTLs are applied atomically.
- `invalidateAll()` uses Redis `SCAN`.
- The cache does **not** own the Redis client or its lifecycle. You close it.
