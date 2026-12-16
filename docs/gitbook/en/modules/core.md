---
icon: cube
---

# Core

`qavlen-core` is the foundation: resource management, services, file helpers, durations and tasks. It has **no Minecraft and no database dependencies**, so it runs in any JVM application.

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

Import the BOM first, see [Setting up](../introduction/setting-up.md).
{% endtab %}
{% endtabs %}

## Resource lifetime

`ResourceScope` owns resources you register with `own`. When it closes, it closes them in **reverse order**. A failure does not stop the other resources from closing. Resources registered after closing are closed immediately.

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
In a server plugin, keep the scope for the whole plugin lifetime and close it in `onDisable`.
{% endhint %}

## Services and dependencies

`Services` is a small container that creates **singletons on first use**.

| Method      | Meaning                                        |
| ----------- | ---------------------------------------------- |
| `instance`  | Register an object that someone else owns      |
| `singleton` | Create the service with its public constructor |
| `factory`   | Create the service with your own function      |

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

Every constructor dependency needs exactly one matching binding. Cycles and ambiguous constructors are reported as errors. See [Services and discovery](services.md) for automatic discovery with `@Service`.

## Tasks in JVM applications

| Method              | Behavior                       |
| ------------------- | ------------------------------ |
| `runLater`          | Runs a task once after a delay |
| `runRepeating`      | Fixed rate                     |
| `runWithFixedDelay` | Waits after each run           |
| `cancel()`          | Prevents future runs           |

Repetitions never overlap, and exceptions go to the configured error handler.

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

Threads are named daemon threads, and `close()` waits up to five seconds by default. For server objects use the [Paper](../platforms/paper.md) or [Velocity](../platforms/velocity.md) scheduler instead.

## Files

`writeAtomically` writes to a temporary file next to the target and then replaces it, so a crash never leaves a half-written file. Existing POSIX permissions are kept.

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

* `createIfMissing` returns `false` if the file already exists.
* `backupFile` creates a timestamped copy.
* `readBundledResource(path, classLoader)` reads a resource and returns `null` when it is absent.

## Durations

`Durations.parse` accepts `w`, `d`, `h`, `m`, `s` and `ms` (for example `1h30m`) or ISO-8601 such as `PT5M`. `format` returns the compact form. Negative and malformed values are rejected.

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
