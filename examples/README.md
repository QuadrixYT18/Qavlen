# Examples

The examples under this directory are subprojects of the Qavlen checkout so CI can compile them against the current source. From the repository root, use the checked-in wrapper and the task shown for each project. Independent consumer builds with their own Gradle wrappers are in [consumer](consumer/README.md).

For standalone dependency-resolution checks, see [consumer projects](consumer/README.md): one uses the JitPack BOM, and one checks the public Gradle plugin after Portal approval. [Independent menu consumers](consumer/menus/README.md) provide Paper/Folia and Minestom projects in Kotlin and Java.

All examples require JDK 25. Paper and Velocity examples produce plugin JARs; Minestom and JVM examples run as applications. Discord examples require a bot token and access to a Discord application.

## Minimal

Start with the small configuration example in [Getting Started](../docs/wiki/Getting-Started.md). It shows a single Qavlen module without a platform adapter.

## Practical

| Project | Demonstrates | Build or run |
| --- | --- | --- |
| `jvm-kotlin`, `jvm-java` | Standalone commands; Kotlin also shows typed configuration and translations | `:examples:jvm-kotlin:run`, `:examples:jvm-java:run` |
| `paper-kotlin`, `paper-java` | Paper integration, command processing and packaging | `:examples:paper-kotlin:shadowJar`, `:examples:paper-java:shadowJar` |
| `velocity-kotlin`, `velocity-java` | Velocity plugin metadata and commands | matching `shadowJar` task |
| `jda-kotlin`, `jda-java` | Discord slash commands | matching `run` task; set `DISCORD_TOKEN` first |

In PowerShell, set the bot token for the current terminal with `$env:DISCORD_TOKEN = "your-token"`. The Kotlin bot also accepts `DISCORD_GUILD` to register commands to one guild during development. Do not commit bot tokens.

## Advanced

`minestom-kotlin` and `minestom-java` demonstrate the Game Framework and Minestom menu adapter. `paper-kotlin` and `paper-java` include the Paper/Folia menu adapter and platform-specific operations. These examples create a minimal team match and menu; they are source examples, not evidence of full server runtime validation.

Each project directory has a README covering its specific setup. Platform APIs are declared by the example, not supplied by Qavlen. For deployment steps see [Paper](../docs/wiki/Paper.md), [Velocity](../docs/wiki/Velocity.md) and [Game Framework](../docs/wiki/Game-Framework.md).

## Java and Kotlin processors

Kotlin command annotations use KSP. Java annotations use `annotationProcessor`. The examples keep these paths separate so each demonstrates the matching compiler integration. See [Java Usage](../docs/wiki/Java-Usage.md) and [Kotlin Usage](../docs/wiki/Kotlin-Usage.md).
