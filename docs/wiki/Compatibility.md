# Compatibility

Qavlen 0.6 targets Java 25. Use JDK 25 or newer to compile and run projects that depend on it. The repository wrapper specifies Gradle 9.9.1.

The versions below are the versions used by the repository's build. A platform's own compatibility policy still applies to the server or client where the application runs.

| Component | Version used by this project |
| --- | --- |
| Kotlin | 2.4.21 |
| KSP | 2.3.14 |
| Paper API | 26.3 build 256 |
| Velocity API | 4.3.1 |
| Minestom | `2026.12.07b-26.3` |
| JDA | 6.7.0 |
| SQLite JDBC (optional module) | 3.55.0.0 |
| MongoDB Java Sync Driver (optional module) | 5.17.0 |

Platform API dependencies are chosen by the consuming project. Paper and Velocity plugin APIs normally use `compileOnly`; a standalone Minestom server or JDA bot declares its API with `implementation`. See [Installation](Installation.md) for repository setup.

Kotlin is optional for Java consumers. Kotlin projects should use a Kotlin Gradle plugin compatible with their chosen Gradle version. KSP is only required when compiling annotated Kotlin commands; Java annotation processing uses `javac` and does not require KSP.

Compilation and automated adapter tests do not replace testing against the server or service versions used in production. Extensive Minecraft server runtime tests are not part of this compatibility table.

SQLite file mode needs a writable database directory and a native library for the host OS and architecture. MongoDB transactions and change streams require a replica set or sharded deployment. Paper and Folia use the native restart update folder. Velocity, Minestom and JDA need a launcher that installs staged updates after the JVM exits.

## Dependency boundaries

The BOM constrains all 20 libraries. Importing it alone adds no runtime modules. Selecting plain JDBC does not install a driver, and the standalone cache does not include Redis. Select SQLite, MongoDB, Redis, games, menus or updates explicitly when your project uses them. The Brigadier bridge and Paper update adapter rely on their host API at runtime; they do not add a platform server dependency to a standalone application.
