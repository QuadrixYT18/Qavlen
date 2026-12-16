---
icon: globe
---

# Network

`qavlen-network` is a small **JSON REST client** built on `java.net.http`. It contains HTTP and JSON client utilities only: no server, no database, no update policy.

## Installation

{% tabs %}
{% tab title="build.gradle.kts" %}
```kotlin
qavlen {
    modules { network() }
}
```
{% endtab %}

{% tab title="build.gradle" %}
```groovy
qavlen {
    modules { network() }
}
```
{% endtab %}

{% tab title="pom.xml" %}
```xml
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-network</artifactId>
</dependency>
```
{% endtab %}
{% endtabs %}

## Usage

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val api = RestClient.builder("https://api.example.com/v1/")
    .header("Authorization", "Bearer $token")
    .requestTimeout(Duration.ofSeconds(10))
    .build()

val user = api.get("users/42").query("fields", "name,avatar").sendJson(User::class.java)
api.post("events").json(Event("join", uuid)).send().thenAccept { result -> result.requireSuccess() }
```
{% endtab %}

{% tab title="Java" %}
```java
try (RestClient api = RestClient.builder("https://api.example.com/v1/")
        .header("Authorization", "Bearer " + token).build()) {
    User user = api.get("users/42").query("fields", "name").sendJson(User.class).join();
}
```
{% endtab %}
{% endtabs %}

## What you get

- Every request has a **connect and request timeout**.
- Query parameters are URL-encoded. JSON bodies use `JsonCodec`.
- `send()` completes with an `HttpResult` for **any** status. `sendJson` fails with `HttpStatusException` for non-2xx responses.
- `RetryPolicy` retries only idempotent methods (`GET`, `HEAD`, `PUT`, `DELETE`, `OPTIONS`) after connection errors, timeouts and 429/502/503/504 responses, with exponential backoff and `Retry-After` support.
- Responses are buffered in memory up to `maxResponseSize` (16 MiB by default). Larger bodies fail with `HttpResponseTooLargeException`.

{% hint style="warning" %}
`RestClient` is `AutoCloseable`. Close it when you no longer need it, for example in `onDisable`, to release its threads. For large downloads or streaming use `java.net.http` directly.
{% endhint %}
