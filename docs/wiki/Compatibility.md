# Compatibility

Qavlen 0.5.5 targets Java 25. Use JDK 25 or newer to compile and run projects that depend on this release. The repository wrapper specifies Gradle 9.9.1.

The versions below are the versions used by the repository's build. A platform's own compatibility policy still applies to the server or client where the application runs.

| Component | Version used by this project |
| --- | --- |
| Kotlin | 2.4.21 |
| KSP | 2.3.14 |
| Paper API | 26.3 build 256 |
| Velocity API | 4.3.1 |
| Minestom | `2026.12.07b-26.3` |
| JDA | 6.7.0 |

Platform API dependencies are chosen by the consuming project. Paper and Velocity plugin APIs normally use `compileOnly`; a standalone Minestom server or JDA bot declares its API with `implementation`. See [Installation](Installation) for repository setup.

Kotlin is optional for Java consumers. Kotlin projects should use a Kotlin Gradle plugin compatible with their chosen Gradle version. KSP is only required when compiling annotated Kotlin commands; Java annotation processing uses `javac` and does not require KSP.

Compilation and automated adapter tests do not replace testing against the server or service versions used in production. Extensive Minecraft server runtime tests are not part of this compatibility table.
