# Independent consumer checks

These independent projects use the published Qavlen artifacts. They run outside the root multi-project build. Each guide shows which Gradle wrapper to invoke.

- [Menu consumers](menus/README.md) cover Java and Kotlin on Paper/Folia and Minestom.
- [Paper updater demos](updater/README.md) demonstrate an opt-in GitHub update in Java and Kotlin.

## Manual JitPack consumer

This project verifies the published library coordinates when run after a release:

```powershell
cd examples/consumer/manual-jvm
.\gradlew.bat run
```

It resolves the `v0.5.9` BOM and `qavlen-config` from JitPack.

## Gradle Plugin Portal consumer

This project applies `io.github.quadrixyt18.qavlen` version `0.5.9`, selects the configuration module and runs a small JVM application:

```powershell
cd examples/consumer/plugin-smoke
.\gradlew.bat run
```

The build resolves the plugin from the Gradle Plugin Portal and the libraries from JitPack.
