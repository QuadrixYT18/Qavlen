# Independent consumer checks

These are complete Gradle builds with their own wrappers. They are outside the root multi-project build and do not use `mavenLocal()`, a composite build or the root build logic.

## Manual JitPack consumer

This project verifies the released library coordinates directly:

```powershell
cd examples/consumer/manual-jvm
.\gradlew.bat run
```

It uses the `v0.5.6` BOM and `qavlen-config` artifact.

## Gradle Plugin Portal consumer

This project applies `io.github.quadrixyt18.qavlen` version `0.5.6`, selects the configuration module and runs a small JVM application:

```powershell
cd examples/consumer/plugin-smoke
.\gradlew.bat run
```

The plugin has been submitted but its first Portal approval is pending. This project cannot resolve the plugin until the listing is public. Run it after approval from a clean Gradle user home to verify the public marker and implementation publications without relying on local artifacts.

See [independent menu consumers](menus/README.md) for Paper/Folia and Minestom examples in Kotlin and Java. They use public coordinates and their own Gradle wrapper, and can be built after Qavlen 0.5.6 is released.
