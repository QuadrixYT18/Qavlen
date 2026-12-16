# HTTP und Netzwerk

**Deutsch** · [English](Networking-EN.md)

`qavlen-network` stellt einen JSON-REST-Client auf Basis von `java.net.http` bereit. Setze Zeitlimits für Verbindungen und Anfragen. Query-Parameter werden URL-kodiert, JSON-Daten über `JsonCodec` verarbeitet. `send()` liefert den Status für jede Antwort, `sendJson` meldet Nicht-2xx als `HttpStatusException`. `RetryPolicy` wiederholt nur geeignete idempotente Anfragen bei vorübergehenden Fehlern und berücksichtigt `Retry-After`. Mit `RetryPolicy.NONE` deaktivierst du Wiederholungen. Antworten werden standardmäßig bis 16 MiB gepuffert. Verwende für große Streams direkt den JDK-Client. Schließe `RestClient` nach Gebrauch.

## Wiederholungen und Grenzen

Die Wiederholungsrichtlinie gilt für `GET`, `HEAD`, `PUT`, `DELETE` und `OPTIONS`. Sie berücksichtigt Verbindungsfehler, Zeitüberschreitungen und die Statuscodes 429, 502, 503 und 504. Zwischen den Versuchen steigt die Wartezeit bis zur konfigurierten Obergrenze. Ein vorhandener `Retry-After`-Header wird berücksichtigt.

Mit `maxResponseSize` begrenzt du den Speicherbedarf. Bei einer zu großen Antwort entsteht eine `HttpResponseTooLargeException`. Diese Anfrage wird nicht wiederholt. `RestClient` implementiert `AutoCloseable`. Schließe ihn beispielsweise beim Herunterfahren eines Plugins, damit seine Threads freigegeben werden.

```kotlin
val api = RestClient.builder("https://api.example.com/v1/")
    .header("Authorization", "Bearer $token")
    .requestTimeout(Duration.ofSeconds(10))
    .build()

val user = api.get("users/42").query("fields", "name,avatar").sendJson(User::class.java)
api.post("events").json(Event("join", uuid)).send().thenAccept { result -> result.requireSuccess() }
```

```java
try (RestClient api = RestClient.builder("https://api.example.com/v1/").header("Authorization", "Bearer " + token).build()) {
    User user = api.get("users/42").query("fields", "name").sendJson(User.class).join();
}
```
