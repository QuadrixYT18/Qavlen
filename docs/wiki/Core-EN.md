# Core

**English** · [Deutsch](Core.md)

`qavlen-core` provides resource management, services, file helpers, durations and tasks. It has no Minecraft or database dependencies. Select `modules { core() }` in the Gradle plugin or use `qavlen-core` from the BOM.

## Resource lifetime

`ResourceScope` owns resources registered with `own`. It closes them in reverse registration order. A failure does not prevent the remaining resources from closing, and later failures are suppressed. Resources registered after closing are closed immediately. Register each resource once.

```kotlin
import de.quadrixyt.qavlen.core.ResourceScope
import de.quadrixyt.qavlen.scheduler.TaskScheduler

ResourceScope().use { scope ->
    val scheduler = scope.own(TaskScheduler("backups", 1))
}
```

```java
try (ResourceScope scope = new ResourceScope()) {
    TaskScheduler scheduler = scope.own(new TaskScheduler("backups", 1));
}
```

In a server plugin, keep the scope for the plugin lifetime and close it during shutdown.

## Services and dependencies

`Services` creates registered singletons on first use. `instance` registers an externally owned object, `singleton` uses a public constructor and `factory` creates a service with your own function. The container closes owned `AutoCloseable` services.

```kotlin
import de.quadrixyt.qavlen.core.Services

class ClockService
class GreetingService(val clock: ClockService)

Services().use { services ->
    services.singleton(ClockService::class.java)
    services.singleton(GreetingService::class.java)
    val greeting = services.get(GreetingService::class.java)
}
```

```java
try (Services services = new Services()) {
    services.singleton(ClockService.class);
    services.singleton(GreetingService.class);
    GreetingService greeting = services.get(GreetingService.class);
}
```

Each constructor dependency needs one matching binding. Cycles and ambiguous constructors are reported. Supported platforms can discover `@Service` classes at build time. See [Services and discovery](Services-and-Discovery-EN.md).

## Tasks in JVM applications

`runLater` delays a task. `runRepeating` uses a fixed rate, while `runWithFixedDelay` waits after each run. Repetitions do not overlap. `cancel()` prevents future runs, and exceptions are sent to the configured error handler.

```kotlin
import de.quadrixyt.qavlen.scheduler.TaskScheduler
import java.time.Duration

TaskScheduler("jobs", 1).use { scheduler ->
    val task = scheduler.runRepeating(Duration.ZERO, Duration.ofMinutes(5)) {
        println("Starting backup")
    }
    scheduler.runLater(Duration.ofSeconds(30)) { println("Ready") }
    println(scheduler.submit { 42 }.join())
    task.cancel()
}
```

```java
try (TaskScheduler scheduler = new TaskScheduler("jobs", 1)) {
    ScheduledTask task = scheduler.runRepeating(
        Duration.ZERO, Duration.ofMinutes(5), () -> System.out.println("Starting backup"));
    System.out.println(scheduler.submit(() -> 42).join());
    task.cancel();
}
```

Threads are named daemon threads. `close()` waits up to five seconds by default. For server objects use [PaperScheduler](Paper-EN.md) or the Velocity scheduler.

## Files

`writeAtomically` writes to a temporary sibling before replacing the target. Existing POSIX permissions are preserved and symbolic links are followed. If atomic moves are unsupported, the operation falls back to a regular replacement.

```kotlin
import de.quadrixyt.qavlen.core.backupFile
import de.quadrixyt.qavlen.core.createIfMissing
import de.quadrixyt.qavlen.core.writeAtomically
import java.nio.file.Path

val path = Path.of("data", "state.json")
createIfMissing(path, "{}")
val backup = backupFile(path, "before-save")
writeAtomically(path, """{"ready":true}""")
```

```java
Path path = Path.of("data", "state.json");
QavlenFiles.createIfMissing(path, "{}");
Path backup = QavlenFiles.backupFile(path, "before-save");
QavlenFiles.writeAtomically(path, "{\"ready\":true}");
```

`createIfMissing` returns false if the file exists. `backupFile` creates a timestamped copy. `readBundledResource(path, classLoader)` reads a resource with the same file name and returns null when absent.

## Durations

`Durations.parse` accepts `w`, `d`, `h`, `m`, `s` and `ms`, or ISO-8601 such as `PT5M`. `format` returns the compact form. Negative and malformed values are rejected.

```kotlin
val duration = Durations.parse("1h30m")
val text = Durations.format(duration)
```

```java
Duration duration = Durations.parse("1h30m");
String text = Durations.format(duration);
```
