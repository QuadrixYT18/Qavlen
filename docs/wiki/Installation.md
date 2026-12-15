# Installation

Use JDK 25. Choose the [Gradle plugin](Gradle-Plugin) to select modules with the `qavlen {}` DSL, or use the manual coordinates below for Gradle or Maven. The build plugin is version `0.5.9` on the Gradle Plugin Portal. Qavlen library artifacts use the tag `v0.5.9` on JitPack under `com.github.QuadrixYT18.Qavlen`.

## Gradle

Add JitPack in the repository block that your build uses. If repositories are centralized, put it in `settings.gradle.kts` under `dependencyResolutionManagement.repositories`.

```kotlin
repositories {
    mavenCentral()
    maven("https://jitpack.io")
}

dependencies {
    implementation(platform("com.github.QuadrixYT18.Qavlen:qavlen-bom:v0.5.9"))
    implementation("com.github.QuadrixYT18.Qavlen:qavlen-config")
}
```

The BOM supplies the version for each Qavlen module. Add only the modules the project uses.

## Maven

Add JitPack as a repository and import the BOM through dependency management:

```xml
<repositories>
  <repository>
    <id>jitpack.io</id>
    <url>https://jitpack.io</url>
  </repository>
</repositories>
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>com.github.QuadrixYT18.Qavlen</groupId>
      <artifactId>qavlen-bom</artifactId>
      <version>v0.5.9</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>
<dependencies>
  <dependency>
    <groupId>com.github.QuadrixYT18.Qavlen</groupId>
    <artifactId>qavlen-config</artifactId>
  </dependency>
</dependencies>
```

## Platform APIs

Qavlen adapters compile against platform APIs but do not provide them to your application.

- Paper: add `paper-api` as `compileOnly` and include Paper's Maven repository.
- Velocity: add `velocity-api` as `compileOnly`.
- Minestom: add Minestom as `implementation` for a standalone server.
- JDA: add JDA as `implementation` for a bot process.
- Standalone JVM: no platform API is required.

The [platform pages](Home#platforms) describe adapter-specific setup. With `qavlen-storage`, add your JDBC driver explicitly. The optional `qavlen-storage-sqlite` and `qavlen-storage-mongodb` modules declare their own drivers. See [Storage](Storage) for configuration and packaging.

## Command annotation processors

The processor is a build-time dependency, not a runtime dependency. For Kotlin, apply Kotlin JVM and KSP and add `qavlen-commands-processor` to `ksp`. For Java, apply `java` and use `annotationProcessor`. The [Gradle plugin](Gradle-Plugin) can configure the matching processor using `processors { commandsKsp() }` or `processors { commandsJavac() }`.

## Gradle plugin

The plugin ID is `io.github.quadrixyt18.qavlen`, and its implementation group is `io.github.quadrixyt18.qavlen`. Its Java/Kotlin packages remain `de.quadrixyt.qavlen`; library artifacts keep the JitPack coordinates above. Check the Gradle Plugin Portal for the exact ID and version before using its plugin DSL; manual library dependencies do not require the plugin.

For deployment, keep platform APIs out of plugin JARs. See the [Paper](Paper) and [Velocity](Velocity) examples for their Shadow setup.
