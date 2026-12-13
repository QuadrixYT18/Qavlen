# Independent menu consumers

This multi-project Gradle build uses only the public Plugin Portal and JitPack coordinates. It does not include Qavlen source projects, use Maven Local, or depend on the repository root build. It contains Paper/Folia Kotlin and Java plugins and standalone Minestom Kotlin and Java applications.

The examples target Qavlen 0.5.7. They become resolvable after the 0.5.7 plugin marker, implementation publication, BOM, and menu artifacts are public. Run from this directory after that release:

```powershell
.\gradlew.bat build
```

Paper and Folia APIs remain compile-time dependencies of the plugin projects. Minestom examples use the pinned Minestom API independently.
