# Independent consumer checks

These are complete Gradle builds with their own wrappers. They are outside the root multi-project build and do not use `mavenLocal()`, a composite build or the root build logic.

- [Menu consumers](menus/README.md) cover Java and Kotlin on Paper/Folia and Minestom.
- [Paper updater demos](updater/README.md) demonstrate an opt-in GitHub update in Java and Kotlin.

## Manual JitPack consumer

This project verifies the published library coordinates when run after a release:

```powershell
cd examples/consumer/manual-jvm
.\gradlew.bat run
```

It targets the `v0.5.7` BOM and `qavlen-config` artifact. That tag is not public yet; use `v0.5.6` until the 0.5.7 release.

## Gradle Plugin Portal consumer

This project applies `io.github.quadrixyt18.qavlen` version `0.5.7`, selects the configuration module and runs a small JVM application:

```powershell
cd examples/consumer/plugin-smoke
.\gradlew.bat run
```

The initial plugin listing for 0.5.6 is awaiting Portal approval; version 0.5.7 is not publicly available yet. This project cannot resolve the plugin until the listing and the 0.5.7 publications are public. Run it after publication from a clean Gradle user home to verify the public marker and implementation without relying on local artifacts.

See [independent menu consumers](menus/README.md) for Paper/Folia and Minestom examples in Kotlin and Java. They use public coordinates and their own Gradle wrapper, and can be built after Qavlen 0.5.7 is released.
