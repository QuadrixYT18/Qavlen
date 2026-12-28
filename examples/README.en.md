# Examples

The projects in the tables below are subprojects of the Qavlen checkout. Run their tasks from the repository root with the checked-in Gradle wrapper. The [independent consumers](consumer/README.md) resolve the published Qavlen artifacts.

For standalone dependency-resolution checks, see [consumer projects](consumer/README.md): one uses the JitPack BOM, and one uses the published Gradle plugin. [Independent menu consumers](consumer/menus/README.md) provide Paper/Folia and Minestom projects in Kotlin and Java.

All examples require JDK 25. Paper and Velocity examples produce plugin JARs; Minestom and JVM examples run as applications. Discord examples require a bot token and access to a Discord application.

## Minimal

Start with the small configuration example in [Getting Started](../docs/gitbook/en/introduction/quickstart.md). It shows a single Qavlen module without a platform adapter.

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

Each project directory has a README covering its specific setup. Platform APIs are declared by the example, not supplied by Qavlen. For deployment steps see [Paper](../docs/gitbook/en/platforms/paper.md), [Velocity](../docs/gitbook/en/platforms/velocity.md) and [Game Framework](../docs/gitbook/en/modules/game.md).

## Java and Kotlin processors

Kotlin command annotations use KSP. Java annotations use `annotationProcessor`. The examples keep these paths separate so each demonstrates the matching compiler integration. See [Java Usage](../docs/gitbook/en/introduction/java-and-kotlin.md) and [Kotlin Usage](../docs/gitbook/en/introduction/java-and-kotlin.md).
