# Independent menu consumers

This independent Gradle build uses the Plugin Portal and JitPack by default. It contains Kotlin and Java examples for Paper/Folia and Minestom.

The examples target Qavlen 0.5.8 and are intended to be built against the public Plugin Portal and JitPack releases, without Maven Local. They become resolvable after the 0.5.8 plugin marker, implementation publication, BOM, and menu artifacts are public. Run from this directory after release:

```powershell
.\gradlew.bat build
```

Copy the `-all.jar` file from either Paper example's `build/libs` folder into the server's `plugins` directory. Run `/qavlenmenukotlin` or `/qavlenmenujava` in game to open that example's menu. Paper and Folia APIs remain compile-time dependencies.

Run `.\gradlew.bat :minestom-kotlin:run` or `.\gradlew.bat :minestom-java:run` and connect to `localhost:25565`. The menu opens on the first spawn.

To verify a local publication of 0.5.8, pass `-PqavlenVerificationRepository=<absolute-path>` to the build. The directory must contain the Gradle plugin marker and its implementation, BOM, and menu artifacts.
