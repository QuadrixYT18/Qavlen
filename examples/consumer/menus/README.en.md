# Independent menu consumers

This independent Gradle build uses the Plugin Portal and JitPack by default. It contains Kotlin and Java examples for Paper/Folia and Minestom.

The examples use the 0.6.1 menu API and central dependency repositories. Run from this directory with JDK 25:

```powershell
.\gradlew.bat build
```

Copy the `-all.jar` file from either Paper example's `build/libs` folder into the server's `plugins` directory. Run `/qavlenmenukotlin` or `/qavlenmenujava` in game to open that example's menu. Paper and Folia APIs remain compile-time dependencies.

Run `.\gradlew.bat :minestom-kotlin:run` or `.\gradlew.bat :minestom-java:run` and connect to `localhost:25565`. The menu opens on the first spawn.

To verify a local publication, pass `-PqavlenVerificationRepository=<absolute-path>` and `-PqavlenVerificationVersion=0.6.1`. The directory must contain the Gradle plugin marker and its implementation, BOM, and menu artifacts.
