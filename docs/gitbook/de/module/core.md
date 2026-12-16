---
icon: cube
---

# Core

`qavlen-core` ist das Fundament: Ressourcenverwaltung, Dienste, Datei-Helfer, Zeitspannen und Aufgaben. Es hat **keine Minecraft- und keine Datenbank-Abhängigkeiten** und läuft deshalb in jeder JVM-Anwendung.

## Installation

{% tabs %}
{% tab title="build.gradle.kts" %}
```kotlin
qavlen {
    modules { core() }
}
```
{% endtab %}

{% tab title="build.gradle" %}
```groovy
qavlen {
    modules { core() }
}
```
{% endtab %}

{% tab title="pom.xml" %}
```xml
<dependency>
  <groupId>com.github.QuadrixYT18.Qavlen</groupId>
  <artifactId>qavlen-core</artifactId>
</dependency>
```

Importiere zuerst die BOM, siehe [Einrichtung](../einfuhrung/setting-up.md).
{% endtab %}
{% endtabs %}

## Lebensdauer von Ressourcen

`ResourceScope` besitzt Ressourcen, die du mit `own` registrierst. Beim Schließen werden sie in **umgekehrter Reihenfolge** geschlossen. Ein Fehler verhindert nicht, dass die übrigen Ressourcen geschlossen werden. Nach dem Schließen registrierte Ressourcen werden sofort geschlossen.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
ResourceScope().use { scope ->
    val scheduler = scope.own(TaskScheduler("backups", 1))
}
```
{% endtab %}

{% tab title="Java" %}
```java
try (ResourceScope scope = new ResourceScope()) {
    TaskScheduler scheduler = scope.own(new TaskScheduler("backups", 1));
}
```
{% endtab %}
{% endtabs %}

{% hint style="info" %}
In einem Server-Plugin behältst du den Scope während der gesamten Plugin-Laufzeit und schließt ihn in `onDisable`.
{% endhint %}

## Dienste und Abhängigkeiten

`Services` ist ein kleiner Container, der **Singletons bei der ersten Nutzung** erzeugt.

| Methode     | Bedeutung                                               |
| ----------- | ------------------------------------------------------- |
| `instance`  | Ein Objekt registrieren, das jemand anderem gehört      |
| `singleton` | Den Dienst mit seinem öffentlichen Konstruktor erzeugen |
| `factory`   | Den Dienst mit einer eigenen Funktion erzeugen          |

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
class ClockService
class GreetingService(val clock: ClockService)

Services().use { services ->
    services.singleton(ClockService::class.java)
    services.singleton(GreetingService::class.java)
    val greeting = services.get(GreetingService::class.java)
}
```
{% endtab %}

{% tab title="Java" %}
```java
try (Services services = new Services()) {
    services.singleton(ClockService.class);
    services.singleton(GreetingService.class);
    GreetingService greeting = services.get(GreetingService.class);
}
```
{% endtab %}
{% endtabs %}

Jede Konstruktor-Abhängigkeit braucht genau eine passende Bindung. Zyklen und mehrdeutige Konstruktoren werden als Fehler gemeldet. Siehe [Dienste und Erkennung](services.md) für die automatische Erkennung mit `@Service`.

## Aufgaben in JVM-Anwendungen

| Methode             | Verhalten                                            |
| ------------------- | ---------------------------------------------------- |
| `runLater`          | Führt eine Aufgabe einmal nach einer Verzögerung aus |
| `runRepeating`      | Feste Rate                                           |
| `runWithFixedDelay` | Wartet nach jedem Durchlauf                          |
| `cancel()`          | Verhindert weitere Durchläufe                        |

Wiederholungen überlappen nie, und Ausnahmen gehen an den konfigurierten Fehlerbehandler.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
TaskScheduler("jobs", 1).use { scheduler ->
    val task = scheduler.runRepeating(Duration.ZERO, Duration.ofMinutes(5)) {
        println("Starting backup")
    }
    scheduler.runLater(Duration.ofSeconds(30)) { println("Ready") }
    println(scheduler.submit { 42 }.join())
    task.cancel()
}
```
{% endtab %}

{% tab title="Java" %}
```java
try (TaskScheduler scheduler = new TaskScheduler("jobs", 1)) {
    ScheduledTask task = scheduler.runRepeating(
        Duration.ZERO, Duration.ofMinutes(5), () -> System.out.println("Starting backup"));
    System.out.println(scheduler.submit(() -> 42).join());
    task.cancel();
}
```
{% endtab %}
{% endtabs %}

Die Threads sind benannte Daemon-Threads, und `close()` wartet standardmäßig bis zu fünf Sekunden. Für Server-Objekte nutzt du stattdessen den Scheduler von [Paper](../plattformen/paper.md) oder [Velocity](../plattformen/velocity.md).

## Dateien

`writeAtomically` schreibt in eine temporäre Datei neben dem Ziel und ersetzt es dann. Ein Absturz hinterlässt so nie eine halb geschriebene Datei. Vorhandene POSIX-Rechte bleiben erhalten.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val path = Path.of("data", "state.json")
createIfMissing(path, "{}")
val backup = backupFile(path, "before-save")
writeAtomically(path, """{"ready":true}""")
```
{% endtab %}

{% tab title="Java" %}
```java
Path path = Path.of("data", "state.json");
QavlenFiles.createIfMissing(path, "{}");
Path backup = QavlenFiles.backupFile(path, "before-save");
QavlenFiles.writeAtomically(path, "{\"ready\":true}");
```
{% endtab %}
{% endtabs %}

* `createIfMissing` liefert `false`, wenn die Datei schon existiert.
* `backupFile` erstellt eine Kopie mit Zeitstempel.
* `readBundledResource(path, classLoader)` liest eine Ressource und liefert `null`, wenn sie fehlt.

## Zeitspannen

`Durations.parse` versteht `w`, `d`, `h`, `m`, `s` und `ms` (zum Beispiel `1h30m`) oder ISO-8601 wie `PT5M`. `format` liefert die kompakte Form. Negative und fehlerhafte Werte werden abgelehnt.

{% tabs %}
{% tab title="Kotlin" %}
```kotlin
val duration = Durations.parse("1h30m")
val text = Durations.format(duration)
```
{% endtab %}

{% tab title="Java" %}
```java
Duration duration = Durations.parse("1h30m");
String text = Durations.format(duration);
```
{% endtab %}
{% endtabs %}
