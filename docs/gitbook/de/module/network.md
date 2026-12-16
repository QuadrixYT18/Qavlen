---
icon: globe
---

# Network

`qavlen-network` ist ein kleiner **JSON-REST-Client** auf Basis von `java.net.http`. Er enthält nur HTTP- und JSON-Client-Werkzeuge: keinen Server, keine Datenbank, keine Update-Richtlinie.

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

## Nutzung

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

## Das bekommst du

- Jede Anfrage hat ein **Verbindungs- und ein Anfrage-Timeout**.
- Query-Parameter werden URL-codiert. JSON-Bodys nutzen `JsonCodec`.
- `send()` liefert bei **jedem** Status ein `HttpResult`. `sendJson` schlägt bei Nicht-2xx-Antworten mit `HttpStatusException` fehl.
- `RetryPolicy` wiederholt nur idempotente Methoden (`GET`, `HEAD`, `PUT`, `DELETE`, `OPTIONS`) nach Verbindungsfehlern, Timeouts und 429/502/503/504-Antworten, mit exponentiellem Backoff und `Retry-After`-Unterstützung.
- Antworten werden bis `maxResponseSize` (standardmäßig 16 MiB) im Speicher gepuffert. Größere Inhalte schlagen mit `HttpResponseTooLargeException` fehl.

{% hint style="warning" %}
`RestClient` ist `AutoCloseable`. Schließe ihn, wenn du ihn nicht mehr brauchst, zum Beispiel in `onDisable`, damit seine Threads freigegeben werden. Für große Downloads oder Streaming nutzt du `java.net.http` direkt.
{% endhint %}
