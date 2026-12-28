---
icon: circle-check
---

# Compatibility

Qavlen 0.6 targets **Java 25**. Use JDK 25 or newer to compile and run projects that depend on it. The repository wrapper uses **Gradle 9.9.1**.

| Component | Version used by this project |
| --- | --- |
| Java | 25 |
| Gradle | 9.9.1 |
| Kotlin | 2.4.21 |
| KSP | 2.3.14 |
| Paper API | 26.3 (build 256) |
| Velocity API | 4.3.1 |
| Minestom | `2026.12.07b-26.3` |
| JDA | 6.7.0 |
| SQLite JDBC (optional) | 3.55.0.0 |
| MongoDB Java Sync Driver (optional) | 5.17.0 |

## Good to know

- Platform API dependencies are chosen by **your** project: `compileOnly` for Paper and Velocity, `implementation` for Minestom and JDA.
- Kotlin is optional for Java users.
- SQLite file mode needs a writable directory and a native library for your OS and CPU.
- MongoDB transactions and change streams need a replica set or sharded deployment.
- Paper and Folia use the native restart update folder. Minestom and other applications that run from their own JAR use `StandaloneUpdates` with the bundled `UpdateLauncher`. Velocity and JDA need a launcher that installs staged updates after the JVM exits.

{% hint style="warning" %}
Compilation and automated adapter tests do not replace testing on the server versions you use in production.
{% endhint %}
