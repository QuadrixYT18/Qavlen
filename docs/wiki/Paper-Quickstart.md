# Build your first Paper plugin with Qavlen

This example uses Java 25, Paper 26.3 build 256, and Qavlen 0.5.9. It builds a deployable plugin that loads a YAML config and writes a message to the server log. Use your existing Gradle wrapper or create one with `gradle wrapper --gradle-version 9.9.1` if Gradle is installed.

## 1. Configure repositories

Create `settings.gradle.kts`. Gradle gets the build plugin from the Plugin Portal. The application libraries resolve separately from Maven Central, JitPack and Paper's repository.

```kotlin
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        maven("https://jitpack.io")
        maven("https://repo.papermc.io/repository/maven-public/")
    }
}

rootProject.name = "example-paper"
```

## 2. Configure the build

Create `build.gradle.kts`. `platform("paper")` adds Qavlen's Paper adapter. `config()` adds the YAML/JSON library. The plugin also imports the Qavlen BOM, which keeps both dependencies on the same release.

```kotlin
import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar

plugins {
    java
    id("io.github.quadrixyt18.qavlen") version "0.5.9"
    id("com.gradleup.shadow") version "9.6.1" apply false
}

group = "example"
version = "1.0.0"

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.3.build.256-stable")
}

qavlen {
    platform("paper")
    modules { config() }

    paper {
        name.set("ExamplePaper")
        mainClass.set("example.ExamplePlugin")
        apiVersion.set("26.3")
        generateMetadata.set(true)
    }
}

tasks.register<ShadowJar>("shadowJar") {
    archiveClassifier.set("all")
    from(sourceSets.main.get().output)
    configurations.add(project.configurations.runtimeClasspath)
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    filesMatching(listOf("META-INF/services/**", "**/*.kotlin_module")) {
        duplicatesStrategy = DuplicatesStrategy.INCLUDE
    }
    mergeServiceFiles()
    relocate("de.quadrixyt.qavlen", "example.internal.qavlen")
}
```

`version = "1.0.0"` is your server plugin's version. The Gradle plugin's `0.5.9` is also the default Qavlen library version, which maps to JitPack's `v0.5.9`. Keep the Paper API on `compileOnly` because the server supplies it. Shadow packages the runtime dependencies into your plugin JAR.

The published Qavlen 0.5.9 plugin and Shadow 9.6.1 can fail during task configuration when both plugins are applied directly. The example loads Shadow with `apply false` and registers its JAR task explicitly. If your project already applies Shadow, the [manual Qavlen BOM setup](Installation#gradle) also works with your existing Shadow task.

The `paper` block generates `plugin.yml`. If your project already has a descriptor in `src/main/resources`, keep that file and omit the generator block. For Folia, use the same platform selector and declare Folia support only after checking that your plugin uses Folia-safe scheduling and APIs.

## 3. Add a plugin class

Create `src/main/java/example/ExamplePlugin.java`:

```java
package example;

import de.quadrixyt.qavlen.config.YamlConfig;
import org.bukkit.plugin.java.JavaPlugin;

public final class ExamplePlugin extends JavaPlugin {
    @Override
    public void onEnable() {
        var config = YamlConfig.load(getDataFolder().toPath().resolve("config.yml"));
        var name = config.getString("server.name", "lobby");
        getLogger().info("Server name: " + name);
    }
}
```

For Kotlin, replace `java` in the `plugins` block with `kotlin("jvm") version "2.4.21"`, keep the Java 25 toolchain, and use `src/main/kotlin/example/ExamplePlugin.kt` instead:

```kotlin
package example

import de.quadrixyt.qavlen.config.YamlConfig
import org.bukkit.plugin.java.JavaPlugin

class ExamplePlugin : JavaPlugin() {
    override fun onEnable() {
        val config = YamlConfig.load(dataFolder.toPath().resolve("config.yml"))
        val name = config.getString("server.name", "lobby")
        logger.info("Server name: $name")
    }
}
```

## 4. Build and install

Run this from the project directory on Windows:

```powershell
.\gradlew.bat qavlenCheck qavlenDependencies shadowJar
```

On Linux or macOS, use `./gradlew` with the same tasks. Copy `build/libs/example-paper-1.0.0-all.jar` into your Paper server's `plugins/` folder and start the server. Look for `Server name: lobby` in the log. Put `server:` with an indented `name: my-server` into `plugins/ExamplePaper/config.yml` to change it for the next start.

You install your own shaded JAR on the server. The Qavlen Gradle plugin runs during the build.

## Add capabilities as needed

| Goal | Add inside `modules { ... }` | Next step |
| --- | --- | --- |
| Inventory GUI | `menu()` | [Menu examples](Inventory-and-Menus) |
| Annotated commands | `commands()` | [Use `processors { commandsJavac() }` for Java or `commandsKsp()` with KSP for Kotlin](Annotations) |
| Embedded SQLite | `storageSqlite()` | [Connection and packaging](Storage) |
| MongoDB | `storageMongodb()` | [Client and connection settings](Storage) |
| Check for or stage plugin updates | `updater()` | [Configure the runtime updater](Update-Checker#paper-and-folia) |

[Gradle plugin reference](Gradle-Plugin) · [Troubleshooting](Troubleshooting)
