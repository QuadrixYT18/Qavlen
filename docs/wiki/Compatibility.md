# Compatibility

**English** · [Deutsch am Ende der Seite](#deutsch)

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

Kotlin is optional for Java consumers. Kotlin projects should use a Kotlin Gradle plugin compatible with their chosen Gradle version. Qavlen applies its managed KSP plugin automatically when annotated Kotlin commands are enabled; Java command processing uses `javac`.

Compilation and automated adapter tests do not replace testing against the server or service versions used in production. Extensive Minecraft server runtime tests are not part of this compatibility table.

SQLite file mode needs a writable database directory and a native library for the host OS and architecture. MongoDB transactions and change streams require a replica set or sharded deployment. Paper and Folia use the native restart update folder. Velocity, Minestom and JDA need a launcher that installs staged updates after the JVM exits.

## Dependency boundaries

The BOM constrains all 20 libraries. Importing it alone adds no runtime modules. The Gradle plugin selects JDBC drivers, local/Redis cache, games, menus and updates only when requested. Platform bridges use their host APIs and do not add server dependencies to a standalone application.

## Deutsch

Qavlen 0.6 unterstützt Java 25. Verwende JDK 25 oder neuer und den
Repository-Wrapper Gradle 9.9.1. Die Tabelle oben zeigt die im Projekt
verwendeten Plattform- und Treiberversionen; die Kompatibilität des Servers
selbst richtet sich weiterhin nach dessen Vorgaben.

Java-Projekte benötigen kein Kotlin. Wenn Kotlin-Commands verarbeitet werden,
richtet Qavlen KSP automatisch ein. Java-Commands verwenden javac. Paper und
Velocity werden als `compileOnly` eingebunden, Minestom und JDA als
`implementation`. Optionale Treiber, Caches, Game- und Menu-Adapter kommen nur
dazu, wenn sie ausgewählt werden. SQLite benötigt ein beschreibbares Verzeichnis;
MongoDB-Transaktionen benötigen ein Replica-Set oder einen Sharded Cluster.
