# Runnable examples

The examples are Gradle subprojects. Run them from the repository root with the checked-in wrapper.

## Minimal

The minimal configuration setup is in [Getting Started](../docs/wiki/Getting-Started.md). The runnable projects below are complete examples rather than minimal setup.

## Practical examples

- `jvm-java` and `jvm-kotlin`: standalone command processing.

- `paper-java` and `paper-kotlin`: Paper plugins; build with `:examples:paper-java:shadowJar` or `:examples:paper-kotlin:shadowJar`.
- `velocity-java` and `velocity-kotlin`: Velocity plugins; build with the matching `shadowJar` task.
- `jda-java` and `jda-kotlin`: JDA bots; run with `:examples:jda-java:run` or `:examples:jda-kotlin:run` after setting the token environment variable described in that example's README.

## Advanced game examples

- `minestom-java` and `minestom-kotlin`: standalone Minestom servers with the game adapter.
- `paper-java` and `paper-kotlin`: Paper game integration alongside the platform features listed in their READMEs.

The Paper and Minestom examples demonstrate arena setup and lifecycle operations. They are intentionally more complete than the minimal JVM examples. Each example directory documents its entry point, run task and required environment. Server runtime validation is separate from compiling these example projects.

## Language parity

The Java and Kotlin examples use the public Java-facing APIs or Kotlin APIs directly. The command processor uses `annotationProcessor` for Java and KSP for Kotlin. See [Java Usage](../docs/wiki/Java-Usage.md), [Kotlin Usage](../docs/wiki/Kotlin-Usage.md), and the [module guides](../docs/wiki/Home.md) for concepts without the full demo setup.
